package com.portfolio.performance.attribution.service;

import com.portfolio.performance.attribution.dto.GroupContributionRequestDto;
import com.portfolio.performance.attribution.model.ProcessingStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Service for handling resilience patterns in attribution calculation.
 * Manages fallback logic, degradation detection, and status determination.
 */
@Slf4j
@Service
public class ResiliencyService {

    /**
     * Result of resilience evaluation - contains status and warnings.
     */
    public static class ResilienceEvaluation {
        public ProcessingStatus status;
        public List<String> warnings;
        public boolean isDegraded;

        public ResilienceEvaluation(ProcessingStatus status, List<String> warnings, boolean isDegraded) {
            this.status = status;
            this.warnings = warnings;
            this.isDegraded = isDegraded;
        }
    }

    /**
     * Evaluates groups for pricing availability and determines processing status.
     * Applies fallback logic and detects degradation scenarios.
     *
     * @param groups list of asset groups to evaluate
     * @return ResilienceEvaluation containing status, warnings, and degradation flag
     */
    public ResilienceEvaluation evaluateResiliency(List<GroupContributionRequestDto> groups) {
        List<String> warnings = new ArrayList<>();
        List<String> missingGroups = new ArrayList<>();
        List<String> fallbackUsedGroups = new ArrayList<>();

        // Analyze each group for pricing availability
        for (GroupContributionRequestDto group : groups) {
            boolean isPrimaryAvailable = group.getReturnPct() != null &&
                                         group.getReturnPct().compareTo(BigDecimal.ZERO) != 0;
            boolean isFallbackAvailable = group.getFallbackReturnPct() != null &&
                                          group.getFallbackReturnPct().compareTo(BigDecimal.ZERO) != 0;

            if (!isPrimaryAvailable) {
                if (isFallbackAvailable) {
                    fallbackUsedGroups.add(group.getGroupName());
                    warnings.add("Fallback pricing used for " + group.getGroupName());
                    log.debug("Using fallback pricing for group: {}", group.getGroupName());
                } else {
                    missingGroups.add(group.getGroupName());
                    log.warn("No pricing available for group: {}", group.getGroupName());
                }
            }
        }

        // Determine processing status based on missing/fallback groups
        ProcessingStatus status = determineStatus(missingGroups, fallbackUsedGroups, warnings);
        boolean isDegraded = !missingGroups.isEmpty() || !fallbackUsedGroups.isEmpty();

        log.info("Resiliency evaluation completed: status={}, degraded={}, missing={}, fallback_used={}",
                status, isDegraded, missingGroups.size(), fallbackUsedGroups.size());

        return new ResilienceEvaluation(status, warnings, isDegraded);
    }

    /**
     * Determines the overall processing status based on pricing availability.
     * Logic:
     * - If multiple groups missing and no fallback: REVIEW_REQUIRED
     * - If some groups missing or fallback used: DEGRADED
     * - Otherwise: VALID
     *
     * @param missingGroups list of groups with no pricing available
     * @param fallbackUsedGroups list of groups using fallback pricing
     * @param warnings list to append warning messages to
     * @return the determined ProcessingStatus
     */
    private ProcessingStatus determineStatus(List<String> missingGroups,
                                            List<String> fallbackUsedGroups,
                                            List<String> warnings) {

        if (missingGroups.isEmpty() && fallbackUsedGroups.isEmpty()) {
            return ProcessingStatus.VALID;
        }

        if (missingGroups.size() > 1) {
            String message = String.format(
                "Multiple groups missing pricing (%d groups: %s) require manual review",
                missingGroups.size(), String.join(", ", missingGroups)
            );
            warnings.add(message);
            return ProcessingStatus.REVIEW_REQUIRED;
        }

        if (!missingGroups.isEmpty()) {
            String message = String.format(
                "Degraded processing: group '%s' has no pricing available",
                missingGroups.get(0)
            );
            warnings.add(message);
            return ProcessingStatus.DEGRADED;
        }

        if (!fallbackUsedGroups.isEmpty()) {
            return ProcessingStatus.DEGRADED;
        }

        return ProcessingStatus.VALID;
    }

    /**
     * Applies fallback pricing to groups that have no primary pricing.
     * Modifies the return percentage of groups using available fallback.
     *
     * @param groups list of groups to apply fallback to
     */
    public void applyFallbackPricing(List<GroupContributionRequestDto> groups) {
        for (GroupContributionRequestDto group : groups) {
            boolean isPrimaryAvailable = group.getReturnPct() != null &&
                                         group.getReturnPct().compareTo(BigDecimal.ZERO) != 0;

            if (!isPrimaryAvailable && group.getFallbackReturnPct() != null) {
                group.setReturnPct(group.getFallbackReturnPct());
                log.debug("Applied fallback pricing for group: {} -> {}",
                         group.getGroupName(), group.getFallbackReturnPct());
            }
        }
    }
}


