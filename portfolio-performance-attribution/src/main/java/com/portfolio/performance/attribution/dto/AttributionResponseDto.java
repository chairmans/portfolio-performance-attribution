package com.portfolio.performance.attribution.dto;

import com.portfolio.performance.attribution.model.ProcessingStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * DTO representing the response for a portfolio performance attribution calculation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttributionResponseDto {

    /**
     * Echo of the request ID for tracking and idempotency verification.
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
     * Total contribution to return across all groups (sum of individual contributions).
     */
    private BigDecimal totalContributionPct;

    /**
     * List of individual group contributions with pricing mode information.
     */
    private List<GroupContributionResponseDto> groupContributions;

    /**
     * Overall processing status indicating validity and resiliency mode.
     */
    private ProcessingStatus status;

    /**
     * Flag indicating whether degraded processing was used (some groups missing pricing).
     */
    private Boolean degraded;

    /**
     * List of processing warnings for transparency on fallback usage and degradation.
     */
    private List<String> warnings;

    /**
     * Timestamp when the attribution was processed.
     */
    private Instant processedAt;
}

