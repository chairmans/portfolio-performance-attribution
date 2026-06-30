package com.portfolio.performance.attribution.repository;

import com.portfolio.performance.attribution.entity.AttributionResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Repository interface for accessing attribution results from the database.
 * Provides CRUD operations and custom query methods for idempotency and audit.
 */
@Repository
public interface AttributionResultRepository extends JpaRepository<AttributionResult, Long> {

    /**
     * Find an attribution result by its unique request ID.
     * Used for idempotency checking.
     *
     * @param requestId the unique request identifier
     * @return Optional containing the attribution result if found
     */
    Optional<AttributionResult> findByRequestId(String requestId);

    /**
     * Find all attribution results for a specific portfolio and valuation date.
     * Used for audit trail and historical analysis.
     *
     * @param portfolioId the portfolio identifier
     * @param valuationDate the valuation date
     * @return list of attribution results
     */
    List<AttributionResult> findByPortfolioIdAndValuationDate(String portfolioId, LocalDate valuationDate);

    /**
     * Check if an attribution with the given request ID exists.
     *
     * @param requestId the unique request identifier
     * @return true if exists, false otherwise
     */
    boolean existsByRequestId(String requestId);
}

