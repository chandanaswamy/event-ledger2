package com.ledger.account_service.account_service.service;

import com.ledger.account_service.account_service.dto.TransactionRequest;
import com.ledger.account_service.account_service.model.Account;
import com.ledger.account_service.account_service.model.Transaction;
import com.ledger.account_service.account_service.repository.AccountRepository;
import com.ledger.account_service.account_service.repository.TransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Transactional
    public Transaction applyTransaction(String accountId, TransactionRequest request) {

        // Get existing account or create new one
        Account account = accountRepository.findById(accountId)
                .orElseGet(() -> {
                    log.info("Creating new account: {}", accountId);
                    return accountRepository.save(new Account(accountId));
                });

        // Build and save the transaction
        Transaction txn = new Transaction();
        txn.setTransactionId(request.getTransactionId());
        txn.setType(request.getType());
        txn.setAmount(request.getAmount());
        txn.setCurrency(request.getCurrency());
        txn.setEventTimestamp(request.getEventTimestamp() != null
                ? request.getEventTimestamp() : Instant.now());
        txn.setAccount(account);
        transactionRepository.save(txn);

        // Recompute balance from ALL transactions sorted by time
        // This ensures out-of-order events always produce correct balance
        List<Transaction> allTxns = transactionRepository
                .findByAccount_AccountIdOrderByEventTimestampAsc(accountId);

        BigDecimal balance = allTxns.stream()
                .map(t -> "CREDIT".equals(t.getType())
                        ? t.getAmount()
                        : t.getAmount().negate())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        account.setBalance(balance);
        account.setUpdatedAt(Instant.now());
        accountRepository.save(account);

        log.info("Applied {} {} to account {}. New balance: {}",
                request.getType(), request.getAmount(), accountId, balance);

        return txn;
    }

    public Optional<Account> getAccount(String accountId) {
        return accountRepository.findById(accountId);
    }

    public BigDecimal getBalance(String accountId) {
        return accountRepository.findById(accountId)
                .map(Account::getBalance)
                .orElse(BigDecimal.ZERO);
    }

    public List<Transaction> getTransactions(String accountId) {
        return transactionRepository
                .findByAccount_AccountIdOrderByEventTimestampAsc(accountId);
    }
}