package com.portfolio.performance.attribution.dto;

import com.portfolio.performance.attribution.model.PricingMode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * DTO representing a group's contribution to portfolio return in the response.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GroupContributionResponseDto {

    private String groupName;

    /**
     * Contribution percentage calculated as (weightPct * returnPct) / 100.
     */
    private BigDecimal contributionPct;

    /**
     * Indicates whether primary or fallback pricing was used.
     */
    private PricingMode pricingMode;
}

