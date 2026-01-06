package com.finsync.bankingsystem.gateway.atm.grpc;

import com.finsync.bankingsystem.gateway.domain.entity.Atm;
import com.finsync.bankingsystem.gateway.domain.entity.Atm.AtmStatus;
import com.finsync.bankingsystem.gateway.domain.entity.Atm.AtmType;
import com.finsync.bankingsystem.gateway.domain.exception.AtmBindingException;
import com.finsync.bankingsystem.gateway.domain.repository.AtmRepository;
import com.finsync.bankingsystem.gateway.domain.service.AtmBindingService;
import com.finsync.bankingsystem.gateway.grpc.atm.ATMInfo;
import com.finsync.bankingsystem.gateway.grpc.atm.ATMStatusRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.ATMStatusResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.AtmManagementServiceGrpc;
import com.finsync.bankingsystem.gateway.grpc.atm.ListATMsRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.ListATMsResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.BindATMRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.BindATMResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.UnbindATMRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.UnbindATMResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.HeartbeatRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.HeartbeatResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.BindingStatus;
import com.finsync.bankingsystem.gateway.grpc.atm.UpdateCapabilitiesRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.UpdateCapabilitiesResponse;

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
    private final AtmBindingService atmBindingService;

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
    // ATM Binding Methods (Distributed Terminal-to-ATM Locking)
    // ============================================================================

    /**
     * Bind an ATM to a terminal (machine).
     * Uses database-level locking to prevent race conditions.
     * This method is idempotent - multiple calls with same atmId/machineId will
     * succeed.
     */
    @Override
    public void bindATM(BindATMRequest request, StreamObserver<BindATMResponse> responseObserver) {
        try {
            log.info("gRPC BindATM called - ATM: {}, Machine: {}", request.getAtmId(), request.getMachineId());

            // Validate required fields
            if (request.getAtmId().isBlank() || request.getMachineId().isBlank()) {
                responseObserver.onError(Status.INVALID_ARGUMENT
                        .withDescription("atm_id and machine_id are required")
                        .asRuntimeException());
                return;
            }

            BindingStatus status = atmBindingService.bindAtm(request.getAtmId(), request.getMachineId());

            BindATMResponse response = BindATMResponse.newBuilder()
                    .setStatus(status)
                    .setAtmId(request.getAtmId())
                    .setMessage(getBindingStatusMessage(status))
                    .build();

            log.info("BindATM successful - ATM: {}, Machine: {}, Status: {}",
                    request.getAtmId(), request.getMachineId(), status);

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (AtmBindingException e) {
            log.warn("BindATM failed - ATM: {}, Machine: {}, Status: {}",
                    request.getAtmId(), request.getMachineId(), e.getBindingStatus());

            BindATMResponse response = BindATMResponse.newBuilder()
                    .setStatus(e.getBindingStatus())
                    .setAtmId(request.getAtmId())
                    .setMessage(e.getMessage())
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            log.error("BindATM failed - ATM: {}, Machine: {}, error: {}",
                    request.getAtmId(), request.getMachineId(), e.getMessage(), e);
            responseObserver.onError(Status.INTERNAL
                    .withDescription("Failed to bind ATM: " + e.getMessage())
                    .withCause(e)
                    .asRuntimeException());
        }
    }

    /**
     * Unbind an ATM from a terminal.
     * Only the terminal that owns the binding can unbind it.
     */
    @Override
    public void unbindATM(UnbindATMRequest request, StreamObserver<UnbindATMResponse> responseObserver) {
        try {
            log.info("gRPC UnbindATM called - ATM: {}, Machine: {}", request.getAtmId(), request.getMachineId());

            // Validate required fields
            if (request.getAtmId().isBlank() || request.getMachineId().isBlank()) {
                responseObserver.onError(Status.INVALID_ARGUMENT
                        .withDescription("atm_id and machine_id are required")
                        .asRuntimeException());
                return;
            }

            boolean success = atmBindingService.unbindAtm(request.getAtmId(), request.getMachineId());

            UnbindATMResponse response = UnbindATMResponse.newBuilder()
                    .setSuccess(success)
                    .setMessage(success ? "ATM unbound successfully" : "No binding found to unbind")
                    .build();

            log.info("UnbindATM completed - ATM: {}, Machine: {}, Success: {}",
                    request.getAtmId(), request.getMachineId(), success);

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            log.error("UnbindATM failed - ATM: {}, Machine: {}, error: {}",
                    request.getAtmId(), request.getMachineId(), e.getMessage(), e);
            responseObserver.onError(Status.INTERNAL
                    .withDescription("Failed to unbind ATM: " + e.getMessage())
                    .withCause(e)
                    .asRuntimeException());
        }
    }

    /**
     * Update heartbeat for an active binding.
     * Terminals must call this periodically to maintain their binding.
     */
    @Override
    public void heartbeatBinding(HeartbeatRequest request, StreamObserver<HeartbeatResponse> responseObserver) {
        try {
            log.debug("gRPC HeartbeatBinding called - ATM: {}, Machine: {}",
                    request.getAtmId(), request.getMachineId());

            // Validate required fields
            if (request.getAtmId().isBlank() || request.getMachineId().isBlank()) {
                responseObserver.onError(Status.INVALID_ARGUMENT
                        .withDescription("atm_id and machine_id are required")
                        .asRuntimeException());
                return;
            }

            boolean success = atmBindingService.heartbeat(request.getAtmId(), request.getMachineId());

            HeartbeatResponse response = HeartbeatResponse.newBuilder()
                    .setSuccess(success)
                    .setMessage(success ? "Heartbeat recorded" : "No active binding found")
                    .setNextHeartbeatMs(AtmBindingService.HEARTBEAT_INTERVAL_MS)
                    .build();

            if (!success) {
                log.warn("HeartbeatBinding failed - no active binding for ATM: {}, Machine: {}",
                        request.getAtmId(), request.getMachineId());
            }

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            log.error("HeartbeatBinding failed - ATM: {}, Machine: {}, error: {}",
                    request.getAtmId(), request.getMachineId(), e.getMessage(), e);
            responseObserver.onError(Status.INTERNAL
                    .withDescription("Failed to record heartbeat: " + e.getMessage())
                    .withCause(e)
                    .asRuntimeException());
        }
    }

    /**
     * Update ATM capabilities (enabled/disabled services).
     * Only allowed if the requesting machine has an active binding to the ATM.
     */
    @Override
    public void updateATMCapabilities(UpdateCapabilitiesRequest request,
            StreamObserver<UpdateCapabilitiesResponse> responseObserver) {
        try {
            log.info("gRPC UpdateATMCapabilities called - ATM: {}, Machine: {}", 
                    request.getAtmId(), request.getMachineId());

            // Verify the machine has an active binding to this ATM
            if (!atmBindingService.isValidBinding(request.getAtmId(), request.getMachineId())) {
                log.warn("UpdateATMCapabilities rejected - no valid binding for ATM: {}, Machine: {}",
                        request.getAtmId(), request.getMachineId());
                responseObserver.onNext(UpdateCapabilitiesResponse.newBuilder()
                        .setSuccess(false)
                        .setMessage("Not authorized - no active binding to this ATM")
                        .build());
                responseObserver.onCompleted();
                return;
            }

            // Find the ATM
            Optional<Atm> atmOpt = atmRepository.findById(request.getAtmId());
            if (atmOpt.isEmpty()) {
                log.warn("UpdateATMCapabilities failed - ATM not found: {}", request.getAtmId());
                responseObserver.onNext(UpdateCapabilitiesResponse.newBuilder()
                        .setSuccess(false)
                        .setMessage("ATM not found: " + request.getAtmId())
                        .build());
                responseObserver.onCompleted();
                return;
            }

            Atm atm = atmOpt.get();

            // Update capabilities
            atm.setCashWithdrawalEnabled(request.getCashWithdrawalEnabled());
            atm.setCashDepositEnabled(request.getCashDepositEnabled());
            atm.setBalanceInquiryEnabled(request.getBalanceInquiryEnabled());
            atm.setMiniStatementEnabled(request.getMiniStatementEnabled());
            atm.setPinChangeEnabled(request.getPinChangeEnabled());

            // Mark as not new for update (not insert)
            atm.markPersisted();

            // Save updated ATM
            Atm savedAtm = atmRepository.save(atm);

            log.info("ATM capabilities updated successfully - ATM: {}, withdrawal={}, deposit={}, balance={}, statement={}, pinChange={}",
                    request.getAtmId(),
                    savedAtm.getCashWithdrawalEnabled(),
                    savedAtm.getCashDepositEnabled(),
                    savedAtm.getBalanceInquiryEnabled(),
                    savedAtm.getMiniStatementEnabled(),
                    savedAtm.getPinChangeEnabled());

            // Build response with updated ATM info
            UpdateCapabilitiesResponse response = UpdateCapabilitiesResponse.newBuilder()
                    .setSuccess(true)
                    .setMessage("ATM capabilities updated successfully")
                    .setUpdatedAtmInfo(mapToAtmInfo(savedAtm))
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            log.error("UpdateATMCapabilities failed - ATM: {}, error: {}",
                    request.getAtmId(), e.getMessage(), e);
            responseObserver.onError(Status.INTERNAL
                    .withDescription("Failed to update ATM capabilities: " + e.getMessage())
                    .withCause(e)
                    .asRuntimeException());
        }
    }

    /**
     * Get user-friendly message for binding status.
     */
    private String getBindingStatusMessage(BindingStatus status) {
        return switch (status) {
            case BOUND_SUCCESSFULLY -> "ATM bound successfully";
            case ALREADY_BOUND_SAME_MACHINE -> "ATM already bound to this terminal (idempotent)";
            case ATM_BOUND_TO_ANOTHER -> "ATM is already bound to another terminal";
            case MACHINE_BOUND_TO_ANOTHER -> "This terminal is already bound to another ATM";
            case ATM_NOT_FOUND -> "ATM not found";
            case ATM_OFFLINE -> "ATM is currently offline";
            default -> "Unknown binding status";
        };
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
