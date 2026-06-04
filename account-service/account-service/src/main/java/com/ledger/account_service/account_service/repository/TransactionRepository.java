package com.ledger.account_service.account_service.repository;

import com.ledger.account_service.account_service.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, String> {

    // Navigate through the 'account' relationship → accountId field
    // Matches what AccountService calls: findByAccount_AccountIdOrderByEventTimestampAsc
    List<Transaction> findByAccount_AccountIdOrderByEventTimestampAsc(String accountId);

    // Check if a transaction already exists (idempotency)
    boolean existsByTransactionId(String transactionId);
}