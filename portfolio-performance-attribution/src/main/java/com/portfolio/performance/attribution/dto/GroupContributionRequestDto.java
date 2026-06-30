package com.portfolio.performance.attribution.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * DTO representing a single asset group in the attribution calculation request.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GroupContributionRequestDto {

    private String groupName;

    private BigDecimal weightPct;

    /**
     * Market/primary return percentage. Can be null if using fallback.
     */
    private BigDecimal returnPct;

    /**
     * Fallback return percentage to use if primary return is unavailable.
     */
    private BigDecimal fallbackReturnPct;
}

