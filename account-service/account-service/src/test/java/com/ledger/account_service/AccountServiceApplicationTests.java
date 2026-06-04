package com.ledger.account_service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AccountServiceApplicationTests {

	@Autowired MockMvc mvc;
	@Autowired ObjectMapper mapper;

	private Map<String, Object> makeTx(String txId,
	                                   String type,
	                                   double amount) {
		Map<String, Object> tx = new HashMap<>();
		tx.put("transactionId", txId);
		tx.put("type", type);
		tx.put("amount", amount);
		tx.put("currency", "USD");
		tx.put("eventTimestamp", "2026-05-15T10:00:00Z");
		return tx;
	}

	// ── 1. Credit increases balance ───────────────────────────────────────
	@Test
	void creditIncreasesBalance() throws Exception {
		mvc.perform(post("/accounts/acct-t01/transactions")
						.contentType(MediaType.APPLICATION_JSON)
						.content(mapper.writeValueAsString(
								makeTx("tx-t01", "CREDIT", 200.0))))
				.andExpect(status().isOk());

		mvc.perform(get("/accounts/acct-t01/balance"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.balance").value(200.0));
	}

	// ── 2. Debit decreases balance ────────────────────────────────────────
	@Test
	void debitDecreasesBalance() throws Exception {
		mvc.perform(post("/accounts/acct-t02/transactions")
						.contentType(MediaType.APPLICATION_JSON)
						.content(mapper.writeValueAsString(
								makeTx("tx-t02c", "CREDIT", 300.0))))
				.andExpect(status().isOk());

		mvc.perform(post("/accounts/acct-t02/transactions")
						.contentType(MediaType.APPLICATION_JSON)
						.content(mapper.writeValueAsString(
								makeTx("tx-t02d", "DEBIT", 100.0))))
				.andExpect(status().isOk());

		mvc.perform(get("/accounts/acct-t02/balance"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.balance").value(200.0));
	}

	// ── 3. Duplicate transaction is idempotent ────────────────────────────
	@Test
	void duplicateTransactionIsIdempotent() throws Exception {
		String body = mapper.writeValueAsString(
				makeTx("tx-idem-t01", "CREDIT", 100.0));

		mvc.perform(post("/accounts/acct-t03/transactions")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk());

		mvc.perform(post("/accounts/acct-t03/transactions")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk());

		mvc.perform(get("/accounts/acct-t03/balance"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.balance").value(100.0));
	}

	// ── 4. Trace ID header is accepted ────────────────────────────────────
	@Test
	void traceIdHeaderIsAccepted() throws Exception {
		mvc.perform(post("/accounts/acct-t04/transactions")
						.contentType(MediaType.APPLICATION_JSON)
						.header("X-Trace-Id", "test-trace-abc123")
						.content(mapper.writeValueAsString(
								makeTx("tx-trace-t01", "CREDIT", 50.0))))
				.andExpect(status().isOk());
	}

	// ── 5. Health check ───────────────────────────────────────────────────
	@Test
	void healthEndpointReturnsUp() throws Exception {
		mvc.perform(get("/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"))
				.andExpect(jsonPath("$.service").value("account-service"));
	}

	// ── 6. Get account details ────────────────────────────────────────────
	@Test
	void getAccountReturnsDetails() throws Exception {
		mvc.perform(post("/accounts/acct-t05/transactions")
						.contentType(MediaType.APPLICATION_JSON)
						.content(mapper.writeValueAsString(
								makeTx("tx-detail-t01", "CREDIT", 500.0))))
				.andExpect(status().isOk());

		mvc.perform(get("/accounts/acct-t05"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accountId").value("acct-t05"))
				.andExpect(jsonPath("$.balance").value(500.0));
	}
}