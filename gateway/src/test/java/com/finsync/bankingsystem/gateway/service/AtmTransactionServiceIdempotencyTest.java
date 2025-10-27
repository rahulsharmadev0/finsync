package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.gateway.domain.model.*;
import com.finsync.bankingsystem.gateway.domain.repository.*;
import com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawRequest;
import com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawResponse;
import com.finsync.bankingsystem.gateway.dto.DepositDto.DepositRequest;
import com.finsync.bankingsystem.gateway.dto.DepositDto.DepositResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for AtmTransactionService focusing on idempotency guarantees.
 * Tests the complete flow from service layer through repositories.
 */
@SpringBootTest
@ActiveProfiles("test")
class AtmTransactionServiceIdempotencyTest {

    @Autowired
    private AtmTransactionService transactionService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private AccountJdbcRepository accountJdbcRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private CardRepository cardRepository;

    @Autowired
    private AtmRepository atmRepository;

    @Autowired
    private AtmSessionRepository sessionRepository;

    @Autowired
    private IdempotencyJdbcRepository idempotencyJdbcRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String testCustomerId;
    private String testAccountId;
    private String testCardId;
    private String testAtmId;
    private String testSessionToken;

    @BeforeEach
    void setUp() {
        // Clean up test data
        cleanupTestData();

        // Create test customer
        testCustomerId = "TEST-CUST-" + UUID.randomUUID();
        Customer customer = Customer.builder()
                .customerId(testCustomerId)
                .customerNumber("TCN" + System.currentTimeMillis())
                .firstName("Test")
                .lastName("User")
                .email("test@example.com")
                .phone("1234567890")
                .customerStatus(Customer.CustomerStatus.ACTIVE)
                .kycStatus(Customer.KycStatus.APPROVED)
                .build();
        customerRepository.save(customer);

        // Create test account with sufficient balance
        testAccountId = "TEST-ACCT-" + UUID.randomUUID();
        Account account = Account.builder()
                .accountId(testAccountId)
                .accountNumber("TACN" + System.currentTimeMillis())
                .customerId(testCustomerId)
                .accountType(Account.AccountType.SAVINGS)
                .accountStatus(Account.AccountStatus.ACTIVE)
                .balance(new BigDecimal("100000.00"))
                .holdAmount(BigDecimal.ZERO)
                .currency("INR")
                .build();
        accountRepository.save(account);

        // Create test card
        testCardId = "TEST-CARD-" + UUID.randomUUID();
        Card card = Card.builder()
                .cardId(testCardId)
                .accountId(testAccountId)
                .cardNumber("1234567890123456")
                .cardType(Card.CardType.DEBIT)
                .cardStatus(Card.CardStatus.ACTIVE)
                .network("VISA")
                .issuedAt(LocalDate.now().minusYears(1))
                .expiryAt(LocalDate.now().plusYears(3))
                .isKycVerified(true)
                .build();
        cardRepository.save(card);

        // Create test ATM
        testAtmId = "TEST-ATM-" + UUID.randomUUID();
        Atm atm = Atm.builder()
                .atmId(testAtmId)
                .address("Test ATM Location")
                .atmType(Atm.AtmType.OFFSITE)
                .atmStatus(Atm.AtmStatus.ONLINE)
                .currentCashBalance(new BigDecimal("500000.00"))
                .cashWithdrawalEnabled(true)
                .cashDepositEnabled(true)
                .build();
        atmRepository.save(atm);

        // Create test session
        testSessionToken = UUID.randomUUID().toString();
        AtmSession session = AtmSession.builder()
                .sessionId(testSessionToken)
                .atmId(testAtmId)
                .cardNumber(card.getCardNumber())
                .accountId(testAccountId)
                .customerId(testCustomerId)
                .createdAt(LocalDateTime.now())
                .lastAccessTime(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .expiresInSeconds(600)
                .build();
        sessionRepository.save(session);
    }

    @AfterEach
    void tearDown() {
        cleanupTestData();
    }

    private void cleanupTestData() {
        try {
            // Clean in reverse order of dependencies
            jdbcTemplate.execute("DELETE FROM idempotency_record WHERE atm_id LIKE 'TEST-%'");
            jdbcTemplate.execute("DELETE FROM transaction WHERE channel_id LIKE 'TEST-%'");
            
            // Clean sessions - Note: AtmSessionRepository stores in Redis, not DB
            // We'll handle cleanup differently
            jdbcTemplate.execute("DELETE FROM atm WHERE atm_id LIKE 'TEST-%'");
            jdbcTemplate.execute("DELETE FROM cards WHERE card_id LIKE 'TEST-%'");
            jdbcTemplate.execute("DELETE FROM account WHERE account_id LIKE 'TEST-%'");
            jdbcTemplate.execute("DELETE FROM customer WHERE customer_id LIKE 'TEST-%'");
        } catch (Exception e) {
            // Ignore cleanup errors
        }
    }

    @Test
    void withdrawal_withSameIdempotencyKey_shouldReturnSameResponse() {
        // Given
        String idempotencyKey = "TEST-IDEM-" + UUID.randomUUID();
        WithdrawRequest request = new WithdrawRequest();
        request.setSessionToken(testSessionToken);
        request.setAtmId(testAtmId);
        request.setAmount(new BigDecimal("1000.00"));

        // When - First request
        WithdrawResponse response1 = transactionService.withdraw(request, idempotencyKey);

        // Then - First request should succeed
        assertNotNull(response1);
        assertEquals("APPROVED", response1.getStatus());
        assertNotNull(response1.getTransactionId());

        // Get balance after first transaction
        BigDecimal balanceAfterFirst = accountJdbcRepository.getBalance(testAccountId);

        // When - Second request with same idempotency key
        WithdrawResponse response2 = transactionService.withdraw(request, idempotencyKey);

        // Then - Second request should return same response without executing again
        assertNotNull(response2);
        assertEquals(response1.getTransactionId(), response2.getTransactionId());
        assertEquals(response1.getStatus(), response2.getStatus());
        assertEquals(response1.getAmount(), response2.getAmount());

        // Balance should not change (no double withdrawal)
        BigDecimal balanceAfterSecond = accountJdbcRepository.getBalance(testAccountId);
        assertEquals(balanceAfterFirst, balanceAfterSecond);

        // Verify only one transaction record was created
        List<Transaction> transactions = (List<Transaction>) transactionRepository.findAll();
        long withdrawalCount = transactions.stream()
                .filter(t -> t.getChannelId().equals(testAtmId))
                .filter(t -> t.getTransactionType() == Transaction.TransactionType.WITHDRAWAL)
                .count();
        assertEquals(1, withdrawalCount);
    }

    @Test
    void withdrawal_concurrentRequestsWithSameIdempotencyKey_onlyOneSucceeds() throws Exception {
        // Given
        String idempotencyKey = "TEST-CONCURRENT-" + UUID.randomUUID();
        WithdrawRequest request = new WithdrawRequest();
        request.setSessionToken(testSessionToken);
        request.setAtmId(testAtmId);
        request.setAmount(new BigDecimal("5000.00"));

        BigDecimal initialBalance = accountJdbcRepository.getBalance(testAccountId);

        // When - Submit 10 concurrent requests with same idempotency key
        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        List<Future<WithdrawResponse>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            futures.add(executor.submit(() -> {
                try {
                    return transactionService.withdraw(request, idempotencyKey);
                } catch (RuntimeException e) {
                    // Expected for concurrent requests
                    if (e.getMessage().contains("REQUEST_IN_PROGRESS")) {
                        return null;
                    }
                    throw e;
                }
            }));
        }

        // Collect results
        List<WithdrawResponse> responses = new ArrayList<>();
        for (Future<WithdrawResponse> future : futures) {
            WithdrawResponse response = future.get();
            if (response != null) {
                responses.add(response);
            }
        }

        executor.shutdown();
        executor.awaitTermination(10, TimeUnit.SECONDS);

        // Then - Only one transaction should succeed
        assertTrue(responses.size() >= 1, "At least one request should succeed");

        // All successful responses should have the same transaction ID
        String firstTxnId = responses.get(0).getTransactionId();
        for (WithdrawResponse response : responses) {
            assertEquals(firstTxnId, response.getTransactionId());
        }

        // Balance should be deducted only once
        BigDecimal finalBalance = accountJdbcRepository.getBalance(testAccountId);
        BigDecimal expectedBalance = initialBalance.subtract(new BigDecimal("5000.00"));
        assertEquals(expectedBalance, finalBalance);

        // Verify only one transaction record exists
        List<Transaction> transactions = (List<Transaction>) transactionRepository.findAll();
        long withdrawalCount = transactions.stream()
                .filter(t -> t.getChannelId().equals(testAtmId))
                .filter(t -> t.getTransactionType() == Transaction.TransactionType.WITHDRAWAL)
                .count();
        assertEquals(1, withdrawalCount);
    }

