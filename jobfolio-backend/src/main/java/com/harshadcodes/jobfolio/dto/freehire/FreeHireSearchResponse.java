package com.harshadcodes.jobfolio.dto.freehire;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

// Only the fields Jobfolio uses. FreeHire sends many more; ignoreUnknown skips them.
@JsonIgnoreProperties(ignoreUnknown = true)
public record FreeHireSearchResponse(List<Job> data, Meta meta) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Job(
            @JsonProperty("public_slug") String publicSlug,
            String title,
            String company,
            String location,
            String url,
            @JsonProperty("apply_url") String applyUrl,
            @JsonProperty("posted_at") String postedAt
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Meta(
            Long total,
            @JsonProperty("ignored_params") Object ignoredParams,
            @JsonProperty("ignored_values") Object ignoredValues
    ) {}
}