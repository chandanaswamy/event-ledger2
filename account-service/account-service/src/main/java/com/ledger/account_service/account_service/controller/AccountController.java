package com.ledger.account_service.account_service.controller;

import com.ledger.account_service.account_service.dto.TransactionRequest;
import com.ledger.account_service.account_service.model.Account;
import com.ledger.account_service.account_service.model.Transaction;
import com.ledger.account_service.account_service.service.AccountService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
public class AccountController {

    private static final Logger log =
            LoggerFactory.getLogger(AccountController.class);

    @Autowired
    private AccountService accountService;

    @PostMapping("/accounts/{accountId}/transactions")
    public ResponseEntity<?> applyTransaction(
            @PathVariable String accountId,
            @RequestBody TransactionRequest request,
            @RequestHeader(value = "X-Trace-Id", required = false)
            String traceId) {

        log.info("traceId={} POST /accounts/{}/transactions",
                traceId, accountId);

        if (request.getTransactionId() == null ||
                request.getTransactionId().isBlank())
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "transactionId is required"));

        if (request.getAmount() == null ||
                request.getAmount().compareTo(BigDecimal.ZERO) <= 0)
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "amount must be greater than 0"));

        if (!"CREDIT".equals(request.getType()) &&
                !"DEBIT".equals(request.getType()))
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "type must be CREDIT or DEBIT"));

        Transaction txn = accountService.applyTransaction(
                accountId, request);
        return ResponseEntity.ok(txn);
    }

    @GetMapping("/accounts/{accountId}/balance")
    public ResponseEntity<?> getBalance(
            @PathVariable String accountId,
            @RequestHeader(value = "X-Trace-Id", required = false)
            String traceId) {

        log.info("traceId={} GET /accounts/{}/balance",
                traceId, accountId);

        BigDecimal balance = accountService.getBalance(accountId);
        return ResponseEntity.ok(Map.of(
                "accountId", accountId,
                "balance", balance
        ));
    }

    @GetMapping("/accounts/{accountId}")
    public ResponseEntity<?> getAccount(
            @PathVariable String accountId,
            @RequestHeader(value = "X-Trace-Id", required = false)
            String traceId) {

        log.info("traceId={} GET /accounts/{}", traceId, accountId);

        Optional<Account> account =
                accountService.getAccount(accountId);
        if (account.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error",
                            "Account not found: " + accountId));
        }

        List<Transaction> transactions =
                accountService.getTransactions(accountId);
        return ResponseEntity.ok(Map.of(
                "accountId", accountId,
                "balance", account.get().getBalance(),
                "createdAt", account.get().getCreatedAt().toString(),
                "transactions", transactions
        ));
    }
}