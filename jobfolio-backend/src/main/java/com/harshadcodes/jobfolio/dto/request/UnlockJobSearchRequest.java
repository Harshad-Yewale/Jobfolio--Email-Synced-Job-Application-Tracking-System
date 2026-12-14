package com.harshadcodes.jobfolio.dto.request;

import jakarta.validation.constraints.NotBlank;

public record UnlockJobSearchRequest(@NotBlank(message = "Access code is required") String code)
{

}