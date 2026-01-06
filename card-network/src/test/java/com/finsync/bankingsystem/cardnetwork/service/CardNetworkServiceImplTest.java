package com.finsync.bankingsystem.cardnetwork.service;

import com.finsync.bankingsystem.cardnetwork.grpc.*;
import com.finsync.bankingsystem.cardnetwork.model.Card;
import com.finsync.bankingsystem.cardnetwork.repository.CardRepository;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
public class CardNetworkServiceImplTest {

    @Mock
    private CardRepository cardRepository;

    @Mock
    private TransactionRoutingService transactionRoutingService;

    @InjectMocks
    private CardNetworkServiceImpl cardNetworkServiceImpl;

    @Mock
    private StreamObserver<MiniStatementResponse> responseObserver;

    private MiniStatementRequest request;
    private Card card;
    private MiniStatementResponse successResponse;

    @BeforeEach
    void setUp() {
        request = MiniStatementRequest.newBuilder()
                .setRequestId("req-123")
                .setCardNumber("1234567890123456")
                .setEncryptedPin("pin-123")
                .setAtmId("ATM001")
                .build();

        card = Card.builder()
                .cardNumber("1234567890123456")
                .issuerBankId("BANK001")
                .isActive(true)
                .build();

        successResponse = MiniStatementResponse.newBuilder()
                .setSuccess(true)
                .setResponseCode("00")
                .setResponseMessage("Success")
                .setRequestId("req-123")
                .build();
    }

    @Test
    void getMiniStatement_Success() {
        when(cardRepository.findActiveCardByCardNumber(anyString())).thenReturn(Optional.of(card));
        when(transactionRoutingService.routeMiniStatement(anyString(), any(MiniStatementRequest.class)))
                .thenReturn(successResponse);

        cardNetworkServiceImpl.getMiniStatement(request, responseObserver);

        verify(cardRepository).findActiveCardByCardNumber("1234567890123456");
        verify(transactionRoutingService).routeMiniStatement("BANK001", request);
        verify(responseObserver).onNext(successResponse);
        verify(responseObserver).onCompleted();
    }

    @Test
    void getMiniStatement_CardNotFound() {
        when(cardRepository.findActiveCardByCardNumber(anyString())).thenReturn(Optional.empty());

        cardNetworkServiceImpl.getMiniStatement(request, responseObserver);

        verify(cardRepository).findActiveCardByCardNumber("1234567890123456");
        verify(transactionRoutingService, never()).routeMiniStatement(anyString(), any());

        verify(responseObserver).onNext(argThat(response -> !response.getSuccess() &&
                "CARD_NOT_FOUND".equals(response.getResponseCode())));
        verify(responseObserver).onCompleted();
    }
}
