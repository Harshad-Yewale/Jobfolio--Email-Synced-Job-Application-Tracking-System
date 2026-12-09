package com.harshadcodes.jobfolio.controller;

import com.harshadcodes.jobfolio.dto.request.JobSearchRequest;
import com.harshadcodes.jobfolio.dto.response.JobResponse;
import com.harshadcodes.jobfolio.service.FreeHireClient;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class FreeHireTestController {

    private final FreeHireClient freeHireClient;

    @GetMapping("/api/test/freehire")
    public List<JobResponse> test(@RequestParam String q,
                                  @RequestParam(defaultValue = "India") String location,
                                  @RequestParam(required = false) Integer hoursOld,
                                  @RequestParam(defaultValue = "15") int limit) {
        JobSearchRequest request = new JobSearchRequest();
        request.setSearchTerm(q);
        request.setLocation(location);
        request.setResultsWanted(limit);
        request.setHoursOld(hoursOld);
        return freeHireClient.search(request);
    }
}