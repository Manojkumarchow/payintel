package com.payintel.common.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Minimal transaction view shared across services. Fleshed out in later phases
 * (gateway, response code, failure reason).
 */
public record TransactionDto(
        String txnId,
        String mid,
        BigDecimal amount,
        String currency,
        String status,
        Instant createdAt
) {
}
