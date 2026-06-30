package com.portfolio.performance.attribution.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * DTO representing a portfolio performance attribution calculation request.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttributionRequestDto {

    /**
     * Unique request identifier for idempotency and tracking.
     */
    private String requestId;

    /**
     * Portfolio identifier.
     */
    private String portfolioId;

    /**
     * Valuation date for the attribution calculation.
     */
    private LocalDate valuationDate;

    /**
     * List of asset groups with weights and returns.
     */
    private List<GroupContributionRequestDto> groups;

    /**
     * Currency code (e.g., USD, EUR).
     */
    private String currency;

    /**
     * User who requested the attribution calculation.
     */
    private String requestedBy;
}

