package com.portfolio.performance.attribution.model;

/**
 * Enum representing the overall processing status of attribution calculation.
 * VALID: All inputs valid, all pricing available
 * DEGRADED: Some pricing unavailable but fallback available or acceptable partial result
 * REVIEW_REQUIRED: Multiple groups missing pricing and no fallback, requires manual review
 * INVALID_INPUT: Input validation failed (e.g., weight percentage out of range)
 * DUPLICATE_REQUEST: Duplicate requestId detected within context
 */
public enum ProcessingStatus {
    VALID,
    DEGRADED,
    REVIEW_REQUIRED,
    INVALID_INPUT,
    DUPLICATE_REQUEST
}

