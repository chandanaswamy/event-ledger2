package com.ledger.gateway.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Component
public class AccountServiceClient implements AccountServiceClientInterface {

    private static final Logger log =
            LoggerFactory.getLogger(AccountServiceClient.class);

    private final RestTemplate restTemplate;

    @Value("${account.service.url:http://localhost:8082}")
    private String accountServiceUrl;

    public AccountServiceClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @Override
    @CircuitBreaker(name = "accountService",
            fallbackMethod = "applyTransactionFallback")
    public void applyTransaction(String accountId, String transactionId,
                                 String type, BigDecimal amount,
                                 String currency, Instant eventTimestamp,
                                 String traceId) {

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Trace-Id", traceId);

        Map<String, Object> body = new HashMap<>();
        body.put("transactionId", transactionId);
        body.put("type", type);
        body.put("amount", amount);
        body.put("currency", currency);
        body.put("eventTimestamp", eventTimestamp != null ?
                eventTimestamp.toString() : Instant.now().toString());

        HttpEntity<Map<String, Object>> request =
                new HttpEntity<>(body, headers);
        String url = accountServiceUrl + "/accounts/" +
                accountId + "/transactions";

        log.info("traceId={} Calling Account Service POST {}",
                traceId, url);
        ResponseEntity<Object> response =
                restTemplate.postForEntity(url, request, Object.class);
        log.info("traceId={} Account Service responded status={}",
                traceId, response.getStatusCode());
    }

    public void applyTransactionFallback(String accountId,
                                         String transactionId,
                                         String type, BigDecimal amount,
                                         String currency,
                                         Instant eventTimestamp,
                                         String traceId, Exception ex) {
        log.error("traceId={} Circuit breaker OPEN for accountId={} reason={}",
                traceId, accountId, ex.getMessage());
        throw new RuntimeException(
                "Account Service circuit breaker is OPEN: " +
                        ex.getMessage(), ex);
    }
}