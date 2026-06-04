package com.ledger.gateway.service;

import com.ledger.gateway.client.AccountServiceClientInterface;
import com.ledger.gateway.model.Event;
import com.ledger.gateway.repository.EventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class EventService {

    private static final Logger log =
            LoggerFactory.getLogger(EventService.class);

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private AccountServiceClientInterface accountServiceClient;

    public ResponseEntity<?> submitEvent(Event event, String traceId) {

        // 1. Validate FIRST before anything else
        if (event.getEventId() == null || event.getEventId().isBlank())
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "eventId is required"));

        if (event.getAccountId() == null || event.getAccountId().isBlank())
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "accountId is required"));

        if (event.getAmount() == null ||
                event.getAmount().compareTo(BigDecimal.ZERO) <= 0)
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "amount must be greater than 0"));

        if (!"CREDIT".equals(event.getType()) &&
                !"DEBIT".equals(event.getType()))
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "type must be CREDIT or DEBIT"));

        if (event.getCurrency() == null || event.getCurrency().isBlank())
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "currency is required"));

        if (event.getEventTimestamp() == null)
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "eventTimestamp is required"));

        // 2. Idempotency check
        Optional<Event> existing =
                eventRepository.findById(event.getEventId());
        if (existing.isPresent()) {
            log.info("traceId={} Duplicate eventId={}, returning original",
                    traceId, event.getEventId());
            return ResponseEntity.ok(existing.get());
        }

        // 3. Save locally
        event.setReceivedAt(Instant.now());
        eventRepository.save(event);
        log.info("traceId={} Saved event {}", traceId, event.getEventId());

        // 4. Call Account Service
        try {
            accountServiceClient.applyTransaction(
                    event.getAccountId(),
                    event.getEventId(),
                    event.getType(),
                    event.getAmount(),
                    event.getCurrency(),
                    event.getEventTimestamp(),
                    traceId
            );
            log.info("traceId={} Account Service applied event {}",
                    traceId, event.getEventId());

        } catch (Exception e) {
            log.error("traceId={} Account Service unavailable: {}",
                    traceId, e.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of(
                            "error", "Account Service unavailable. " +
                                    "Event saved but balance not updated.",
                            "eventId", event.getEventId()
                    ));
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(event);
    }

    public Optional<Event> getEvent(String eventId) {
        return eventRepository.findById(eventId);
    }

    public List<Event> getEventsByAccount(String accountId) {
        return eventRepository
                .findByAccountIdOrderByEventTimestampAsc(accountId);
    }
}