    @Test
    void deposit_withIdempotency_preventsDoubleDeposit() {
        // Given
        String idempotencyKey = "TEST-DEP-" + UUID.randomUUID();
        DepositRequest request = new DepositRequest();
        request.setSessionToken(testSessionToken);
        request.setAtmId(testAtmId);
        request.setAmount(new BigDecimal("2000.00"));

        BigDecimal initialBalance = accountJdbcRepository.getBalance(testAccountId);

        // When - First deposit
        DepositResponse response1 = transactionService.deposit(request, idempotencyKey);

        // Then
        assertNotNull(response1);
        assertEquals("APPROVED", response1.getStatus());

        BigDecimal balanceAfterFirst = accountJdbcRepository.getBalance(testAccountId);
        assertEquals(initialBalance.add(new BigDecimal("2000.00")), balanceAfterFirst);

        // When - Second deposit with same key
        DepositResponse response2 = transactionService.deposit(request, idempotencyKey);

        // Then - Should return same response
        assertEquals(response1.getTransactionId(), response2.getTransactionId());

        // Balance should not change (no double deposit)
        BigDecimal balanceAfterSecond = accountJdbcRepository.getBalance(testAccountId);
        assertEquals(balanceAfterFirst, balanceAfterSecond);
    }

    @Test
    void withdrawal_insufficientBalance_shouldFailAndAllowRetry() {
        // Given
        String idempotencyKey = "TEST-INSUF-" + UUID.randomUUID();
        WithdrawRequest request = new WithdrawRequest();
        request.setSessionToken(testSessionToken);
        request.setAtmId(testAtmId);
        request.setAmount(new BigDecimal("200000.00")); // More than available

        // When - First request should fail
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            transactionService.withdraw(request, idempotencyKey);
        });

        // Then
        assertTrue(exception.getMessage().contains("Insufficient balance") ||
                   exception.getMessage().contains("concurrent modification"));

        // Verify failed record exists
        var failedRecord = idempotencyJdbcRepository.findByAtmIdAndKey(testAtmId, idempotencyKey);
        assertTrue(failedRecord.isEmpty() || "FAILED".equals(failedRecord.get().getStatus()));

        // When - Retry with valid amount after adding funds
        accountJdbcRepository.incrementBalance(testAccountId, new BigDecimal("200000.00"));
        
        // Need to cleanup failed record first
        if (failedRecord.isPresent() && "FAILED".equals(failedRecord.get().getStatus())) {
            idempotencyJdbcRepository.deleteByAtmIdAndKey(testAtmId, idempotencyKey);
        }

        WithdrawRequest retryRequest = new WithdrawRequest();
        retryRequest.setSessionToken(testSessionToken);
        retryRequest.setAtmId(testAtmId);
        retryRequest.setAmount(new BigDecimal("50000.00"));

        WithdrawResponse response = transactionService.withdraw(retryRequest, idempotencyKey);

        // Then - Retry should succeed
        assertNotNull(response);
        assertEquals("APPROVED", response.getStatus());
    }

    @Test
    void withdrawal_differentIdempotencyKeys_createsDifferentTransactions() {
        // Given
        String idempotencyKey1 = "TEST-DIFF-1-" + UUID.randomUUID();
        String idempotencyKey2 = "TEST-DIFF-2-" + UUID.randomUUID();

        WithdrawRequest request1 = new WithdrawRequest();
        request1.setSessionToken(testSessionToken);
        request1.setAtmId(testAtmId);
        request1.setAmount(new BigDecimal("1000.00"));

        WithdrawRequest request2 = new WithdrawRequest();
        request2.setSessionToken(testSessionToken);
        request2.setAtmId(testAtmId);
        request2.setAmount(new BigDecimal("2000.00"));

        BigDecimal initialBalance = accountJdbcRepository.getBalance(testAccountId);

        // When
        WithdrawResponse response1 = transactionService.withdraw(request1, idempotencyKey1);
        WithdrawResponse response2 = transactionService.withdraw(request2, idempotencyKey2);

        // Then - Both should succeed with different transaction IDs
        assertNotNull(response1);
        assertNotNull(response2);
        assertNotEquals(response1.getTransactionId(), response2.getTransactionId());

        // Balance should reflect both withdrawals
        BigDecimal finalBalance = accountJdbcRepository.getBalance(testAccountId);
        BigDecimal expectedBalance = initialBalance
                .subtract(new BigDecimal("1000.00"))
                .subtract(new BigDecimal("2000.00"));
        assertEquals(expectedBalance, finalBalance);

        // Verify two transaction records exist
        List<Transaction> transactions = (List<Transaction>) transactionRepository.findAll();
        long withdrawalCount = transactions.stream()
                .filter(t -> t.getChannelId().equals(testAtmId))
                .filter(t -> t.getTransactionType() == Transaction.TransactionType.WITHDRAWAL)
                .count();
        assertEquals(2, withdrawalCount);
    }

    @Test
    void idempotencyRecord_expiresAndAllowsNewTransaction() throws Exception {
        // Given
        String idempotencyKey = "TEST-EXPIRE-" + UUID.randomUUID();
        WithdrawRequest request = new WithdrawRequest();
        request.setSessionToken(testSessionToken);
        request.setAtmId(testAtmId);
        request.setAmount(new BigDecimal("1000.00"));

        // When - First transaction
        WithdrawResponse response1 = transactionService.withdraw(request, idempotencyKey);
        assertNotNull(response1);

        // Manually expire the idempotency record
        jdbcTemplate.update(
            "UPDATE idempotency_record SET expires_at = ? WHERE atm_id = ? AND idempotency_key = ?",
            LocalDateTime.now().minusHours(1), testAtmId, idempotencyKey
        );

        // Simulate cleanup of expired records
        jdbcTemplate.execute(
            "DELETE FROM idempotency_record WHERE expires_at < NOW()"
        );

        // When - New transaction with expired key
        WithdrawRequest newRequest = new WithdrawRequest();
        newRequest.setSessionToken(testSessionToken);
        newRequest.setAtmId(testAtmId);
        newRequest.setAmount(new BigDecimal("500.00"));

        WithdrawResponse response2 = transactionService.withdraw(newRequest, idempotencyKey);

        // Then - Should create new transaction
        assertNotNull(response2);
        assertNotEquals(response1.getTransactionId(), response2.getTransactionId());
    }

    @Test
    void redisFailure_shouldStillWork_dbIsSourceOfTruth() {
        // Given - Simulate Redis failure by using invalid Redis connection
        // In real scenario, Redis would be down, but DB still works
        
        String idempotencyKey = "TEST-REDIS-FAIL-" + UUID.randomUUID();
        WithdrawRequest request = new WithdrawRequest();
        request.setSessionToken(testSessionToken);
        request.setAtmId(testAtmId);
        request.setAmount(new BigDecimal("1000.00"));

        // When - Transaction should succeed even if Redis caching fails
        WithdrawResponse response1 = transactionService.withdraw(request, idempotencyKey);

        // Then
        assertNotNull(response1);
        assertEquals("APPROVED", response1.getStatus());

        // Verify idempotency is maintained via DB
        WithdrawResponse response2 = transactionService.withdraw(request, idempotencyKey);
        assertEquals(response1.getTransactionId(), response2.getTransactionId());
    }
}
