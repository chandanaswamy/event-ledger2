package com.ledger.gateway.controller;

import com.ledger.gateway.model.Event;
import com.ledger.gateway.service.EventService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

@RestController
public class EventController {

    private static final Logger log =
            LoggerFactory.getLogger(EventController.class);

    @Autowired
    private EventService eventService;

    // ── Custom Metrics ────────────────────────────────────────────────────
    private static final AtomicLong totalRequests    = new AtomicLong(0);
    private static final AtomicLong successCount     = new AtomicLong(0);
    private static final AtomicLong errorCount       = new AtomicLong(0);
    private static final AtomicLong duplicateCount   = new AtomicLong(0);

    // Expose for health/metrics endpoint
    public static long getTotalRequests()  { return totalRequests.get(); }
    public static long getSuccessCount()   { return successCount.get(); }
    public static long getErrorCount()     { return errorCount.get(); }
    public static long getDuplicateCount() { return duplicateCount.get(); }

    // ── POST /events ──────────────────────────────────────────────────────
    @PostMapping("/events")
    public ResponseEntity<?> submitEvent(@RequestBody Event event) {
        totalRequests.incrementAndGet();
        String traceId = UUID.randomUUID().toString();
        log.info("traceId={} POST /events eventId={}",
                traceId, event.getEventId());

        long start = System.currentTimeMillis();
        ResponseEntity<?> response = eventService.submitEvent(event, traceId);
        long latency = System.currentTimeMillis() - start;

        if (response.getStatusCode() == HttpStatus.CREATED) {
            successCount.incrementAndGet();
            log.info("traceId={} Event created eventId={} latencyMs={}",
                    traceId, event.getEventId(), latency);
        } else if (response.getStatusCode() == HttpStatus.OK) {
            duplicateCount.incrementAndGet();
            log.info("traceId={} Duplicate event eventId={} latencyMs={}",
                    traceId, event.getEventId(), latency);
        } else {
            errorCount.incrementAndGet();
            log.warn("traceId={} Event failed status={} latencyMs={}",
                    traceId, response.getStatusCode(), latency);
        }

        return response;
    }

    // ── GET /events/{id} ──────────────────────────────────────────────────
    @GetMapping("/events/{id}")
    public ResponseEntity<?> getEvent(@PathVariable String id) {
        Optional<Event> event = eventService.getEvent(id);
        if (event.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Event not found: " + id));
        }
        return ResponseEntity.ok(event.get());
    }

    // ── GET /events?account={accountId} ───────────────────────────────────
    @GetMapping("/events")
    public ResponseEntity<?> getEventsByAccount(
            @RequestParam String account) {
        List<Event> events = eventService.getEventsByAccount(account);
        return ResponseEntity.ok(events);
    }

    // ── GET /metrics ──────────────────────────────────────────────────────
    @GetMapping("/metrics")
    public ResponseEntity<?> metrics() {
        return ResponseEntity.ok(Map.of(
                "service",        "gateway",
                "totalRequests",  totalRequests.get(),
                "successCount",   successCount.get(),
                "duplicateCount", duplicateCount.get(),
                "errorCount",     errorCount.get(),
                "timestamp",      Instant.now().toString()
        ));
    }
}