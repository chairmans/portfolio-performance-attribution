package com.portfolio.performance.attribution.model;

/**
 * Enum representing the pricing mode used for calculating contribution to return.
 * PRIMARY: Market pricing was available and used
 * FALLBACK_USED: Fallback pricing was used due to unavailability of primary pricing
 */
public enum PricingMode {
    PRIMARY,
    FALLBACK_USED
}

