package com.finsync.bankingsystem.gateway.service.atm;

import com.finsync.bankingsystem.gateway.domain.entity.AtmSession;
import com.finsync.bankingsystem.gateway.domain.entity.Card;
import com.finsync.bankingsystem.gateway.domain.repository.AtmRepository;
import com.finsync.bankingsystem.gateway.domain.repository.CardRepository;
import com.finsync.bankingsystem.gateway.atm.dto.WithdrawDto;
import com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto;
import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.StepExecutor;
import com.finsync.bankingsystem.gateway.atm.service.AtmAuthService;
import com.finsync.bankingsystem.gateway.atm.service.AtmTransactionService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AtmTransactionServiceRefactorTest {

    @Mock
    private AtmAuthService atmAuthService;
    @Mock
    private CardRepository cardRepository;
    @Mock
    private StepExecutor<Void, Void, AtmExecutionContext> internalWithdrawalExecutor;
    @Mock
    private StepExecutor<Void, Void, AtmExecutionContext> externalWithdrawalExecutor;
    @Mock
    private StepExecutor<Void, Void, AtmExecutionContext> internalDepositExecutor;
    @Mock
    private StepExecutor<Void, Void, AtmExecutionContext> externalDepositExecutor;
    @Mock
    private StepExecutor<Void, Void, AtmExecutionContext> internalTransferExecutor;
    @Mock
    private StepExecutor<Void, Void, AtmExecutionContext> externalTransferExecutor;
    @Mock
    private StepExecutor<Void, Void, AtmExecutionContext> internalPinChangeExecutor;
    @Mock
    private StepExecutor<Void, Void, AtmExecutionContext> externalPinChangeExecutor;
    @Mock
    private StepExecutor<Void, Void, AtmExecutionContext> internalBalanceExecutor;
    @Mock
    private StepExecutor<Void, Void, AtmExecutionContext> externalBalanceExecutor;

    @Mock
    private StepExecutor<Void, Void, AtmExecutionContext> internalMiniStatementExecutor;
    @Mock
    private StepExecutor<Void, Void, AtmExecutionContext> externalMiniStatementExecutor;

    @Mock
    private AtmRepository atmRepository;
    @Mock
    private com.finsync.bankingsystem.gateway.feature.card.CardNetworkClient cardNetworkClient;
    @Mock
    private com.finsync.bankingsystem.gateway.domain.repository.AccountRepository accountRepository;
    @Mock
    private com.finsync.bankingsystem.gateway.feature.card.CardService cardService;

    // Remove @InjectMocks
    private AtmTransactionService atmTransactionService;

    @org.junit.jupiter.api.BeforeEach
    public void setUp() {
        atmTransactionService = new AtmTransactionService(
                atmAuthService,
                cardRepository,
                internalWithdrawalExecutor,
                externalWithdrawalExecutor,
                internalDepositExecutor,
                externalDepositExecutor,
                internalTransferExecutor,
                externalTransferExecutor,
                internalPinChangeExecutor,
                externalPinChangeExecutor,
                internalBalanceExecutor,
                externalBalanceExecutor,
                internalMiniStatementExecutor,
                externalMiniStatementExecutor);
    }

    @Test
    public void testWithdrawInternal_Success() {
        // Arrange
        String atmId = "ATM001";
        String sessionToken = "valid-token";
        String pin = "1234";
        String idempotencyKey = "key-123";
        BigDecimal amount = new BigDecimal("1000.00");
        String cardNumber = "1111222233334444";
        String acctId = "ACCT001";

        WithdrawDto.WithdrawRequestDto request = new WithdrawDto.WithdrawRequestDto();
        request.setAtmId(atmId);
        request.setSessionToken(sessionToken);
        request.setEncryptedPin(pin);
        request.setAmount(amount);

        AtmSession session = new AtmSession();
        session.setSessionId("sess-1");
        session.setCardNumber(cardNumber);
        session.setIsExternalCard(false);

        when(atmAuthService.validateSessionWithPin(sessionToken, atmId, pin)).thenReturn(session);

        Card card = new Card();
        card.setAccountId(acctId);
        when(cardRepository.findByCardNumber(cardNumber)).thenReturn(Optional.of(card));

        // Executor Mock Behavior
        when(internalWithdrawalExecutor.execute(any(), any(AtmExecutionContext.class))).thenAnswer(inv -> {
            AtmExecutionContext ctx = inv.getArgument(1);
            // Simulate steps putting data
            TransactionResponseDto txnResp = new TransactionResponseDto();
            txnResp.setTransactionId("TXN-INT-1");
            txnResp.setSenderBalanceAfter(new BigDecimal("5000.00"));

            ctx.store("transactionResponse", txnResp);
            return Result.success(null);
        });

        // Act
        WithdrawDto.WithdrawResponseDto response = atmTransactionService.withdraw(request, idempotencyKey);

        // Assert
        assertThat(response.getStatus()).isEqualTo("APPROVED");
        assertThat(response.getTransactionId()).isEqualTo("TXN-INT-1");
        assertThat(response.getBalanceAfter()).isEqualByComparingTo("5000.00");

        verify(internalWithdrawalExecutor).execute(eq(null), any(AtmExecutionContext.class));
        verify(externalWithdrawalExecutor, never()).execute(any(), any());
    }

    @Test
    public void testWithdrawExternal_Success() {
        // Arrange
        String atmId = "ATM001";
        String sessionToken = "valid-token-ext";
        String pin = "1234";
        String idempotencyKey = "key-456";
        BigDecimal amount = new BigDecimal("2000.00");
        String cardNumber = "9999888877776666";

        WithdrawDto.WithdrawRequestDto request = new WithdrawDto.WithdrawRequestDto();
        request.setAtmId(atmId);
        request.setSessionToken(sessionToken);
        request.setEncryptedPin(pin);
        request.setAmount(amount);

        AtmSession session = new AtmSession();
        session.setSessionId("sess-ext-1");
        session.setCardNumber(cardNumber);
        session.setIsExternalCard(true);

        when(atmAuthService.validateSessionWithPin(sessionToken, atmId, pin)).thenReturn(session);

        // Executor Mock Behavior
        when(externalWithdrawalExecutor.execute(any(), any(AtmExecutionContext.class))).thenAnswer(inv -> {
            AtmExecutionContext ctx = inv.getArgument(1);
            // Simulate steps putting data
            ctx.store("networkTxnId", "NET-TXN-99");
            ctx.store("balanceAfter", new BigDecimal("100.00"));

            return Result.success(null);
        });

        // Act
        WithdrawDto.WithdrawResponseDto response = atmTransactionService.withdraw(request, idempotencyKey);

        // Assert
        assertThat(response.getStatus()).isEqualTo("APPROVED");
        assertThat(response.getTransactionId()).isEqualTo("NET-TXN-99");
        assertThat(response.getBalanceAfter()).isEqualByComparingTo("100.00");

        verify(externalWithdrawalExecutor).execute(eq(null), any(AtmExecutionContext.class));
        verify(internalWithdrawalExecutor, never()).execute(any(), any());
    }

    @Test
    public void testDepositInternal_Success() {
        // Arrange
        String atmId = "ATM001";
        String sessionToken = "valid-token";
        String pin = "1234";
        String idempotencyKey = "dep-key-123";
        BigDecimal amount = new BigDecimal("1000.00");
        String cardNumber = "1111222233334444";
        String acctId = "ACCT001";

        com.finsync.bankingsystem.gateway.atm.dto.DepositDto.DepositRequestDto request = new com.finsync.bankingsystem.gateway.atm.dto.DepositDto.DepositRequestDto();
        request.setAtmId(atmId);
        request.setSessionToken(sessionToken);
        request.setEncryptedPin(pin);
        request.setAmount(amount);

        AtmSession session = new AtmSession();
        session.setSessionId("sess-dep-1");
        session.setCardNumber(cardNumber);
        session.setIsExternalCard(false);

        when(atmAuthService.validateSessionWithPin(sessionToken, atmId, pin)).thenReturn(session);

        Card card = new Card();
        card.setAccountId(acctId);
        when(cardRepository.findByCardNumber(cardNumber)).thenReturn(Optional.of(card));

        // Executor Mock Behavior
        when(internalDepositExecutor.execute(any(), any(AtmExecutionContext.class))).thenAnswer(inv -> {
            AtmExecutionContext ctx = inv.getArgument(1);
            // Simulate steps putting data
            TransactionResponseDto txnResp = new TransactionResponseDto();
            txnResp.setTransactionId("TXN-DEP-INT-1");
            txnResp.setReceiverBalanceAfter(new BigDecimal("6000.00"));

            ctx.store("transactionResponse", txnResp);
            ctx.store("balanceAfter", new BigDecimal("6000.00"));
            return Result.success(null);
        });

        // Act
        com.finsync.bankingsystem.gateway.atm.dto.DepositDto.DepositResponseDto response = atmTransactionService
                .deposit(request, idempotencyKey);

        // Assert
        assertThat(response.getStatus()).isEqualTo("APPROVED");
        assertThat(response.getTransactionId()).isEqualTo("TXN-DEP-INT-1");
        assertThat(response.getBalanceAfter()).isEqualByComparingTo("6000.00");

        verify(internalDepositExecutor).execute(eq(null), any(AtmExecutionContext.class));
        verify(externalDepositExecutor, never()).execute(any(), any());
    }

    @Test
    public void testDepositExternal_Success() {
        // Arrange
        String atmId = "ATM001";
        String sessionToken = "valid-token-ext";
        String pin = "1234";
        String idempotencyKey = "dep-key-456";
        BigDecimal amount = new BigDecimal("2000.00");
        String cardNumber = "9999888877776666";

        com.finsync.bankingsystem.gateway.atm.dto.DepositDto.DepositRequestDto request = new com.finsync.bankingsystem.gateway.atm.dto.DepositDto.DepositRequestDto();
        request.setAtmId(atmId);
        request.setSessionToken(sessionToken);
        request.setEncryptedPin(pin);
        request.setAmount(amount);

        AtmSession session = new AtmSession();
        session.setSessionId("sess-ext-dep-1");
        session.setCardNumber(cardNumber);
        session.setIsExternalCard(true);

        when(atmAuthService.validateSessionWithPin(sessionToken, atmId, pin)).thenReturn(session);

        // Executor Mock Behavior
        when(externalDepositExecutor.execute(any(), any(AtmExecutionContext.class))).thenAnswer(inv -> {
            AtmExecutionContext ctx = inv.getArgument(1);
            // Simulate steps putting data
            ctx.store("networkTxnId", "NET-DEP-99");
            ctx.store("balanceAfter", new BigDecimal("500.00"));

            return Result.success(null);
        });

        // Act
        com.finsync.bankingsystem.gateway.atm.dto.DepositDto.DepositResponseDto response = atmTransactionService
                .deposit(request, idempotencyKey);

        // Assert
        assertThat(response.getStatus()).isEqualTo("APPROVED");
        assertThat(response.getTransactionId()).isEqualTo("NET-DEP-99");
        assertThat(response.getBalanceAfter()).isEqualByComparingTo("500.00");

        verify(externalDepositExecutor).execute(eq(null), any(AtmExecutionContext.class));
        verify(internalDepositExecutor, never()).execute(any(), any());
    }

    @Test
    public void testTransferInternal_Success() {
        // Arrange
        String atmId = "ATM001";
        String sessionToken = "valid-token";
        String pin = "1234";
        String idempotencyKey = "trans-key-123";
        BigDecimal amount = new BigDecimal("500.00");
        String cardNumber = "1111222233334444";
        String fromAcctId = "ACCT001";
        String recipientAcct = "9876543210";

        com.finsync.bankingsystem.gateway.atm.dto.TransferDto.TransferRequestDto request = new com.finsync.bankingsystem.gateway.atm.dto.TransferDto.TransferRequestDto();
        request.setAtmId(atmId);
        request.setSessionToken(sessionToken);
        request.setEncryptedPin(pin);
        request.setAmount(amount);
        request.setRecipientAccountNumber(recipientAcct);

        AtmSession session = new AtmSession();
        session.setSessionId("sess-trans-1");
        session.setCardNumber(cardNumber);
        session.setIsExternalCard(false);

        when(atmAuthService.validateSessionWithPin(sessionToken, atmId, pin)).thenReturn(session);

        Card card = new Card();
        card.setAccountId(fromAcctId);
        when(cardRepository.findByCardNumber(cardNumber)).thenReturn(Optional.of(card));

        // Executor Mock Behavior
        when(internalTransferExecutor.execute(any(), any(AtmExecutionContext.class))).thenAnswer(inv -> {
            AtmExecutionContext ctx = inv.getArgument(1);
            TransactionResponseDto txnResp = new TransactionResponseDto();
            txnResp.setTransactionId("TXN-TRF-INT-1");
            txnResp.setSenderBalanceAfter(new BigDecimal("4500.00"));
            txnResp.setTransactionStatus(
                    com.finsync.bankingsystem.gateway.domain.entity.Transaction.TransactionStatus.APPROVED);

            ctx.store("transactionResponse", txnResp);
            return Result.success(null);
        });

        // Act
        com.finsync.bankingsystem.gateway.atm.dto.TransferDto.TransferResponseDto response = atmTransactionService
                .transfer(request, idempotencyKey);

        // Assert
        assertThat(response.getStatus())
                .isEqualTo(com.finsync.bankingsystem.gateway.domain.entity.Transaction.TransactionStatus.APPROVED);
        assertThat(response.getTransactionId()).isEqualTo("TXN-TRF-INT-1");
        assertThat(response.getBalanceAfter()).isEqualByComparingTo("4500.00");
        assertThat(response.getMessage()).isEqualTo("Transfer Successful");

        verify(internalTransferExecutor).execute(eq(null), any(AtmExecutionContext.class));
        verify(externalTransferExecutor, never()).execute(any(), any());
    }

    @Test
    public void testTransferExternal_Success() {
        // Arrange
        String atmId = "ATM001";
        String sessionToken = "valid-token-ext";
        String pin = "1234";
        String idempotencyKey = "trans-key-456";
        BigDecimal amount = new BigDecimal("300.00");
        String cardNumber = "9999888877776666";
        String recipientAcct = "9876543210";

        com.finsync.bankingsystem.gateway.atm.dto.TransferDto.TransferRequestDto request = new com.finsync.bankingsystem.gateway.atm.dto.TransferDto.TransferRequestDto();
        request.setAtmId(atmId);
        request.setSessionToken(sessionToken);
        request.setEncryptedPin(pin);
        request.setAmount(amount);
        request.setRecipientAccountNumber(recipientAcct);

        AtmSession session = new AtmSession();
        session.setSessionId("sess-trans-ext-1");
        session.setCardNumber(cardNumber);
        session.setIsExternalCard(true);

        when(atmAuthService.validateSessionWithPin(sessionToken, atmId, pin)).thenReturn(session);

        // Executor Mock Behavior
        when(externalTransferExecutor.execute(any(), any(AtmExecutionContext.class))).thenAnswer(inv -> {
            AtmExecutionContext ctx = inv.getArgument(1);
            TransactionResponseDto txnResp = new TransactionResponseDto();
            txnResp.setTransactionId("TXN-TRF-EXT-1");
            txnResp.setSenderBalanceAfter(null); // External might not return balance
            txnResp.setTransactionStatus(
                    com.finsync.bankingsystem.gateway.domain.entity.Transaction.TransactionStatus.APPROVED);

            ctx.store("transactionResponse", txnResp);
            return Result.success(null);
        });

        // Act
        com.finsync.bankingsystem.gateway.atm.dto.TransferDto.TransferResponseDto response = atmTransactionService
                .transfer(request, idempotencyKey);

        // Assert
        assertThat(response.getStatus())
                .isEqualTo(com.finsync.bankingsystem.gateway.domain.entity.Transaction.TransactionStatus.APPROVED);
        assertThat(response.getTransactionId()).isEqualTo("TXN-TRF-EXT-1");

        verify(externalTransferExecutor).execute(eq(null), any(AtmExecutionContext.class));
        verify(internalTransferExecutor, never()).execute(any(), any());
    }

    @Test
    public void testChangePinInternal_Success() {
        AtmSession mockSession = new AtmSession();
        mockSession.setCardNumber("1234567890123456");
        mockSession.setIsExternalCard(false);

        when(atmAuthService.validateSessionWithPin(anyString(), anyString(), anyString())).thenReturn(mockSession);
        when(internalPinChangeExecutor.execute(any(), any(AtmExecutionContext.class))).thenAnswer(inv -> {
            AtmExecutionContext ctx = inv.getArgument(1);
            com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeResponseDto resp = new com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeResponseDto(
                    "SUCCESS", "PIN changed successfully");
            ctx.store("pinChangeResponse", resp);
            return Result.success(null);
        });

        com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeRequestDto request = new com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeRequestDto();
        request.setSessionToken("valid-token");
        request.setAtmId("ATM001");
        request.setEncryptedOldPin("old-pin");
        request.setEncryptedNewPin("new-pin");

        com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeResponseDto response = atmTransactionService
                .changePIN(request);

        assertThat(response).isNotNull();
        assertThat(response.status()).isEqualTo("SUCCESS");
        verify(internalPinChangeExecutor).execute(eq(null), any(AtmExecutionContext.class));
    }

    @Test
    public void testChangePinExternal_Failure() {
        AtmSession mockSession = new AtmSession();
        mockSession.setCardNumber("1234567890123456");
        mockSession.setIsExternalCard(true);

        when(atmAuthService.validateSessionWithPin(anyString(), anyString(), anyString())).thenReturn(mockSession);

        RuntimeException ex = new RuntimeException("External PIN change not yet supported");
        when(externalPinChangeExecutor.execute(any(), any(AtmExecutionContext.class))).thenReturn(Result.failure(ex));

        com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeRequestDto request = new com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeRequestDto();
        request.setSessionToken("valid-token-ext");
        request.setAtmId("ATM001");
        request.setEncryptedOldPin("old-pin");
        request.setEncryptedNewPin("new-pin");

        org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class, () -> {
            atmTransactionService.changePIN(request);
        });

        verify(externalPinChangeExecutor).execute(eq(null), any(AtmExecutionContext.class));
    }

    @Test
    public void testBalanceInternal_Success() {
        // Arrange
        String sessionToken = "valid-token";
        String atmId = "ATM001";
        String encryptedPin = "enc-pin";
        String cardNumber = "1234567890123456";
        AtmSession session = new AtmSession();
        session.setSessionId(sessionToken);
        session.setAtmId(atmId);
        session.setCardNumber(cardNumber);
        session.setIsExternalCard(false);

        when(atmAuthService.validateSessionWithPin(sessionToken, atmId, encryptedPin)).thenReturn(session);

        com.finsync.bankingsystem.gateway.atm.dto.BalanceResponseDto expectedResponse = new com.finsync.bankingsystem.gateway.atm.dto.BalanceResponseDto(
                null, null, java.math.BigDecimal.valueOf(1000), null, null, null);

        // Mock executor: it should populate the response in the context
        when(internalBalanceExecutor.execute(any(), any(AtmExecutionContext.class))).thenAnswer(invocation -> {
            AtmExecutionContext ctx = invocation.getArgument(1);
            ctx.store("balanceResponse", expectedResponse);
            return Result.success(null);
        });

        // Act
        com.finsync.bankingsystem.gateway.atm.dto.BalanceResponseDto response = atmTransactionService
                .getBalance(sessionToken, atmId, encryptedPin);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.balance()).isEqualTo(java.math.BigDecimal.valueOf(1000));
        verify(internalBalanceExecutor).execute(any(), any(AtmExecutionContext.class));
        verify(externalBalanceExecutor, never()).execute(any(), any(AtmExecutionContext.class));
    }

    @Test
    public void testBalanceExternal_Success() {
        // Arrange
        String sessionToken = "valid-token-ext";
        String atmId = "ATM001";
        String encryptedPin = "enc-pin";
        String cardNumber = "9999567890123456";
        AtmSession session = new AtmSession();
        session.setSessionId(sessionToken);
        session.setAtmId(atmId);
        session.setCardNumber(cardNumber);
        session.setIsExternalCard(true);

        when(atmAuthService.validateSessionWithPin(sessionToken, atmId, encryptedPin)).thenReturn(session);

        com.finsync.bankingsystem.gateway.atm.dto.BalanceResponseDto expectedResponse = new com.finsync.bankingsystem.gateway.atm.dto.BalanceResponseDto(
                null, null, java.math.BigDecimal.valueOf(2000), null, null, null);

        // Mock executor
        when(externalBalanceExecutor.execute(any(), any(AtmExecutionContext.class))).thenAnswer(invocation -> {
            AtmExecutionContext ctx = invocation.getArgument(1);
            ctx.store("balanceResponse", expectedResponse);
            return Result.success(null);
        });

        // Act
        com.finsync.bankingsystem.gateway.atm.dto.BalanceResponseDto response = atmTransactionService
                .getBalance(sessionToken, atmId, encryptedPin);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.balance()).isEqualTo(java.math.BigDecimal.valueOf(2000));
        verify(externalBalanceExecutor).execute(any(), any(AtmExecutionContext.class));
        verify(internalBalanceExecutor, never()).execute(any(), any(AtmExecutionContext.class));
    }

    @Test
    public void testGetMiniStatementInternal_Success() {
        // Arrange
        String sessionToken = "valid-token";
        String atmId = "ATM001";
        String encryptedPin = "enc-pin";
        String cardNumber = "1111222233334444";
        String accountId = "ACCT001";

        com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.RequestDto request = com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.RequestDto
                .builder()
                .sessionToken(sessionToken)
                .atmId(atmId)
                .encryptedPin(encryptedPin)
                .build();

        AtmSession session = new AtmSession();
        session.setSessionId(sessionToken);
        session.setAtmId(atmId);
        session.setCardNumber(cardNumber);
        session.setIsExternalCard(false);

        when(atmAuthService.validateSessionWithPin(sessionToken, atmId, encryptedPin)).thenReturn(session);
        when(cardRepository.findByCardNumber(cardNumber))
                .thenReturn(Optional.of(Card.builder().accountId(accountId).build()));

        com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.ResponseDto expectedResponse = com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.ResponseDto
                .builder()
                .success(true)
                .message("Mini Statement Generated")
                .transactions(java.util.Collections.emptyList())
                .build();

        when(internalMiniStatementExecutor.execute(any(), any(AtmExecutionContext.class))).thenAnswer(inv -> {
            AtmExecutionContext ctx = inv.getArgument(1);
            assertThat((String) ctx.get("accountId")).isEqualTo(accountId);
            ctx.store("miniStatementResponse", expectedResponse);
            return Result.success(null);
        });

        // Act
        com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.ResponseDto response = atmTransactionService
                .getMiniStatement(request);

        // Assert
        assertThat(response.isSuccess()).isTrue();
        verify(internalMiniStatementExecutor).execute(any(), any(AtmExecutionContext.class));
        verify(externalMiniStatementExecutor, never()).execute(any(), any());
    }

    @Test
    public void testGetMiniStatementExternal_Success() {
        // Arrange
        String sessionToken = "valid-token-ext";
        String atmId = "ATM001";
        String encryptedPin = "enc-pin";
        String cardNumber = "9999888877776666";

        com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.RequestDto request = com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.RequestDto
                .builder()
                .sessionToken(sessionToken)
                .atmId(atmId)
                .encryptedPin(encryptedPin)
                .build();

        AtmSession session = new AtmSession();
        session.setSessionId(sessionToken);
        session.setAtmId(atmId);
        session.setCardNumber(cardNumber);
        session.setIsExternalCard(true);

        when(atmAuthService.validateSessionWithPin(sessionToken, atmId, encryptedPin)).thenReturn(session);

        com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.ResponseDto expectedResponse = com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.ResponseDto
                .builder()
                .success(true)
                .message("External Mini Statement")
                .transactions(java.util.Collections.emptyList())
                .build();

        when(externalMiniStatementExecutor.execute(any(), any(AtmExecutionContext.class))).thenAnswer(inv -> {
            AtmExecutionContext ctx = inv.getArgument(1);
            ctx.store("miniStatementResponse", expectedResponse);
            return Result.success(null);
        });

        // Act
        com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.ResponseDto response = atmTransactionService
                .getMiniStatement(request);

        // Assert
        assertThat(response.isSuccess()).isTrue();
        verify(externalMiniStatementExecutor).execute(any(), any(AtmExecutionContext.class));
        verify(internalMiniStatementExecutor, never()).execute(any(), any());
    }
}
