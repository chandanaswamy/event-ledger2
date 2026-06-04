package com.ledger.gateway.controller;

import com.ledger.gateway.model.Event;
import com.ledger.gateway.service.EventService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
public class EventController {

    private static final Logger log =
            LoggerFactory.getLogger(EventController.class);

    @Autowired
    private EventService eventService;

    @PostMapping("/events")
    public ResponseEntity<?> submitEvent(@RequestBody Event event) {
        String traceId = UUID.randomUUID().toString();
        log.info("traceId={} POST /events eventId={}",
                traceId, event.getEventId());
        return eventService.submitEvent(event, traceId);
    }

    @GetMapping("/events/{id}")
    public ResponseEntity<?> getEvent(@PathVariable String id) {
        Optional<Event> event = eventService.getEvent(id);
        if (event.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Event not found: " + id));
        }
        return ResponseEntity.ok(event.get());
    }

    @GetMapping("/events")
    public ResponseEntity<?> getEventsByAccount(
            @RequestParam String account) {
        List<Event> events = eventService.getEventsByAccount(account);
        return ResponseEntity.ok(events);
    }
}