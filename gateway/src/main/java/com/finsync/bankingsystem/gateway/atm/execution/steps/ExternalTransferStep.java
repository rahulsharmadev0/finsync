package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.atm.execution.FailureDetail;
import com.finsync.bankingsystem.gateway.atm.execution.Result;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionStep;
import org.springframework.stereotype.Component;

@Component
public class ExternalTransferStep implements TransactionStep<TransactionContext, Void> {

    private final com.finsync.bankingsystem.gateway.feature.card.CardNetworkClient cardNetworkClient;
    private final com.finsync.bankingsystem.gateway.domain.repository.ExternalAuditEventRepository externalAuditEventRepository;
    private final com.finsync.bankingsystem.gateway.domain.entity.ExternalAuditEvent.ChannelType CHANNEL_TYPE = com.finsync.bankingsystem.gateway.domain.entity.ExternalAuditEvent.ChannelType.ATM;
    private final com.finsync.bankingsystem.gateway.domain.entity.ExternalAuditEvent.OperationType OPERATION_TYPE = com.finsync.bankingsystem.gateway.domain.entity.ExternalAuditEvent.OperationType.TRANSFER;

    @org.springframework.beans.factory.annotation.Autowired
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    // RequiredArgsConstructor will generate constructor for final fields. Use
    // @Component and fields injection or constructor injection.
    public ExternalTransferStep(com.finsync.bankingsystem.gateway.feature.card.CardNetworkClient cardNetworkClient,
            com.finsync.bankingsystem.gateway.domain.repository.ExternalAuditEventRepository externalAuditEventRepository) {
        this.cardNetworkClient = cardNetworkClient;
        this.externalAuditEventRepository = externalAuditEventRepository;
    }

    @Override
    public Result<Void> execute(TransactionContext ctx) {
        String txnId = ctx.txnId();
        String atmId = ctx.atmId();
        String cardNumber = (String) ctx.getData("cardNumber");
        String encryptedPin = (String) ctx.getData("encryptedPin");
        java.math.BigDecimal amount = (java.math.BigDecimal) ctx.getData("amount");
        String recipientAccount = (String) ctx.getData("recipientAccountNumber");
        com.finsync.bankingsystem.gateway.domain.entity.IfscCode recipientIfsc = (com.finsync.bankingsystem.gateway.domain.entity.IfscCode) ctx
                .getData("recipientIfsc");
        String recipientIfscCode = recipientIfsc != null ? recipientIfsc.getCode() : "";

        String externalRefId = "EXT-" + java.util.UUID.randomUUID().toString();
        long startTime = System.currentTimeMillis();

        // 1. Create PENDING Audit Event
        com.finsync.bankingsystem.gateway.domain.entity.ExternalAuditEvent auditEvent = com.finsync.bankingsystem.gateway.domain.entity.ExternalAuditEvent
                .builder()
                .eventId(java.util.UUID.randomUUID().toString())
                .channelType(CHANNEL_TYPE)
                .channelId(atmId)
                .operationType(OPERATION_TYPE)
                .externalReferenceId(externalRefId)
                .status(com.finsync.bankingsystem.gateway.domain.entity.ExternalAuditEvent.EventStatus.PENDING)
                .createdAt(java.time.LocalDateTime.now())
                .build();

        try {
            // Prepare Payload for audit (still useful for logging what we sent)
            java.util.Map<String, Object> payloadMap = new java.util.HashMap<>();
            payloadMap.put("amount", amount);
            payloadMap.put("recipientAccount", recipientAccount);
            payloadMap.put("recipientIfsc", recipientIfscCode);
            payloadMap.put("currency", "INR");
            payloadMap.put("txnId", txnId);

            String payloadJson = objectMapper.writeValueAsString(payloadMap);
            auditEvent.setRequestPayload(payloadJson);
            externalAuditEventRepository.save(auditEvent);
            auditEvent.markNotNew(); // Important: subsequent saves are UPDATES

            // 2. Call Card Network
            com.finsync.bankingsystem.cardnetwork.grpc.TransactionResponse response = cardNetworkClient
                    .processFundTransfer(
                            cardNumber,
                            encryptedPin,
                            recipientAccount,
                            recipientIfscCode,
                            amount.doubleValue(),
                            atmId,
                            "TRANSFER",
                            txnId);

            // 3. Handle Response
            long processingTime = System.currentTimeMillis() - startTime;
            auditEvent.setProcessingTimeMs(processingTime);

            if (response.getStatus() == com.finsync.bankingsystem.cardnetwork.grpc.TransactionStatus.APPROVED) {
                auditEvent.setStatus(
                        com.finsync.bankingsystem.gateway.domain.entity.ExternalAuditEvent.EventStatus.SUCCESS);
                auditEvent.setResponsePayload(response.getResponseMessage());
                auditEvent.setRemarks("External Transfer Successful");
                externalAuditEventRepository.save(auditEvent);

                // Populate Context for Response
                ctx.putData("networkTxnId", response.getRequestId()); // Using RequestID as ref

                // Return Success
                com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto respDto = com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto
                        .builder()
                        .transactionId(txnId)
                        .transactionStatus(
                                com.finsync.bankingsystem.gateway.domain.entity.Transaction.TransactionStatus.APPROVED)
                        .amount(amount)
                        .senderBalanceAfter(null)
                        .build();
                ctx.putData("transactionResponse", respDto);

                return Result.success(null);
            } else {
                auditEvent.setStatus(
                        com.finsync.bankingsystem.gateway.domain.entity.ExternalAuditEvent.EventStatus.FAILED);
                auditEvent.setRemarks(response.getResponseMessage());
                externalAuditEventRepository.save(auditEvent);

                return Result
                        .failure(new RuntimeException("External Transfer Failed: " + response.getResponseMessage()));
            }

        } catch (Exception e) {
            auditEvent.setStatus(com.finsync.bankingsystem.gateway.domain.entity.ExternalAuditEvent.EventStatus.FAILED);
            auditEvent.setRemarks("Error: " + e.getMessage());
            externalAuditEventRepository.save(auditEvent);
            return Result.failure(new RuntimeException("System Error during External Transfer", e));
        }
    }

    @Override
    public Result<Void> compensate(TransactionContext ctx, Void outcome, FailureDetail failure) {
        return Result.success(null);
    }
}
