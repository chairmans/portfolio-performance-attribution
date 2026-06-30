package com.portfolio.performance.attribution.controller;

import com.portfolio.performance.attribution.dto.AttributionRequestDto;
import com.portfolio.performance.attribution.dto.AttributionResponseDto;
import com.portfolio.performance.attribution.service.AttributionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for portfolio performance attribution API.
 * Provides endpoint for calculating contribution to return with resilient pricing fallback.
 */
@Slf4j
@RestController
@RequestMapping("/api/performance")
public class AttributionController {

    private final AttributionService attributionService;

    public AttributionController(AttributionService attributionService) {
        this.attributionService = attributionService;
    }

    /**
     * POST endpoint for calculating portfolio performance attribution.
     *
     * Request body should contain:
     * - requestId: unique identifier for tracking and idempotency
     * - portfolioId: portfolio identifier
     * - valuationDate: valuation date (YYYY-MM-DD format)
     * - groups: list of asset groups with weights and returns
     * - currency: currency code
     * - requestedBy: user identifier
     *
     * Response includes:
     * - totalContributionPct: sum of group contributions
     * - groupContributions: individual group contributions with pricing mode
     * - status: VALID, DEGRADED, REVIEW_REQUIRED, or INVALID_INPUT
     * - degraded: flag indicating if fallback/degraded processing was used
     * - warnings: list of processing warnings
     * - processedAt: timestamp of processing
     *
     * @param request the attribution request
     * @return the attribution response with calculated contribution and status
     */
    @PostMapping("/attribution")
    public ResponseEntity<?> calculateAttribution(@RequestBody AttributionRequestDto request) {
        log.info("Received attribution request: requestId={}", request.getRequestId());

        try {
            AttributionResponseDto response = attributionService.processAttribution(request);
            log.info("Attribution response prepared: requestId={}, status={}",
                    response.getRequestId(), response.getStatus());
            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            log.warn("Bad request for attribution: {}", e.getMessage());
            return ResponseEntity.badRequest()
                .body(new ErrorResponse("INVALID_INPUT", e.getMessage()));

        } catch (Exception e) {
            log.error("Internal error processing attribution", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("INTERNAL_ERROR", "An unexpected error occurred: " + e.getMessage()));
        }
    }

    /**
     * Health check endpoint for service availability.
     *
     * @return simple health status
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Portfolio Performance Attribution Service is UP");
    }

    /**
     * Simple error response DTO for error cases.
     */
    public static class ErrorResponse {
        public String errorCode;
        public String message;

        public ErrorResponse(String errorCode, String message) {
            this.errorCode = errorCode;
            this.message = message;
        }

        // Getters for JSON serialization
        public String getErrorCode() {
            return errorCode;
        }

        public String getMessage() {
            return message;
        }
    }
}

