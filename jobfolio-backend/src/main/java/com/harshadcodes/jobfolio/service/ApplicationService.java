package com.harshadcodes.jobfolio.service;

import com.harshadcodes.jobfolio.dto.request.CreateApplicationRequest;
import com.harshadcodes.jobfolio.entity.Application;
import com.harshadcodes.jobfolio.entity.ApplicationStatus;
import com.harshadcodes.jobfolio.exception.DuplicateApplicationException;
import com.harshadcodes.jobfolio.repository.ApplicationRepository;
import com.harshadcodes.jobfolio.util.AuthUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.harshadcodes.jobfolio.entity.ApplicationEvent;
import com.harshadcodes.jobfolio.repository.ApplicationEventRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final AuthUtil authUtil;
    private final ApplicationEventRepository applicationEventRepository;

    public Application createApplication(CreateApplicationRequest request) {
        Long userId = authUtil.getCurrentUserId();

        if (request.getJobUrl() != null) {
            List<Application> existing = applicationRepository.findByUserIdAndJobUrlAndStatusNotIn(
                    userId, request.getJobUrl(),
                    List.of(ApplicationStatus.ACCEPTED, ApplicationStatus.REJECTED)
            );

            if (!existing.isEmpty()) {
                throw new DuplicateApplicationException("You already have an active application for this job");
            }
        }

        Application application = new Application();
        application.setUserId(userId);
        application.setJobTitle(request.getJobTitle());
        application.setCompany(request.getCompany());
        application.setJobUrl(request.getJobUrl());
        application.setLocation(request.getLocation());
        application.setSource(request.getSource());

        Application saved = applicationRepository.save(application);
        recordCreationEvent(saved, "MANUAL");
        return saved;
    }

    // Used by background Gmail/AI processing where there's no HTTP session to
    // read the current user from. The regular createApplication() stays as-is
    // for controller use.
    public Application createApplicationForUser(Long userId, String jobTitle, String company,
                                                String jobUrl, String location, String source,
                                                String eventSource) {
        List<ApplicationStatus> terminal = List.of(ApplicationStatus.ACCEPTED, ApplicationStatus.REJECTED);

        if (jobUrl != null) {
            List<Application> existing = applicationRepository.findByUserIdAndJobUrlAndStatusNotIn(
                    userId, jobUrl, terminal);
            if (!existing.isEmpty()) {
                throw new DuplicateApplicationException("An active application already exists for this job");
            }
        } else {
            // No URL to check (common for AI-detected applications) - fall back
            // to company + job title as the duplicate signal instead
            List<Application> existing = applicationRepository
                    .findByUserIdAndCompanyIgnoreCaseAndJobTitleIgnoreCaseAndStatusNotIn(
                            userId, company, jobTitle, terminal);
            if (!existing.isEmpty()) {
                throw new DuplicateApplicationException("An active application already exists for this job");
            }
        }

        Application application = new Application();
        application.setUserId(userId);
        application.setJobTitle(jobTitle);
        application.setCompany(company);
        application.setJobUrl(jobUrl);
        application.setLocation(location);
        application.setSource(source);

        application.setLastStatusSource(eventSource);
        Application saved = applicationRepository.save(application);
        recordCreationEvent(saved, eventSource);
        return saved;
    }

    public List<Application> getMyApplications() {
        return applicationRepository.findByUserId(authUtil.getCurrentUserId());
    }

    public Application getApplicationOwnedByUser(Long id) {
        return applicationRepository.findByIdAndUserId(id, authUtil.getCurrentUserId())
                .orElseThrow(() -> new RuntimeException("Application not found"));
    }

    public void deleteApplication(Long id) {
        Application application = getApplicationOwnedByUser(id);
        applicationRepository.delete(application);
    }

    private void recordCreationEvent(Application application, String eventSource) {
        ApplicationEvent event = new ApplicationEvent();
        event.setApplicationId(application.getId());
        event.setOldStatus(null);
        event.setNewStatus(application.getStatus());
        event.setSource(eventSource);
        applicationEventRepository.save(event);
    }
}