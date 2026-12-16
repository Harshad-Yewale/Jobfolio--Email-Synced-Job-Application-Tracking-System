package com.harshadcodes.jobfolio.service;

import com.harshadcodes.jobfolio.dto.freehire.FreeHireSearchResponse;
import com.harshadcodes.jobfolio.dto.request.JobSearchRequest;
import com.harshadcodes.jobfolio.dto.response.JobResponse;
import com.harshadcodes.jobfolio.exception.JobSourceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class FreeHireClient {

    private static final Logger log = LoggerFactory.getLogger(FreeHireClient.class);

    private static final String SITE_NAME = "freehire";
    private static final int DEFAULT_LIMIT = 15;
    private static final int MAX_LIMIT = 100;

    private static final Map<String, String> COUNTRY_CODES = Map.ofEntries(
            Map.entry("india", "IN"),
            Map.entry("united states", "US"),
            Map.entry("usa", "US"),
            Map.entry("united kingdom", "GB"),
            Map.entry("uk", "GB"),
            Map.entry("germany", "DE"),
            Map.entry("canada", "CA"),
            Map.entry("australia", "AU"),
            Map.entry("singapore", "SG"),
            Map.entry("united arab emirates", "AE"),
            Map.entry("uae", "AE"),
            Map.entry("netherlands", "NL"),
            Map.entry("ireland", "IE"),
            Map.entry("france", "FR")
    );

    private static final Set<String> NO_GEOGRAPHY = Set.of("remote", "anywhere", "worldwide", "global");

    private record Geography(String countryCode, String city) {}

    private final RestClient restClient;
    private final boolean enabled;

    public FreeHireClient(
            @Value("${jobfolio.freehire.base-url:https://freehire.me/api/v1}") String baseUrl,
            @Value("${jobfolio.freehire.enabled:false}") boolean enabled) {

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(8));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .defaultHeader("User-Agent", "Jobfolio/1.0 (portfolio project)")
                .build();
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public List<JobResponse> search(JobSearchRequest request) {
        if (!enabled || request.getSearchTerm() == null || request.getSearchTerm().isBlank()) {
            return List.of();
        }

        String term = request.getSearchTerm().trim();
        int limit = clampLimit(request.getResultsWanted());
        Geography geography = resolveGeography(request.getLocation());
        Integer postedWithinDays = toDays(request.getHoursOld());

        FreeHireSearchResponse response;
        try {
            response = restClient.get()
                    .uri(uriBuilder -> {
                        // Values go in as template variables so characters like "+"
                        // (C++) are encoded properly instead of read as spaces
                        Map<String, Object> vars = new HashMap<>();

                        uriBuilder.path("/jobs/search");
                        uriBuilder.queryParam("q", "{q}");
                        vars.put("q", term);
                        uriBuilder.queryParam("limit", "{limit}");
                        vars.put("limit", limit);

                        if (geography.countryCode() != null) {
                            uriBuilder.queryParam("countries", "{countries}");
                            vars.put("countries", geography.countryCode());
                        } else if (geography.city() != null) {
                            uriBuilder.queryParam("cities", "{cities}");
                            vars.put("cities", geography.city());
                        }

                        if (postedWithinDays != null) {
                            uriBuilder.queryParam("posted_within_days", "{days}");
                            uriBuilder.queryParam("open_within_days", "{days}");
                            vars.put("days", postedWithinDays);
                        }

                        return uriBuilder.build(vars);
                    })
                    .retrieve()
                    .body(FreeHireSearchResponse.class);
        } catch (RestClientException e) {
            log.warn("FreeHire search failed: {}", e.getMessage());
            throw new JobSourceUnavailableException(SITE_NAME, e);
        }

        if (response == null || response.data() == null) {
            return List.of();
        }

        FreeHireSearchResponse.Meta meta = response.meta();
        if (meta != null && (hasContent(meta.ignoredParams()) || hasContent(meta.ignoredValues()))) {
            log.warn("FreeHire ignored parameters: {} / values: {}", meta.ignoredParams(), meta.ignoredValues());
        }

        List<JobResponse> results = response.data().stream()
                .filter(job -> job.title() != null && job.company() != null)
                .map(this::toJobResponse)
                .toList();

        log.info("FreeHire returned {} jobs (total matching: {})",
                results.size(), meta != null ? meta.total() : null);

        return results;
    }

    private JobResponse toJobResponse(FreeHireSearchResponse.Job job) {
        JobResponse result = new JobResponse();
        result.setTitle(clip(job.title(), 200));
        result.setCompany(clip(job.company(), 200));
        result.setLocation(clip(job.location(), 200));
        result.setJobUrl(resolveUrl(job));
        result.setSite(SITE_NAME);
        result.setDatePosted(shortDate(job.postedAt()));
        // description is deliberately left out: FreeHire sends truncated HTML from
        // third-party pages, and nothing in Jobfolio uses it
        return result;
    }

    private String resolveUrl(FreeHireSearchResponse.Job job) {
        for (String candidate : new String[] { job.url(), job.applyUrl() }) {
            if (isUsableUrl(candidate)) {
                return candidate;
            }
        }
        if (job.publicSlug() != null && !job.publicSlug().isBlank()) {
            return "https://freehire.me/jobs/" + job.publicSlug();
        }
        return null;
    }

    // Third-party data: only plain web links, and only ones that fit the job_url column (500 characters)
    private boolean isUsableUrl(String value) {
        if (value == null || value.isBlank() || value.length() > 500) {
            return false;
        }
        String lower = value.trim().toLowerCase();
        return lower.startsWith("https://") || lower.startsWith("http://");
    }

    // Keeps values inside the database column sizes so Mark Applied and Save can't fail on length
    private String clip(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max - 1) + "…";
    }

    private String shortDate(String postedAt) {
        if (postedAt == null) return null;
        return postedAt.length() >= 10 ? postedAt.substring(0, 10) : postedAt;
    }

    private int clampLimit(Integer requested) {
        if (requested == null || requested < 1) return DEFAULT_LIMIT;
        return Math.min(requested, MAX_LIMIT);
    }

    private Integer toDays(Integer hoursOld) {
        if (hoursOld == null || hoursOld <= 0) return null;
        return (int) Math.ceil(hoursOld / 24.0);
    }

    private Geography resolveGeography(String location) {
        if (location == null || location.isBlank()) {
            return new Geography(null, null);
        }

        String countryCode = null;
        String city = null;

        for (String rawPart : location.split(",")) {
            String part = rawPart.trim();
            String key = part.toLowerCase();

            if (key.isEmpty() || NO_GEOGRAPHY.contains(key)) continue;

            String code = COUNTRY_CODES.get(key);
            if (code != null) {
                countryCode = code;
            } else if (city == null) {
                city = part;
            }
        }

        // City and country filters widen each other on FreeHire, so a search
        // that names a city sends only the city, and a country-only search
        // sends only the country
        return city != null ? new Geography(null, city) : new Geography(countryCode, null);
    }

    private boolean hasContent(Object value) {
        if (value == null) return false;
        if (value instanceof Collection<?> collection) return !collection.isEmpty();
        if (value instanceof Map<?, ?> map) return !map.isEmpty();
        return !value.toString().isBlank();
    }
}