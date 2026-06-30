package com.portfolio.performance.attribution.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.portfolio.performance.attribution.model.ProcessingStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AttributionResponseDtoSerializationTest {

    private final ObjectMapper objectMapper = new ObjectMapper()
        .registerModule(new JavaTimeModule())
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Test
    void serializesProcessedAtAsIsoInstant() throws Exception {
        AttributionResponseDto response = AttributionResponseDto.builder()
            .requestId("ATTR-2001")
            .portfolioId("PF-2201")
            .valuationDate(LocalDate.of(2026, 6, 14))
            .totalContributionPct(new BigDecimal("1.025000"))
            .groupContributions(List.of())
            .status(ProcessingStatus.DEGRADED)
            .degraded(true)
            .warnings(List.of("Fallback pricing used for group: Cash"))
            .processedAt(Instant.parse("2026-06-29T00:57:04Z"))
            .build();

        String json = objectMapper.writeValueAsString(response);

        assertTrue(json.contains("\"processedAt\":\"2026-06-29T00:57:04Z\""));
    }
}
