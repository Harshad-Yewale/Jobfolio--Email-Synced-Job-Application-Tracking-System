package com.harshadcodes.jobfolio.service;

import com.harshadcodes.jobfolio.dto.request.JobProvider;
import com.harshadcodes.jobfolio.dto.request.JobSearchRequest;
import com.harshadcodes.jobfolio.dto.response.JobResponse;
import com.harshadcodes.jobfolio.dto.response.JobSearchResponse;
import com.harshadcodes.jobfolio.entity.ApplicationStatus;
import com.harshadcodes.jobfolio.exception.JobSourceUnavailableException;
import com.harshadcodes.jobfolio.repository.ApplicationRepository;
import com.harshadcodes.jobfolio.util.AuthUtil;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class JobSearchService {

    private static final Logger log = LoggerFactory.getLogger(JobSearchService.class);

    private static final String JOBSPY = "jobspy";
    private static final String FREEHIRE = "freehire";
    private final JobSearchAccessService accessService;

    // Backstop only: the RestClient read timeouts are what actually free the threads
    private static final long SOURCE_TIMEOUT_SECONDS = 70;

    private static final List<ApplicationStatus> TERMINAL_STATUSES =
            List.of(ApplicationStatus.ACCEPTED, ApplicationStatus.REJECTED);

    private final RestClient jobSearchRestClient;
    private final FreeHireClient freeHireClient;
    private final ApplicationRepository applicationRepository;
    private final AuthUtil authUtil;

    // Each search uses up to two threads (one per source). Daemon threads so
    // they never block application shutdown.
    private final ExecutorService executor = Executors.newFixedThreadPool(8, runnable -> {
        Thread thread = new Thread(runnable, "job-search-source");
        thread.setDaemon(true);
        return thread;
    });

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
    }

    public JobSearchResponse searchJobs(JobSearchRequest request) {

        accessService.requireUnlocked();
        JobProvider provider = request.getProvider() == null ? JobProvider.ALL : request.getProvider();

        boolean useJobSpy = provider != JobProvider.FREEHIRE;
        boolean useFreeHire = provider != JobProvider.JOBSPY && freeHireClient.isEnabled();

        if (provider == JobProvider.FREEHIRE && !useFreeHire) {
            throw new JobSourceUnavailableException(FREEHIRE, null);
        }

        // Both sources start immediately. These tasks only call external APIs, so
        // they don't need the logged-in user. That lookup happens below, on the
        // request thread.
        CompletableFuture<List<JobResponse>> jobSpyFuture = useJobSpy
                ? CompletableFuture.supplyAsync(() -> fetchFromJobSpy(request), executor) : null;
        CompletableFuture<List<JobResponse>> freeHireFuture = useFreeHire
                ? CompletableFuture.supplyAsync(() -> freeHireClient.search(request), executor) : null;

        List<String> failedSources = new ArrayList<>();
        List<JobResponse> jobSpyJobs = collect(JOBSPY, jobSpyFuture, failedSources);
        List<JobResponse> freeHireJobs = collect(FREEHIRE, freeHireFuture, failedSources);

        int activeSources = (useJobSpy ? 1 : 0) + (useFreeHire ? 1 : 0);
        if (failedSources.size() == activeSources) {
            throw new JobSourceUnavailableException("job search", null);
        }

        List<JobResponse> merged = removeDuplicateUrls(interleave(jobSpyJobs, freeHireJobs));
        markAlreadyAppliedJobs(merged);

        log.info("Job search: jobspy={}, freehire={}, merged={}, failed={}",
                jobSpyJobs.size(), freeHireJobs.size(), merged.size(), failedSources);

        JobSearchResponse response = new JobSearchResponse();
        response.setJobs(merged);
        response.setCount(merged.size());
        response.setFailedSources(failedSources);
        return response;
    }

    private List<JobResponse> fetchFromJobSpy(JobSearchRequest request) {
        JobSearchResponse response = jobSearchRestClient.post()
                .uri("/search")
                .body(request)
                .retrieve()
                .body(JobSearchResponse.class);

        return response == null || response.getJobs() == null ? List.of() : response.getJobs();
    }

    // Waits for one source. Any failure is recorded and swallowed here, so one
    // source being down never takes the other one's results with it.
    private List<JobResponse> collect(String name, CompletableFuture<List<JobResponse>> future,
                                      List<String> failedSources) {
        if (future == null) {
            return List.of();
        }

        try {
            return future.get(SOURCE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            log.warn("{} search timed out after {}s", name, SOURCE_TIMEOUT_SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("{} search was interrupted", name);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            log.warn("{} search failed: {}", name, cause.getMessage());
        }

        failedSources.add(name);
        return List.of();
    }

    // Alternates between sources so neither one owns the top of the list.
    // Each source keeps its own relevance order.
    private List<JobResponse> interleave(List<JobResponse> first, List<JobResponse> second) {
        List<JobResponse> merged = new ArrayList<>(first.size() + second.size());
        int longest = Math.max(first.size(), second.size());

        for (int i = 0; i < longest; i++) {
            if (i < first.size()) merged.add(first.get(i));
            if (i < second.size()) merged.add(second.get(i));
        }
        return merged;
    }

    // Exact-URL duplicates only. Matching on company + title would wrongly merge
    // the same role posted in different cities.
    private List<JobResponse> removeDuplicateUrls(List<JobResponse> jobs) {
        Set<String> seen = new HashSet<>();
        List<JobResponse> unique = new ArrayList<>();

        for (JobResponse job : jobs) {
            String url = job.getJobUrl();
            if (url == null || seen.add(url)) {
                unique.add(job);
            }
        }
        return unique;
    }

    private void markAlreadyAppliedJobs(List<JobResponse> jobs) {
        if (jobs.isEmpty()) return;

        Long userId = authUtil.getCurrentUserId();

        Set<String> activeAppliedUrls = applicationRepository
                .findByUserIdAndStatusNotIn(userId, TERMINAL_STATUSES)
                .stream()
                .map(app -> app.getJobUrl())
                .filter(url -> url != null)
                .collect(Collectors.toSet());

        for (JobResponse job : jobs) {
            if (job.getJobUrl() != null && activeAppliedUrls.contains(job.getJobUrl())) {
                job.setAlreadyApplied(true);
            }
        }
    }
}