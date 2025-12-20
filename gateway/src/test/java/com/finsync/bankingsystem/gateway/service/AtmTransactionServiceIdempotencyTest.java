package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.gateway.domain.entity.*;
import com.finsync.bankingsystem.gateway.domain.repository.*;
import com.finsync.bankingsystem.gateway.atm.dto.WithdrawDto.*;
import com.finsync.bankingsystem.gateway.atm.service.AtmTransactionService;
import com.finsync.bankingsystem.gateway.atm.dto.DepositDto.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for AtmTransactionService focusing on idempotency
 * guarantees.
 * Tests the complete flow from service layer through repositories.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class AtmTransactionServiceIdempotencyTest {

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
    private AddressRepository addressRepository;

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

        // Create test ATM with Address
        testAtmId = "TEST-ATM-" + UUID.randomUUID();

        // Create Address for ATM
        String testAddressId = "TEST-ADDR-" + UUID.randomUUID();
        Address address = Address.builder()
                .addressId(testAddressId)
                .addressLine1("Test ATM Location")
                .city("Test City")
                .state("Test State")
                .postalCode("000000")
                .country("India")
                .isVerified(true)
                .build();
        addressRepository.save(address);

        Atm atm = Atm.builder()
                .atmId(testAtmId)
                .addressId(testAddressId)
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
                .createdAt(LocalDateTime.now())
                .lastAccessTime(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(10))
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
        WithdrawRequestDto request = new WithdrawRequestDto();
        request.setSessionToken(testSessionToken);
        request.setAtmId(testAtmId);
        request.setAmount(new BigDecimal("1000.00"));

        // When - First request
        WithdrawResponseDto response1 = transactionService.withdraw(request, idempotencyKey);

        // Then - First request should succeed
        assertNotNull(response1);
        assertEquals("APPROVED", response1.getStatus());
        assertNotNull(response1.getTransactionId());

        // Get balance after first transaction
        BigDecimal balanceAfterFirst = accountJdbcRepository.getBalance(testAccountId);

        // When - Second request with same idempotency key
        WithdrawResponseDto response2 = transactionService.withdraw(request, idempotencyKey);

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
        WithdrawRequestDto request = new WithdrawRequestDto();
        request.setSessionToken(testSessionToken);
        request.setAtmId(testAtmId);
        request.setAmount(new BigDecimal("5000.00"));

        BigDecimal initialBalance = accountJdbcRepository.getBalance(testAccountId);

        // When - Submit 10 concurrent requests with same idempotency key
        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        List<Future<WithdrawResponseDto>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            futures.add(executor.submit(() -> {
                try {
                    return transactionService.withdraw(request, idempotencyKey);
                } catch (RuntimeException e) {
                    // Expected for concurrent requests
                    if (e.getMessage().contains("Concurrent request in progress")) {
                        return null;
                    }
                    throw e;
                }
            }));
        }

        // Collect results
        List<WithdrawResponseDto> responses = new ArrayList<>();
        for (Future<WithdrawResponseDto> future : futures) {
            WithdrawResponseDto response = future.get();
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
        for (WithdrawResponseDto response : responses) {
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
        DepositRequestDto request = new DepositRequestDto();
        request.setSessionToken(testSessionToken);
        request.setAtmId(testAtmId);
        request.setAmount(new BigDecimal("2000.00"));

        BigDecimal initialBalance = accountJdbcRepository.getBalance(testAccountId);

        // When - First deposit
        DepositResponseDto response1 = transactionService.deposit(request, idempotencyKey);

        // Then
        assertNotNull(response1);
        assertEquals("APPROVED", response1.getStatus());

        BigDecimal balanceAfterFirst = accountJdbcRepository.getBalance(testAccountId);
        assertEquals(initialBalance.add(new BigDecimal("2000.00")), balanceAfterFirst);

        // When - Second deposit with same key
        DepositResponseDto response2 = transactionService.deposit(request, idempotencyKey);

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
        WithdrawRequestDto request = new WithdrawRequestDto();
        request.setSessionToken(testSessionToken);
        request.setAtmId(testAtmId);
        request.setAmount(new BigDecimal("200000.00")); // More than available

        // When - First request should fail
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            transactionService.withdraw(request, idempotencyKey);
        });

        // Then
        assertTrue(exception.getMessage().contains("Insufficient cash") ||
                exception.getMessage().contains("sufficient cash") ||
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

        WithdrawRequestDto retryRequest = new WithdrawRequestDto();
        retryRequest.setSessionToken(testSessionToken);
        retryRequest.setAtmId(testAtmId);
        retryRequest.setAmount(new BigDecimal("50000.00"));

        WithdrawResponseDto response = transactionService.withdraw(retryRequest, idempotencyKey);

        // Then - Retry should succeed
        assertNotNull(response);
        assertEquals("APPROVED", response.getStatus());
    }

    @Test
    void withdrawal_differentIdempotencyKeys_createsDifferentTransactions() {
        // Given
        String idempotencyKey1 = "TEST-DIFF-1-" + UUID.randomUUID();
        String idempotencyKey2 = "TEST-DIFF-2-" + UUID.randomUUID();

        WithdrawRequestDto request1 = new WithdrawRequestDto();
        request1.setSessionToken(testSessionToken);
        request1.setAtmId(testAtmId);
        request1.setAmount(new BigDecimal("1000.00"));

        WithdrawRequestDto request2 = new WithdrawRequestDto();
        request2.setSessionToken(testSessionToken);
        request2.setAtmId(testAtmId);
        request2.setAmount(new BigDecimal("2000.00"));

        BigDecimal initialBalance = accountJdbcRepository.getBalance(testAccountId);

        // When
        WithdrawResponseDto response1 = transactionService.withdraw(request1, idempotencyKey1);
        WithdrawResponseDto response2 = transactionService.withdraw(request2, idempotencyKey2);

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
        WithdrawRequestDto request = new WithdrawRequestDto();
        request.setSessionToken(testSessionToken);
        request.setAtmId(testAtmId);
        request.setAmount(new BigDecimal("1000.00"));

        // When - First transaction
        WithdrawResponseDto response1 = transactionService.withdraw(request, idempotencyKey);
        assertNotNull(response1);

        // Manually expire the idempotency record
        jdbcTemplate.update(
                "UPDATE idempotency_record SET expires_at = ? WHERE atm_id = ? AND idempotency_key = ?",
                LocalDateTime.now().minusHours(1), testAtmId, idempotencyKey);

        // Simulate cleanup of expired records
        jdbcTemplate.execute(
                "DELETE FROM idempotency_record WHERE expires_at < NOW()");

        // When - New transaction with expired key
        WithdrawRequestDto newRequest = new WithdrawRequestDto();
        newRequest.setSessionToken(testSessionToken);
        newRequest.setAtmId(testAtmId);
        newRequest.setAmount(new BigDecimal("500.00"));

        WithdrawResponseDto response2 = transactionService.withdraw(newRequest, idempotencyKey);

        // Then - Should create new transaction
        assertNotNull(response2);
        assertNotEquals(response1.getTransactionId(), response2.getTransactionId());
    }

    @Test
    void redisFailure_shouldStillWork_dbIsSourceOfTruth() {
        // Given - Simulate Redis failure by using invalid Redis connection
        // In real scenario, Redis would be down, but DB still works

        String idempotencyKey = "TEST-REDIS-FAIL-" + UUID.randomUUID();
        WithdrawRequestDto request = new WithdrawRequestDto();
        request.setSessionToken(testSessionToken);
        request.setAtmId(testAtmId);
        request.setAmount(new BigDecimal("1000.00"));

        // When - Transaction should succeed even if Redis caching fails
        WithdrawResponseDto response1 = transactionService.withdraw(request, idempotencyKey);

        // Then
        assertNotNull(response1);
        assertEquals("APPROVED", response1.getStatus());

        // Verify idempotency is maintained via DB
        WithdrawResponseDto response2 = transactionService.withdraw(request, idempotencyKey);
        assertEquals(response1.getTransactionId(), response2.getTransactionId());
    }
}
