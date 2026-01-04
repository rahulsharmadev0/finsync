package com.finsync.bankingsystem.gateway.atm.grpc;

import com.finsync.bankingsystem.gateway.domain.entity.Atm;
import com.finsync.bankingsystem.gateway.domain.entity.Atm.AtmStatus;
import com.finsync.bankingsystem.gateway.domain.entity.Atm.AtmType;
import com.finsync.bankingsystem.gateway.domain.repository.AtmRepository;
import com.finsync.bankingsystem.gateway.grpc.atm.ATMInfo;
import com.finsync.bankingsystem.gateway.grpc.atm.ATMStatusRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.ATMStatusResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.AtmManagementServiceGrpc;
import com.finsync.bankingsystem.gateway.grpc.atm.ListATMsRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.ListATMsResponse;

import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;

import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * gRPC Service Implementation for ATM Management operations.
 * Provides operations for listing ATMs and retrieving ATM status.
 * Used by ATM frontend engineer interface to select and bind ATM machines.
 */
@Slf4j
@GrpcService
@RequiredArgsConstructor
public class AtmManagementServiceImpl extends AtmManagementServiceGrpc.AtmManagementServiceImplBase {

    private final AtmRepository atmRepository;

    /**
     * List all available ATMs with optional filtering by status, type, and IFSC
     * code.
     */
    @Override
    public void listAvailableATMs(ListATMsRequest request, StreamObserver<ListATMsResponse> responseObserver) {
        try {
            log.info("gRPC ListAvailableATMs called with filters - status: {}, type: {}, ifsc: {}",
                    request.getStatusFilter(), request.getTypeFilter(), request.getIfscCode());

            // Fetch all ATMs
            List<Atm> allAtms = atmRepository.findAll();

            // Apply filters
            List<Atm> filteredAtms = allAtms.stream()
                    .filter(atm -> filterByStatus(atm, request))
                    .filter(atm -> filterByType(atm, request))
                    .filter(atm -> filterByIfsc(atm, request))
                    .collect(Collectors.toList());

            // Convert to gRPC response
            List<ATMInfo> atmInfoList = filteredAtms.stream()
                    .map(this::mapToAtmInfo)
                    .collect(Collectors.toList());

            ListATMsResponse response = ListATMsResponse.newBuilder()
                    .addAllAtms(atmInfoList)
                    .setTotalCount(atmInfoList.size())
                    .build();

            log.info("ListAvailableATMs successful - returned {} ATMs", atmInfoList.size());

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            log.error("ListAvailableATMs failed: error={}", e.getMessage(), e);
            responseObserver.onError(Status.INTERNAL
                    .withDescription("Failed to list ATMs: " + e.getMessage())
                    .withCause(e)
                    .asRuntimeException());
        }
    }

    /**
     * Get detailed status of a specific ATM.
     */
    @Override
    public void getATMStatus(ATMStatusRequest request, StreamObserver<ATMStatusResponse> responseObserver) {
        try {
            log.info("gRPC GetATMStatus called for ATM ID: {}", request.getAtmId());

            Optional<Atm> atmOpt = atmRepository.findById(request.getAtmId());

            if (atmOpt.isEmpty()) {
                ATMStatusResponse response = ATMStatusResponse.newBuilder()
                        .setMessage("ATM not found: " + request.getAtmId())
                        .build();

                responseObserver.onNext(response);
                responseObserver.onCompleted();
                return;
            }

            Atm atm = atmOpt.get();
            ATMInfo atmInfo = mapToAtmInfo(atm);

            ATMStatusResponse response = ATMStatusResponse.newBuilder()
                    .setAtmInfo(atmInfo)
                    .setMessage("ATM status retrieved successfully")
                    .build();

            log.info("GetATMStatus successful for ATM: {}", request.getAtmId());

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            log.error("GetATMStatus failed for ATM {}: error={}", request.getAtmId(), e.getMessage(), e);
            responseObserver.onError(Status.INTERNAL
                    .withDescription("Failed to get ATM status: " + e.getMessage())
                    .withCause(e)
                    .asRuntimeException());
        }
    }

