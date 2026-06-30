package com.portfolio.performance.attribution.service;

import com.portfolio.performance.attribution.dto.AttributionRequestDto;
import com.portfolio.performance.attribution.dto.AttributionResponseDto;
import com.portfolio.performance.attribution.dto.GroupContributionRequestDto;
import com.portfolio.performance.attribution.entity.AttributionResult;
import com.portfolio.performance.attribution.model.ProcessingStatus;
import com.portfolio.performance.attribution.repository.AttributionResultRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive integration tests for portfolio performance attribution service.
 * Tests cover valid scenarios, degraded processing, invalid input, and idempotency.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Portfolio Performance Attribution Integration Tests")
public class AttributionServiceIntegrationTest {

    @Autowired
    private AttributionService attributionService;

    @Autowired
    private AttributionResultRepository repository;

    @Autowired
    private ValidationService validationService;

    @Autowired
    private ObjectMapper objectMapper;

    private LocalDate testValuationDate;

    @BeforeEach
    public void setUp() {
        repository.deleteAll();
        testValuationDate = LocalDate.of(2026, 6, 14);
    }

    @Test
    @DisplayName("Test 1: Valid request - all groups with primary pricing")
    public void testValidRequestWithPrimaryPricing() {
        // Arrange
        AttributionRequestDto request = buildValidRequest(
            "ATTR-2001", "PF-2201",
            Arrays.asList(
                GroupContributionRequestDto.builder()
                    .groupName("Equity")
                    .weightPct(new BigDecimal("60"))
                    .returnPct(new BigDecimal("1.5"))
                    .build(),
                GroupContributionRequestDto.builder()
                    .groupName("FixedIncome")
                    .weightPct(new BigDecimal("30"))
                    .returnPct(new BigDecimal("0.4"))
                    .build(),
                GroupContributionRequestDto.builder()
                    .groupName("Cash")
                    .weightPct(new BigDecimal("10"))
                    .returnPct(new BigDecimal("0.05"))
                    .build()
            )
        );

        // Act
        AttributionResponseDto response = attributionService.processAttribution(request);

        // Assert
        assertNotNull(response);
        assertEquals("ATTR-2001", response.getRequestId());
        assertEquals("PF-2201", response.getPortfolioId());
        assertEquals(ProcessingStatus.VALID, response.getStatus());
        assertFalse(response.getDegraded());
        assertEquals(0, response.getWarnings().size());

        // Verify contribution calculation: (60*1.5)/100 + (30*0.4)/100 + (10*0.05)/100 = 0.9 + 0.12 + 0.005 = 1.025
        assertEquals(new BigDecimal("1.025000"), response.getTotalContributionPct());
        assertEquals(3, response.getGroupContributions().size());

        // Verify all groups use PRIMARY pricing
        response.getGroupContributions().forEach(gc ->
            assertEquals(com.portfolio.performance.attribution.model.PricingMode.PRIMARY, gc.getPricingMode())
        );

        // Verify persistence for idempotency
        Optional<AttributionResult> persisted = repository.findByRequestId("ATTR-2001");
        assertTrue(persisted.isPresent());
    }

    @Test
    @DisplayName("Test 2: Degraded scenario - one group with fallback pricing")
    public void testDegradedScenarioWithFallback() {
        // Arrange - Cash group has NO returnPct but has fallbackReturnPct
        AttributionRequestDto request = buildValidRequest(
            "ATTR-2002", "PF-2201",
            Arrays.asList(
                GroupContributionRequestDto.builder()
                    .groupName("Equity")
                    .weightPct(new BigDecimal("60"))
                    .returnPct(new BigDecimal("1.5"))
                    .fallbackReturnPct(null)
                    .build(),
                GroupContributionRequestDto.builder()
                    .groupName("FixedIncome")
                    .weightPct(new BigDecimal("30"))
                    .returnPct(new BigDecimal("0.4"))
                    .fallbackReturnPct(null)
                    .build(),
                GroupContributionRequestDto.builder()
                    .groupName("Cash")
                    .weightPct(new BigDecimal("10"))
                    .returnPct(null)  // No primary pricing
                    .fallbackReturnPct(new BigDecimal("0.05"))  // Has fallback
                    .build()
            )
        );

        // Act
        AttributionResponseDto response = attributionService.processAttribution(request);

        // Assert
        assertNotNull(response);
        assertEquals(ProcessingStatus.DEGRADED, response.getStatus());
        assertTrue(response.getDegraded());
        assertTrue(response.getWarnings().size() > 0);
        assertTrue(response.getWarnings().stream().anyMatch(w -> w.contains("Fallback")));

        // Verify one group uses FALLBACK_USED
        long fallbackCount = response.getGroupContributions().stream()
            .filter(gc -> gc.getPricingMode() == com.portfolio.performance.attribution.model.PricingMode.FALLBACK_USED)
            .count();
        assertEquals(1, fallbackCount, "Expected 1 group using fallback pricing");

        // Verify total contribution calculated correctly with fallback
        assertEquals(new BigDecimal("1.025000"), response.getTotalContributionPct());
    }

