package com.ledger.gateway.client;

import java.math.BigDecimal;
import java.time.Instant;

public interface AccountServiceClientInterface {
    void applyTransaction(String accountId, String transactionId,
                          String type, BigDecimal amount,
                          String currency, Instant eventTimestamp,
                          String traceId);
}