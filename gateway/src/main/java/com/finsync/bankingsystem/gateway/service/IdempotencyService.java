package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.gateway.domain.model.IdempotencyRecord;
import com.finsync.bankingsystem.gateway.domain.repository.IdempotencyJdbcRepository;
import com.finsync.bankingsystem.gateway.execution.Result;
import com.finsync.bankingsystem.gateway.execution.TransactionContext;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.function.Supplier;

@Service
public class IdempotencyService {

    private static final Logger logger = LoggerFactory.getLogger(IdempotencyService.class);

    private final IdempotencyJdbcRepository repository;

    public IdempotencyService(IdempotencyJdbcRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public <T> Result<T> execute(TransactionContext ctx, Supplier<Result<T>> action) {
        String idempotencyKey = ctx.idempotencyKey();
        String atmId = ctx.atmId();

        Optional<IdempotencyRecord> existingRecord = repository.findByAtmIdAndKey(atmId, idempotencyKey);

        if (existingRecord.isPresent()) {
            logger.info("Idempotent hit for key: {}", idempotencyKey);
            IdempotencyRecord record = existingRecord.get();

            if (record.getStatus() == IdempotencyRecord.IdempotencyRecordStatus.IN_PROGRESS) {
                return Result.failure(new IllegalStateException("Transaction already in progress"));
            }

            // If COMPLETED, we ideally return cached result.
            logger.warn(
                    "Transaction {} already completed, re-executing for demo purposes as caching not fully implemented.",
                    idempotencyKey);
        }

        try {
            if (existingRecord.isEmpty()) {
                IdempotencyRecord newRecord = IdempotencyRecord.builder()
                        .atmId(atmId)
                        .idempotencyKey(idempotencyKey)
                        .status(IdempotencyRecord.IdempotencyRecordStatus.IN_PROGRESS)
                        .createdAt(LocalDateTime.now())
                        .expiresAt(LocalDateTime.now().plusMinutes(5)) // Default expiry
                        .build();
                boolean inserted = repository.insertPlaceholder(newRecord);
                if (!inserted) {
                    // Concurrency race lost
                    return Result.failure(new IllegalStateException("Concurrent transaction detected"));
                }
            }

            Result<T> result = action.get();

            if (result.isSuccess()) {
                // We would serialize result.getValue() here
                repository.markSuccess(atmId, idempotencyKey, ctx.txnId(), "SUCCESS",
                        LocalDateTime.now().plusHours(24));
            } else {
                String errorMsg = result.getError().map(Exception::getMessage).orElse("Unknown Error");
                repository.markFailed(atmId, idempotencyKey, errorMsg);
            }

            return result;
        } catch (Exception e) {
            repository.markFailed(atmId, idempotencyKey, e.getMessage());
            throw e;
        }
    }
}
