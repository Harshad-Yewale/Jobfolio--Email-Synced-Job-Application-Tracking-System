package com.harshadcodes.jobfolio.exception;

import org.springframework.http.HttpStatus;

public class JobSearchAccessException extends RuntimeException {

    private final HttpStatus status;

    public JobSearchAccessException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}