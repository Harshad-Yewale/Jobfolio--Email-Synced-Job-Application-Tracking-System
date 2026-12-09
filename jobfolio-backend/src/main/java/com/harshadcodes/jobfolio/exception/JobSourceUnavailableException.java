package com.harshadcodes.jobfolio.exception;

public class JobSourceUnavailableException extends RuntimeException {

    private final String source;

    public JobSourceUnavailableException(String source, Throwable cause) {
        super(source + " is temporarily unavailable", cause);
        this.source = source;
    }

    public String getSource() {
        return source;
    }
}