package com.portfolio.performance.attribution.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.performance.attribution.dto.AttributionRequestDto;
import com.portfolio.performance.attribution.dto.AttributionResponseDto;
import com.portfolio.performance.attribution.dto.GroupContributionRequestDto;
import com.portfolio.performance.attribution.dto.GroupContributionResponseDto;
import com.portfolio.performance.attribution.entity.AttributionResult;
import com.portfolio.performance.attribution.model.ProcessingStatus;
import com.portfolio.performance.attribution.repository.AttributionResultRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Main orchestration service for portfolio performance attribution.
 * Handles the complete workflow including validation, calculation, resilience handling, and persistence.
 * Provides idempotent behavior through request ID tracking.
 */
@Slf4j
@Service
@Transactional
public class AttributionService {

    private final ValidationService validationService;
    private final AttributionCalculationService calculationService;
    private final ResiliencyService resiliencyService;
    private final AttributionResultRepository repository;
    private final ObjectMapper objectMapper;

    public AttributionService(
            ValidationService validationService,
            AttributionCalculationService calculationService,
            ResiliencyService resiliencyService,
            AttributionResultRepository repository,
            ObjectMapper objectMapper) {
        this.validationService = validationService;
        this.calculationService = calculationService;
        this.resiliencyService = resiliencyService;
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    /**
     * Processes a portfolio performance attribution request.
     * Implements complete workflow: validation, idempotency check, calculation, and persistence.
     *
     * @param request the attribution request
     * @return the attribution response
     * @throws IllegalArgumentException if input validation fails
     */
    public AttributionResponseDto processAttribution(AttributionRequestDto request) {
        String requestId = request.getRequestId();
        log.info("Processing attribution request: requestId={}, portfolioId={}, valuationDate={}",
                requestId, request.getPortfolioId(), request.getValuationDate());

        // Step 1: Validate input before any idempotency/cache lookup
        List<String> validationErrors = validationService.validateAttributionRequest(request);
        if (!validationErrors.isEmpty()) {
            log.warn("Validation failed for requestId={}: {}", requestId, validationErrors);
            throw new IllegalArgumentException("Validation failed: " + String.join("; ", validationErrors));
        }

        String requestHash = calculateRequestHash(request);

        // Step 2: Check for duplicate/idempotent request
        Optional<AttributionResult> existingResult = repository.findByRequestId(requestId);
        if (existingResult.isPresent()) {
            validateIdempotentRequest(existingResult.get(), requestHash);
            log.info("Duplicate request detected: requestId={}. Returning cached result.", requestId);
            return convertEntityToResponse(existingResult.get());
        }

        try {
            // Step 3: Evaluate resiliency and apply fallback
            ResiliencyService.ResilienceEvaluation evaluation =
                resiliencyService.evaluateResiliency(request.getGroups());

            // Step 4: Identify which groups will use fallback before mutating returnPct
            Set<String> fallbackUsedGroups = calculationService.identifyFallbackUsedGroups(
                request.getGroups(), request.getGroups());

            // Step 5: Apply fallback pricing where applicable
            resiliencyService.applyFallbackPricing(request.getGroups());

            // Step 6: Calculate group contributions
            List<GroupContributionResponseDto> groupContributions =
                calculationService.calculateGroupContributions(request.getGroups(), fallbackUsedGroups);

            // Step 7: Calculate total contribution
            java.math.BigDecimal totalContribution = calculationService.calculateTotalContribution(groupContributions);

            // Step 8: Build response
            AttributionResponseDto response = AttributionResponseDto.builder()
                .requestId(requestId)
                .portfolioId(request.getPortfolioId())
                .valuationDate(request.getValuationDate())
                .totalContributionPct(totalContribution)
                .groupContributions(groupContributions)
                .status(evaluation.status)
                .degraded(evaluation.isDegraded)
                .warnings(evaluation.warnings)
                .processedAt(Instant.now())
                .build();

            // Step 9: Persist result for audit trail and idempotency
            persistResult(request, response, requestHash);

            log.info("Attribution processed successfully: requestId={}, status={}, totalContribution={}",
                    requestId, evaluation.status, totalContribution);

            return response;

        } catch (Exception e) {
            log.error("Unexpected error processing attribution requestId={}", requestId, e);
            throw new RuntimeException("Attribution processing failed: " + e.getMessage(), e);
        }
    }

    /**
     * Persists the attribution result to the database for audit trail and idempotency.
     *
     * @param request the original request
     * @param response the calculated response
     */
    private void persistResult(AttributionRequestDto request, AttributionResponseDto response, String requestHash) {
        try {
            String groupContributionsJson = objectMapper.writeValueAsString(response.getGroupContributions());
            String warningsJson = objectMapper.writeValueAsString(response.getWarnings());

            AttributionResult result = AttributionResult.builder()
                .requestId(request.getRequestId())
                .requestHash(requestHash)
                .portfolioId(request.getPortfolioId())
                .valuationDate(request.getValuationDate())
                .totalContributionPct(response.getTotalContributionPct())
                .status(response.getStatus())
                .degraded(response.getDegraded())
                .warnings(warningsJson)
                .groupContributions(groupContributionsJson)
                .requestedBy(request.getRequestedBy())
                .currency(request.getCurrency())
                .processedAt(response.getProcessedAt())
                .build();

            repository.save(result);
            log.debug("Attribution result persisted: id={}, requestId={}", result.getId(), request.getRequestId());

        } catch (Exception e) {
            log.error("Error persisting attribution result for requestId={}", request.getRequestId(), e);
            throw new RuntimeException("Failed to persist attribution result", e);
        }
    }

    /**
     * Converts a persisted entity back to a response DTO.
     *
     * @param entity the attribution result entity
     * @return the response DTO
     */
    private AttributionResponseDto convertEntityToResponse(AttributionResult entity) {
        try {
            @SuppressWarnings("unchecked")
            List<GroupContributionResponseDto> groupContributions =
                objectMapper.readValue(entity.getGroupContributions(),
                    objectMapper.getTypeFactory().constructCollectionType(List.class, GroupContributionResponseDto.class));

            @SuppressWarnings("unchecked")
            List<String> warnings = objectMapper.readValue(entity.getWarnings(),
                objectMapper.getTypeFactory().constructCollectionType(List.class, String.class));

            return AttributionResponseDto.builder()
                .requestId(entity.getRequestId())
                .portfolioId(entity.getPortfolioId())
                .valuationDate(entity.getValuationDate())
                .totalContributionPct(entity.getTotalContributionPct())
                .groupContributions(groupContributions)
                .status(entity.getStatus())
                .degraded(entity.getDegraded())
                .warnings(warnings)
                .processedAt(entity.getProcessedAt())
                .build();
        } catch (Exception e) {
            log.error("Error converting entity to response for requestId={}", entity.getRequestId(), e);
            throw new RuntimeException("Failed to convert entity to response", e);
        }
    }

    private void validateIdempotentRequest(AttributionResult existingResult, String requestHash) {
        String existingHash = existingResult.getRequestHash();
        if (existingHash == null || existingHash.isBlank()) {
            throw new IllegalArgumentException(
                "requestId has already been used by an older result that cannot be verified. Use a new requestId."
            );
        }
        if (!existingHash.equals(requestHash)) {
            throw new IllegalArgumentException(
                "requestId has already been used for a different request payload. Use a new requestId."
            );
        }
    }

    private String calculateRequestHash(AttributionRequestDto request) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(buildCanonicalRequest(request).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private String buildCanonicalRequest(AttributionRequestDto request) {
        StringBuilder canonical = new StringBuilder();
        canonical.append("requestId=").append(nullToEmpty(request.getRequestId()));
        canonical.append("|portfolioId=").append(nullToEmpty(request.getPortfolioId()));
        canonical.append("|valuationDate=").append(request.getValuationDate());
        canonical.append("|currency=").append(nullToEmpty(request.getCurrency()));
        canonical.append("|requestedBy=").append(nullToEmpty(request.getRequestedBy()));
        canonical.append("|groups=");

        List<GroupContributionRequestDto> groups = new ArrayList<>(request.getGroups());
        groups.sort(Comparator.comparing(g -> nullToEmpty(g.getGroupName())));
        for (GroupContributionRequestDto group : groups) {
            canonical.append("[");
            canonical.append(nullToEmpty(group.getGroupName())).append(",");
            canonical.append(formatDecimal(group.getWeightPct())).append(",");
            canonical.append(formatDecimal(group.getReturnPct())).append(",");
            canonical.append(formatDecimal(group.getFallbackReturnPct()));
            canonical.append("]");
        }
        return canonical.toString();
    }

    private String formatDecimal(java.math.BigDecimal value) {
        return value == null ? "null" : value.stripTrailingZeros().toPlainString();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}

