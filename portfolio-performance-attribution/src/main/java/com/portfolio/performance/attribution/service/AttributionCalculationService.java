package com.portfolio.performance.attribution.service;

import com.portfolio.performance.attribution.dto.GroupContributionRequestDto;
import com.portfolio.performance.attribution.dto.GroupContributionResponseDto;
import com.portfolio.performance.attribution.model.PricingMode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Service for calculating portfolio performance attribution.
 * Performs mathematical calculations for contribution to return.
 */
@Slf4j
@Service
public class AttributionCalculationService {

    private static final int SCALE = 6;
    private static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    /**
     * Calculates the contribution to return for each group.
     * Formula: groupContribution = (weightPct * returnPct) / 100
     *
     * @param groups list of asset groups with weight and return data
     * @param fallbackUsedGroups set of group names for which fallback pricing was used
     * @return list of group contribution responses with calculated values
     */
    public List<GroupContributionResponseDto> calculateGroupContributions(
            List<GroupContributionRequestDto> groups,
            java.util.Set<String> fallbackUsedGroups) {

        List<GroupContributionResponseDto> contributions = new ArrayList<>();

        for (GroupContributionRequestDto group : groups) {
            BigDecimal contribution = calculateContribution(group.getWeightPct(), group.getReturnPct());
            PricingMode mode = fallbackUsedGroups.contains(group.getGroupName())
                ? PricingMode.FALLBACK_USED
                : PricingMode.PRIMARY;

            GroupContributionResponseDto response = GroupContributionResponseDto.builder()
                .groupName(group.getGroupName())
                .contributionPct(contribution)
                .pricingMode(mode)
                .build();

            contributions.add(response);
            log.debug("Calculated contribution for {}: {} (weight={}, return={}, mode={})",
                     group.getGroupName(), contribution, group.getWeightPct(), group.getReturnPct(), mode);
        }

        return contributions;
    }

    /**
     * Calculates total contribution across all groups (sum of individual contributions).
     *
     * @param contributions list of individual group contributions
     * @return total contribution percentage
     */
    public BigDecimal calculateTotalContribution(List<GroupContributionResponseDto> contributions) {
        BigDecimal total = contributions.stream()
            .map(GroupContributionResponseDto::getContributionPct)
            .filter(c -> c != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        log.info("Calculated total contribution: {}", total);
        return total;
    }

    /**
     * Calculates the contribution for a single group.
     * Formula: (weight * return) / 100
     *
     * @param weight the weight percentage of the group
     * @param returnPct the return percentage of the group
     * @return the calculated contribution percentage
     */
    private BigDecimal calculateContribution(BigDecimal weight, BigDecimal returnPct) {
        if (weight == null || returnPct == null) {
            return BigDecimal.ZERO;
        }

        return weight.multiply(returnPct)
            .divide(HUNDRED, SCALE, ROUNDING_MODE);
    }

    /**
     * Tracks which groups are using fallback pricing.
     *
     * @param originalGroups original groups from request
     * @param processedGroups groups after fallback processing
     * @return set of group names using fallback
     */
    public java.util.Set<String> identifyFallbackUsedGroups(
            List<GroupContributionRequestDto> originalGroups,
            List<GroupContributionRequestDto> processedGroups) {

        java.util.Set<String> fallbackGroups = new java.util.HashSet<>();

        for (GroupContributionRequestDto original : originalGroups) {
            boolean hadPrimary = original.getReturnPct() != null &&
                                original.getReturnPct().compareTo(BigDecimal.ZERO) != 0;

            if (!hadPrimary && original.getFallbackReturnPct() != null &&
                original.getFallbackReturnPct().compareTo(BigDecimal.ZERO) != 0) {
                fallbackGroups.add(original.getGroupName());
            }
        }

        return fallbackGroups;
    }
}