    @Test
    @DisplayName("Test 3: Review-required - multiple groups missing pricing without fallback")
    public void testReviewRequiredMultipleMissingGroups() {
        // Arrange - Create scenario with 2+ groups that have returnPct=0 to simulate missing pricing
        // (We use 0 instead of null to pass validation but simulate missing pricing)
        AttributionRequestDto request = buildValidRequest(
            "ATTR-2003", "PF-2201",
            Arrays.asList(
                GroupContributionRequestDto.builder()
                    .groupName("Equity")
                    .weightPct(new BigDecimal("40"))
                    .returnPct(new BigDecimal("1.5"))
                    .fallbackReturnPct(null)
                    .build(),
                GroupContributionRequestDto.builder()
                    .groupName("FixedIncome")
                    .weightPct(new BigDecimal("30"))
                    .returnPct(BigDecimal.ZERO)  // Missing pricing (simulated with 0)
                    .fallbackReturnPct(null)
                    .build(),
                GroupContributionRequestDto.builder()
                    .groupName("Cash")
                    .weightPct(new BigDecimal("30"))
                    .returnPct(BigDecimal.ZERO)  // Missing pricing (simulated with 0)
                    .fallbackReturnPct(null)
                    .build()
            )
        );

        // Act
        AttributionResponseDto response = attributionService.processAttribution(request);

        // Assert - Should get REVIEW_REQUIRED for 2+ missing groups
        assertNotNull(response);
        assertEquals(ProcessingStatus.REVIEW_REQUIRED, response.getStatus());
        assertTrue(response.getDegraded());
        assertTrue(response.getWarnings().stream()
            .anyMatch(w -> w.contains("Multiple groups missing")),
            "Should have warning about multiple groups missing pricing");

        // Verify at least equity with actual return was calculated
        assertTrue(response.getTotalContributionPct().compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    @DisplayName("Test 4: Invalid input - total weight out of range")
    public void testInvalidTotalWeight() {
        // Arrange - total weight is 110%, exceeds max of 101%
        AttributionRequestDto request = buildValidRequest(
            "ATTR-2004", "PF-2201",
            Arrays.asList(
                GroupContributionRequestDto.builder()
                    .groupName("Equity")
                    .weightPct(new BigDecimal("60"))
                    .returnPct(new BigDecimal("1.5"))
                    .build(),
                GroupContributionRequestDto.builder()
                    .groupName("FixedIncome")
                    .weightPct(new BigDecimal("50"))  // Too high - total will be 110%
                    .returnPct(new BigDecimal("0.4"))
                    .build()
            )
        );

        // Act & Assert
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> attributionService.processAttribution(request),
            "Should throw exception for invalid total weight"
        );

        assertTrue(exception.getMessage().contains("Total weight percentage"));

        // Verify no result was persisted for invalid request
        Optional<AttributionResult> persisted = repository.findByRequestId("ATTR-2004");
        assertFalse(persisted.isPresent());
    }

    @Test
    @DisplayName("Test 5: Idempotent behavior - duplicate requestId returns cached result")
    public void testIdempotentBehavior() {
        // Arrange
        AttributionRequestDto request = buildValidRequest(
            "ATTR-2005", "PF-2201",
            Arrays.asList(
                GroupContributionRequestDto.builder()
                    .groupName("Equity")
                    .weightPct(new BigDecimal("100"))
                    .returnPct(new BigDecimal("2.0"))
                    .build()
            )
        );

        // Act - first request
        AttributionResponseDto firstResponse = attributionService.processAttribution(request);
        assertNotNull(firstResponse);

        // Act - duplicate request with same requestId
        AttributionResponseDto secondResponse = attributionService.processAttribution(request);
        assertNotNull(secondResponse);

        // Assert - both responses should be identical
        assertEquals(firstResponse.getRequestId(), secondResponse.getRequestId());
        assertEquals(firstResponse.getTotalContributionPct(), secondResponse.getTotalContributionPct());
        assertEquals(firstResponse.getStatus(), secondResponse.getStatus());

        // Verify only one result in database (idempotent)
        List<AttributionResult> results = repository.findByPortfolioIdAndValuationDate("PF-2201", testValuationDate);
        long countForRequestId = results.stream()
            .filter(r -> r.getRequestId().equals("ATTR-2005"))
            .count();
        assertEquals(1, countForRequestId, "Should only have one record for duplicate requestId");
    }

    @Test
    @DisplayName("Test 6: Reused requestId with different payload is rejected")
    public void testReusedRequestIdWithDifferentPayloadRejected() {
        // Arrange
        AttributionRequestDto originalRequest = buildValidRequest(
            "ATTR-2006", "PF-2201",
            Arrays.asList(
                GroupContributionRequestDto.builder()
                    .groupName("Equity")
                    .weightPct(new BigDecimal("70"))
                    .returnPct(new BigDecimal("2.0"))
                    .build(),
                GroupContributionRequestDto.builder()
                    .groupName("Cash")
                    .weightPct(new BigDecimal("30"))
                    .returnPct(new BigDecimal("0.1"))
                    .build()
            )
        );
        AttributionRequestDto changedRequest = buildValidRequest(
            "ATTR-2006", "PF-2201",
            Arrays.asList(
                GroupContributionRequestDto.builder()
                    .groupName("Equity")
                    .weightPct(new BigDecimal("60"))
                    .returnPct(new BigDecimal("2.0"))
                    .build(),
                GroupContributionRequestDto.builder()
                    .groupName("Cash")
                    .weightPct(new BigDecimal("40"))
                    .returnPct(new BigDecimal("0.1"))
                    .build()
            )
        );

        // Act
        attributionService.processAttribution(originalRequest);

        // Assert
        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> attributionService.processAttribution(changedRequest)
        );
        assertTrue(exception.getMessage().contains("different request payload"));
    }

