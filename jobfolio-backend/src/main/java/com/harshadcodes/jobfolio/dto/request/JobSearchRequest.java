package com.harshadcodes.jobfolio.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

@Data
public class JobSearchRequest {

    @NotBlank(message = "Search term is required")
    @JsonProperty("search_term")
    private String searchTerm;

    private String location = "India";

    @JsonProperty("results_wanted")
    private Integer resultsWanted = 15;

    @JsonProperty("site_names")
    private List<String> siteNames = List.of("indeed", "linkedin");

    @JsonProperty("hours_old")
    private Integer hoursOld;

    // Which source(s) to search. Accepted from the frontend, but WRITE_ONLY keeps it
    // out of the body that is forwarded to the Python service
    @JsonProperty(value = "provider", access = JsonProperty.Access.WRITE_ONLY)
    private JobProvider provider = JobProvider.ALL;
}