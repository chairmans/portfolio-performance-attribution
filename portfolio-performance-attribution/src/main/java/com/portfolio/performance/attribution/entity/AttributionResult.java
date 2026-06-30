package com.portfolio.performance.attribution.entity;

import com.portfolio.performance.attribution.model.ProcessingStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * JPA entity representing a processed portfolio performance attribution result.
 * This entity provides audit trail and enables idempotency checking.
 */
@Entity
@Table(name = "attribution_results", indexes = {
    @Index(name = "idx_request_id", columnList = "request_id", unique = true),
    @Index(name = "idx_portfolio_date", columnList = "portfolio_id,valuation_date"),
    @Index(name = "idx_processed_at", columnList = "processed_at")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttributionResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Unique request identifier - must be unique to prevent duplicate processing.
     */
    @Column(name = "request_id", nullable = false, unique = true, length = 100)
    private String requestId;

    @Column(name = "request_hash", length = 64)
    private String requestHash;

    @Column(name = "portfolio_id", nullable = false, length = 50)
    private String portfolioId;

    @Column(name = "valuation_date", nullable = false)
    private LocalDate valuationDate;

    @Column(name = "total_contribution_pct", nullable = false, precision = 10, scale = 6)
    private BigDecimal totalContributionPct;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private ProcessingStatus status;

    @Column(name = "degraded", nullable = false)
    private Boolean degraded;

    @Column(name = "warnings", length = 10000)
    private String warnings; // JSON serialized warnings

    @Column(name = "group_contributions", nullable = false, length = 10000)
    private String groupContributions; // JSON serialized group contributions

    @Column(name = "requested_by", length = 100)
    private String requestedBy;

    @Column(name = "currency", length = 10)
    private String currency;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }
}


