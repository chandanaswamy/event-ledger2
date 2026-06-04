package com.ledger.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ledger.gateway.client.AccountServiceClientInterface;
import com.ledger.gateway.model.Event;
import com.ledger.gateway.repository.EventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GatewayApplicationTests {

	@Autowired MockMvc mvc;
	@Autowired ObjectMapper mapper;
	@Autowired EventRepository eventRepository;

	@MockBean
	AccountServiceClientInterface accountServiceClient;

	@BeforeEach
	void setup() {
		eventRepository.deleteAll();
		reset(accountServiceClient);
	}

	private Map<String, Object> makeEvent(String id, String account,
	                                      String type, double amount) {
		Map<String, Object> e = new HashMap<>();
		e.put("eventId", id);
		e.put("accountId", account);
		e.put("type", type);
		e.put("amount", amount);
		e.put("currency", "USD");
		e.put("eventTimestamp", "2026-05-15T10:00:00Z");
		return e;
	}

	@Test
	void duplicateEventReturns200() throws Exception {
		doNothing().when(accountServiceClient)
				.applyTransaction(any(), any(), any(), any(), any(), any(), any());

		String body = mapper.writeValueAsString(
				makeEvent("evt-idem-001", "acct-100", "CREDIT", 100.0));

		mvc.perform(post("/events")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated());

		mvc.perform(post("/events")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.eventId").value("evt-idem-001"));

		verify(accountServiceClient, times(1))
				.applyTransaction(any(), any(), any(), any(), any(), any(), any());
	}

	@Test
	void outOfOrderEventsReturnChronologicalList() throws Exception {
		doNothing().when(accountServiceClient)
				.applyTransaction(any(), any(), any(), any(), any(), any(), any());

		Map<String, Object> later = makeEvent(
				"evt-late", "acct-200", "CREDIT", 50.0);
		later.put("eventTimestamp", "2026-05-15T12:00:00Z");

		Map<String, Object> earlier = makeEvent(
				"evt-early", "acct-200", "DEBIT", 20.0);
		earlier.put("eventTimestamp", "2026-05-15T08:00:00Z");

		mvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON)
						.content(mapper.writeValueAsString(later)))
				.andExpect(status().isCreated());

		mvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON)
						.content(mapper.writeValueAsString(earlier)))
				.andExpect(status().isCreated());

		mvc.perform(get("/events?account=acct-200"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].eventId").value("evt-early"))
				.andExpect(jsonPath("$[1].eventId").value("evt-late"));
	}

	@Test
	void missingFieldReturns400() throws Exception {
		mvc.perform(post("/events")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void negativeAmountReturns400() throws Exception {
		String body = mapper.writeValueAsString(
				makeEvent("evt-neg", "acct-300", "CREDIT", -10.0));
		mvc.perform(post("/events")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest());
	}

	@Test
	void invalidTypeReturns400() throws Exception {
		Map<String, Object> bad = makeEvent(
				"evt-bad", "acct-300", "TRANSFER", 10.0);
		mvc.perform(post("/events")
						.contentType(MediaType.APPLICATION_JSON)
						.content(mapper.writeValueAsString(bad)))
				.andExpect(status().isBadRequest());
	}

	@Test
	void accountServiceDownReturns503() throws Exception {
		doThrow(new RuntimeException("Circuit breaker OPEN"))
				.when(accountServiceClient)
				.applyTransaction(any(), any(), any(), any(), any(), any(), any());

		String body = mapper.writeValueAsString(
				makeEvent("evt-down-001", "acct-400", "CREDIT", 75.0));

		mvc.perform(post("/events")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.error").exists());
	}

	@Test
	void getEventsStillWorksWhenAccountServiceDown() throws Exception {
		Event event = new Event();
		event.setEventId("evt-get-001");
		event.setAccountId("acct-500");
		event.setType("CREDIT");
		event.setAmount(new BigDecimal("100.00"));
		event.setCurrency("USD");
		event.setEventTimestamp(Instant.parse("2026-05-15T10:00:00Z"));
		event.setReceivedAt(Instant.now());
		eventRepository.save(event);

		mvc.perform(get("/events/evt-get-001"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.eventId").value("evt-get-001"));
	}

	@Test
	void traceIdIsReturnedInResponseHeader() throws Exception {
		doNothing().when(accountServiceClient)
				.applyTransaction(any(), any(), any(), any(), any(), any(), any());

		String body = mapper.writeValueAsString(
				makeEvent("evt-trace-001", "acct-600", "CREDIT", 50.0));

		MvcResult result = mvc.perform(post("/events")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn();

		String traceId = result.getResponse().getHeader("X-Trace-Id");
		assertNotNull(traceId, "X-Trace-Id header must be present");
		assertFalse(traceId.isBlank(), "X-Trace-Id must not be blank");
	}

	@Test
	void customTraceIdIsPreserved() throws Exception {
		doNothing().when(accountServiceClient)
				.applyTransaction(any(), any(), any(), any(), any(), any(), any());

		String body = mapper.writeValueAsString(
				makeEvent("evt-trace-002", "acct-601", "CREDIT", 50.0));

		String customTraceId = "my-custom-trace-123";

		MvcResult result = mvc.perform(post("/events")
						.contentType(MediaType.APPLICATION_JSON)
						.header("X-Trace-Id", customTraceId)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn();

		assertEquals(customTraceId,
				result.getResponse().getHeader("X-Trace-Id"));
	}

	@Test
	void healthEndpointReturnsUp() throws Exception {
		mvc.perform(get("/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"))
				.andExpect(jsonPath("$.service").value("gateway"));
	}
}