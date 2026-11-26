package com.harshadcodes.jobfolio.entity;

public enum EmailProcessingStatus {
    COMPLETED,
    NOT_JOB,
    REVIEW_REQUIRED,
    RETRYABLE,   // AI call failed, will be retried on later syncs
    FAILED       // gave up after repeated failures, or decision logic crashed
}