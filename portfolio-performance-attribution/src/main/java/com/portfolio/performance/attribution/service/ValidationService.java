package com.portfolio.performance.attribution.service;

import com.portfolio.performance.attribution.dto.AttributionRequestDto;
import com.portfolio.performance.attribution.dto.GroupContributionRequestDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Service for validating portfolio attribution inputs.
 * Ensures data consistency and business rule compliance.
 */
@Slf4j
@Service
public class ValidationService {

    private static final BigDecimal MIN_TOTAL_WEIGHT = new BigDecimal("99");
    private static final BigDecimal MAX_TOTAL_WEIGHT = new BigDecimal("101");

    /**
     * Validates the entire attribution request.
     *
     * @param request the attribution request to validate
     * @return list of validation errors (empty if valid)
     */
    public List<String> validateAttributionRequest(AttributionRequestDto request) {
        List<String> errors = new ArrayList<>();

        // Validate request ID
        if (request.getRequestId() == null || request.getRequestId().isBlank()) {
            errors.add("requestId is required and cannot be blank");
        }

        // Validate portfolio ID
        if (request.getPortfolioId() == null || request.getPortfolioId().isBlank()) {
            errors.add("portfolioId is required and cannot be blank");
        }

        // Validate valuation date
        if (request.getValuationDate() == null) {
            errors.add("valuationDate is required");
        }

        // Validate groups
        if (request.getGroups() == null || request.getGroups().isEmpty()) {
            errors.add("At least one group is required");
        } else {
            errors.addAll(validateGroups(request.getGroups()));
        }

        return errors;
    }

    /**
     * Validates asset groups - specifically checks total weight percentage.
     * Weight must be between 99% and 101% (allowing for rounding).
     *
     * @param groups list of asset groups to validate
     * @return list of validation errors (empty if valid)
     */
    public List<String> validateGroups(List<GroupContributionRequestDto> groups) {
        List<String> errors = new ArrayList<>();

        if (groups == null || groups.isEmpty()) {
            errors.add("Groups list cannot be empty");
            return errors;
        }

        // Validate individual groups
        for (GroupContributionRequestDto group : groups) {
            if (group.getGroupName() == null || group.getGroupName().isBlank()) {
                errors.add("Group name cannot be blank");
            }
            if (group.getWeightPct() == null) {
                errors.add("Weight percentage is required for group: " + group.getGroupName());
            } else if (group.getWeightPct().compareTo(BigDecimal.ZERO) <= 0) {
                errors.add("Weight percentage must be positive for group: " + group.getGroupName());
            }

        }

        // Validate total weight
        BigDecimal totalWeight = groups.stream()
            .map(GroupContributionRequestDto::getWeightPct)
            .filter(w -> w != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalWeight.compareTo(MIN_TOTAL_WEIGHT) < 0 ||
            totalWeight.compareTo(MAX_TOTAL_WEIGHT) > 0) {
            errors.add(String.format(
                "Total weight percentage must be between %s%% and %s%%, got %s%%",
                MIN_TOTAL_WEIGHT, MAX_TOTAL_WEIGHT, totalWeight
            ));
            log.warn("Weight validation failed: total weight = {}", totalWeight);
        }

        return errors;
    }
}