    // ============================================================================
    // Helper Methods
    // ============================================================================

    /**
     * Filter ATMs by status if specified in request.
     */
    private boolean filterByStatus(Atm atm, ListATMsRequest request) {
        if (request.getStatusFilter() == com.finsync.bankingsystem.gateway.grpc.atm.ATMStatus.ATM_STATUS_UNSPECIFIED) {
            return true; // No filter
        }
        return mapAtmStatus(atm.getAtmStatus()) == request.getStatusFilter();
    }

    /**
     * Filter ATMs by type if specified in request.
     */
    private boolean filterByType(Atm atm, ListATMsRequest request) {
        if (request.getTypeFilter() == com.finsync.bankingsystem.gateway.grpc.atm.ATMType.ATM_TYPE_UNSPECIFIED) {
            return true; // No filter
        }
        return mapAtmType(atm.getAtmType()) == request.getTypeFilter();
    }

    /**
     * Filter ATMs by IFSC code if specified in request.
     */
    private boolean filterByIfsc(Atm atm, ListATMsRequest request) {
        if (request.getIfscCode() == null || request.getIfscCode().isBlank()) {
            return true; // No filter
        }
        return atm.getIfscCode() != null && atm.getIfscCode().equals(request.getIfscCode());
    }

    /**
     * Map ATM entity to gRPC ATMInfo message.
     */
    private ATMInfo mapToAtmInfo(Atm atm) {
        ATMInfo.Builder builder = ATMInfo.newBuilder()
                .setAtmId(atm.getAtmId())
                .setStatus(mapAtmStatus(atm.getAtmStatus()))
                .setType(mapAtmType(atm.getAtmType()))
                .setCashWithdrawalEnabled(atm.getCashWithdrawalEnabled())
                .setCashDepositEnabled(atm.getCashDepositEnabled())
                .setBalanceInquiryEnabled(atm.getBalanceInquiryEnabled())
                .setMiniStatementEnabled(atm.getMiniStatementEnabled())
                .setPinChangeEnabled(atm.getPinChangeEnabled());

        // Add IFSC code if present
        if (atm.getIfscCode() != null) {
            builder.setIfscCode(atm.getIfscCode());
        }

        // TODO: Add address lookup using AddressRepository with addressId
        // For now, setting basic placeholders if addressId exists
        if (atm.getAddressId() != null) {
            builder.setLocationAddressLine1("Address details pending");
        }

        // Add timestamp fields if present
        if (atm.getLastMaintenanceAt() != null) {
            builder.setLastMaintenanceAt(atm.getLastMaintenanceAt().atZone(ZoneId.systemDefault()).toEpochSecond());
        }
        if (atm.getNextMaintenanceAt() != null) {
            builder.setNextMaintenanceAt(atm.getNextMaintenanceAt().atZone(ZoneId.systemDefault()).toEpochSecond());
        }

        return builder.build();
    }

    /**
     * Map entity AtmStatus to gRPC enum.
     */
    private com.finsync.bankingsystem.gateway.grpc.atm.ATMStatus mapAtmStatus(AtmStatus status) {
        return switch (status) {
            case ONLINE -> com.finsync.bankingsystem.gateway.grpc.atm.ATMStatus.ONLINE;
            case OFFLINE -> com.finsync.bankingsystem.gateway.grpc.atm.ATMStatus.OFFLINE;
            case MAINTENANCE -> com.finsync.bankingsystem.gateway.grpc.atm.ATMStatus.MAINTENANCE;
            case OUT_OF_SERVICE -> com.finsync.bankingsystem.gateway.grpc.atm.ATMStatus.OUT_OF_SERVICE;
        };
    }

    /**
     * Map entity AtmType to gRPC enum.
     */
    private com.finsync.bankingsystem.gateway.grpc.atm.ATMType mapAtmType(AtmType type) {
        return switch (type) {
            case ONSITE -> com.finsync.bankingsystem.gateway.grpc.atm.ATMType.ONSITE;
            case OFFSITE -> com.finsync.bankingsystem.gateway.grpc.atm.ATMType.OFFSITE;
        };
    }
}
