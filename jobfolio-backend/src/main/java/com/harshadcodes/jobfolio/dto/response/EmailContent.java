package com.harshadcodes.jobfolio.dto.response;

public record EmailContent(
        String messageId,
        String subject,
        String from,
        String body
) {}