    @Test
    @DisplayName("Bonus: Verify weight validation constraints")
    public void testWeightValidationConstraints() {
        // Test minimum weight (must be >= 99%)
        List<String> errors = validationService.validateGroups(Arrays.asList(
            GroupContributionRequestDto.builder()
                .groupName("Equity")
                .weightPct(new BigDecimal("98.5"))  // Below 99%
                .returnPct(new BigDecimal("1.0"))
                .build()
        ));
        assertTrue(errors.stream().anyMatch(e -> e.contains("between")));

        // Test maximum weight (must be <= 101%)
        errors = validationService.validateGroups(Arrays.asList(
            GroupContributionRequestDto.builder()
                .groupName("Equity")
                .weightPct(new BigDecimal("101.5"))  // Above 101%
                .returnPct(new BigDecimal("1.0"))
                .build()
        ));
        assertTrue(errors.stream().anyMatch(e -> e.contains("between")));

        // Test valid weight (99% to 101%)
        errors = validationService.validateGroups(Arrays.asList(
            GroupContributionRequestDto.builder()
                .groupName("Equity")
                .weightPct(new BigDecimal("100"))  // Valid
                .returnPct(new BigDecimal("1.0"))
                .build()
        ));
        assertTrue(errors.isEmpty());
    }

    // Helper method to build valid request template
    private AttributionRequestDto buildValidRequest(String requestId, String portfolioId,
                                                   List<GroupContributionRequestDto> groups) {
        return AttributionRequestDto.builder()
            .requestId(requestId)
            .portfolioId(portfolioId)
            .valuationDate(testValuationDate)
            .groups(groups)
            .currency("USD")
            .requestedBy("advisor02")
            .build();
    }
}



