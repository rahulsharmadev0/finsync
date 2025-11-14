package com.finsync.bankingsystem.gateway.grpc.atm;

import static io.grpc.MethodDescriptor.generateFullMethodName;

/**
 * <pre>
 * ATM Service - Gateway acts as server for ATM clients
 * </pre>
 */
@javax.annotation.Generated(
    value = "by gRPC proto compiler (version 1.62.2)",
    comments = "Source: atm_service.proto")
@io.grpc.stub.annotations.GrpcGenerated
public final class AtmServiceGrpc {

  private AtmServiceGrpc() {}

  public static final java.lang.String SERVICE_NAME = "atm.AtmService";

  // Static method descriptors that strictly reflect the proto.
  private static volatile io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.AuthInitRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse> getInitAuthMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "InitAuth",
      requestType = com.finsync.bankingsystem.gateway.grpc.atm.AuthInitRequest.class,
      responseType = com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.AuthInitRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse> getInitAuthMethod() {
    io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.AuthInitRequest, com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse> getInitAuthMethod;
    if ((getInitAuthMethod = AtmServiceGrpc.getInitAuthMethod) == null) {
      synchronized (AtmServiceGrpc.class) {
        if ((getInitAuthMethod = AtmServiceGrpc.getInitAuthMethod) == null) {
          AtmServiceGrpc.getInitAuthMethod = getInitAuthMethod =
              io.grpc.MethodDescriptor.<com.finsync.bankingsystem.gateway.grpc.atm.AuthInitRequest, com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "InitAuth"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.AuthInitRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse.getDefaultInstance()))
              .setSchemaDescriptor(new AtmServiceMethodDescriptorSupplier("InitAuth"))
              .build();
        }
      }
    }
    return getInitAuthMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationResponse> getVerifyPinMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "VerifyPin",
      requestType = com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationRequest.class,
      responseType = com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationResponse.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationResponse> getVerifyPinMethod() {
    io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationRequest, com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationResponse> getVerifyPinMethod;
    if ((getVerifyPinMethod = AtmServiceGrpc.getVerifyPinMethod) == null) {
      synchronized (AtmServiceGrpc.class) {
        if ((getVerifyPinMethod = AtmServiceGrpc.getVerifyPinMethod) == null) {
          AtmServiceGrpc.getVerifyPinMethod = getVerifyPinMethod =
              io.grpc.MethodDescriptor.<com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationRequest, com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationResponse>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "VerifyPin"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationResponse.getDefaultInstance()))
              .setSchemaDescriptor(new AtmServiceMethodDescriptorSupplier("VerifyPin"))
              .build();
        }
      }
    }
    return getVerifyPinMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.SessionEndRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.SessionEndResponse> getEndSessionMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "EndSession",
      requestType = com.finsync.bankingsystem.gateway.grpc.atm.SessionEndRequest.class,
      responseType = com.finsync.bankingsystem.gateway.grpc.atm.SessionEndResponse.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.SessionEndRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.SessionEndResponse> getEndSessionMethod() {
    io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.SessionEndRequest, com.finsync.bankingsystem.gateway.grpc.atm.SessionEndResponse> getEndSessionMethod;
    if ((getEndSessionMethod = AtmServiceGrpc.getEndSessionMethod) == null) {
      synchronized (AtmServiceGrpc.class) {
        if ((getEndSessionMethod = AtmServiceGrpc.getEndSessionMethod) == null) {
          AtmServiceGrpc.getEndSessionMethod = getEndSessionMethod =
              io.grpc.MethodDescriptor.<com.finsync.bankingsystem.gateway.grpc.atm.SessionEndRequest, com.finsync.bankingsystem.gateway.grpc.atm.SessionEndResponse>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "EndSession"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.SessionEndRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.SessionEndResponse.getDefaultInstance()))
              .setSchemaDescriptor(new AtmServiceMethodDescriptorSupplier("EndSession"))
              .build();
        }
      }
    }
    return getEndSessionMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.WithdrawRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse> getWithdrawMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "Withdraw",
      requestType = com.finsync.bankingsystem.gateway.grpc.atm.WithdrawRequest.class,
      responseType = com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.WithdrawRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse> getWithdrawMethod() {
    io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.WithdrawRequest, com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse> getWithdrawMethod;
    if ((getWithdrawMethod = AtmServiceGrpc.getWithdrawMethod) == null) {
      synchronized (AtmServiceGrpc.class) {
        if ((getWithdrawMethod = AtmServiceGrpc.getWithdrawMethod) == null) {
          AtmServiceGrpc.getWithdrawMethod = getWithdrawMethod =
              io.grpc.MethodDescriptor.<com.finsync.bankingsystem.gateway.grpc.atm.WithdrawRequest, com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "Withdraw"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.WithdrawRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse.getDefaultInstance()))
              .setSchemaDescriptor(new AtmServiceMethodDescriptorSupplier("Withdraw"))
              .build();
        }
      }
    }
    return getWithdrawMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse> getDepositMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "Deposit",
      requestType = com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest.class,
      responseType = com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse> getDepositMethod() {
    io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest, com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse> getDepositMethod;
    if ((getDepositMethod = AtmServiceGrpc.getDepositMethod) == null) {
      synchronized (AtmServiceGrpc.class) {
        if ((getDepositMethod = AtmServiceGrpc.getDepositMethod) == null) {
          AtmServiceGrpc.getDepositMethod = getDepositMethod =
              io.grpc.MethodDescriptor.<com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest, com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "Deposit"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse.getDefaultInstance()))
              .setSchemaDescriptor(new AtmServiceMethodDescriptorSupplier("Deposit"))
              .build();
        }
      }
    }
    return getDepositMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.TransferRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse> getTransferMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "Transfer",
      requestType = com.finsync.bankingsystem.gateway.grpc.atm.TransferRequest.class,
      responseType = com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.TransferRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse> getTransferMethod() {
    io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.TransferRequest, com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse> getTransferMethod;
    if ((getTransferMethod = AtmServiceGrpc.getTransferMethod) == null) {
      synchronized (AtmServiceGrpc.class) {
        if ((getTransferMethod = AtmServiceGrpc.getTransferMethod) == null) {
          AtmServiceGrpc.getTransferMethod = getTransferMethod =
              io.grpc.MethodDescriptor.<com.finsync.bankingsystem.gateway.grpc.atm.TransferRequest, com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "Transfer"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.TransferRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse.getDefaultInstance()))
              .setSchemaDescriptor(new AtmServiceMethodDescriptorSupplier("Transfer"))
              .build();
        }
      }
    }
    return getTransferMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse> getGetBalanceMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "GetBalance",
      requestType = com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest.class,
      responseType = com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse> getGetBalanceMethod() {
    io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest, com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse> getGetBalanceMethod;
    if ((getGetBalanceMethod = AtmServiceGrpc.getGetBalanceMethod) == null) {
      synchronized (AtmServiceGrpc.class) {
        if ((getGetBalanceMethod = AtmServiceGrpc.getGetBalanceMethod) == null) {
          AtmServiceGrpc.getGetBalanceMethod = getGetBalanceMethod =
              io.grpc.MethodDescriptor.<com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest, com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "GetBalance"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse.getDefaultInstance()))
              .setSchemaDescriptor(new AtmServiceMethodDescriptorSupplier("GetBalance"))
              .build();
        }
      }
    }
    return getGetBalanceMethod;
  }

  private static volatile io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.PinChangeRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.PinChangeResponse> getChangePinMethod;

  @io.grpc.stub.annotations.RpcMethod(
      fullMethodName = SERVICE_NAME + '/' + "ChangePin",
      requestType = com.finsync.bankingsystem.gateway.grpc.atm.PinChangeRequest.class,
      responseType = com.finsync.bankingsystem.gateway.grpc.atm.PinChangeResponse.class,
      methodType = io.grpc.MethodDescriptor.MethodType.UNARY)
  public static io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.PinChangeRequest,
      com.finsync.bankingsystem.gateway.grpc.atm.PinChangeResponse> getChangePinMethod() {
    io.grpc.MethodDescriptor<com.finsync.bankingsystem.gateway.grpc.atm.PinChangeRequest, com.finsync.bankingsystem.gateway.grpc.atm.PinChangeResponse> getChangePinMethod;
    if ((getChangePinMethod = AtmServiceGrpc.getChangePinMethod) == null) {
      synchronized (AtmServiceGrpc.class) {
        if ((getChangePinMethod = AtmServiceGrpc.getChangePinMethod) == null) {
          AtmServiceGrpc.getChangePinMethod = getChangePinMethod =
              io.grpc.MethodDescriptor.<com.finsync.bankingsystem.gateway.grpc.atm.PinChangeRequest, com.finsync.bankingsystem.gateway.grpc.atm.PinChangeResponse>newBuilder()
              .setType(io.grpc.MethodDescriptor.MethodType.UNARY)
              .setFullMethodName(generateFullMethodName(SERVICE_NAME, "ChangePin"))
              .setSampledToLocalTracing(true)
              .setRequestMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.PinChangeRequest.getDefaultInstance()))
              .setResponseMarshaller(io.grpc.protobuf.ProtoUtils.marshaller(
                  com.finsync.bankingsystem.gateway.grpc.atm.PinChangeResponse.getDefaultInstance()))
              .setSchemaDescriptor(new AtmServiceMethodDescriptorSupplier("ChangePin"))
              .build();
        }
      }
    }
    return getChangePinMethod;
  }

  /**
   * Creates a new async stub that supports all call types for the service
   */
  public static AtmServiceStub newStub(io.grpc.Channel channel) {
    io.grpc.stub.AbstractStub.StubFactory<AtmServiceStub> factory =
      new io.grpc.stub.AbstractStub.StubFactory<AtmServiceStub>() {
        @java.lang.Override
        public AtmServiceStub newStub(io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
          return new AtmServiceStub(channel, callOptions);
        }
      };
    return AtmServiceStub.newStub(factory, channel);
  }

  /**
   * Creates a new blocking-style stub that supports unary and streaming output calls on the service
   */
  public static AtmServiceBlockingStub newBlockingStub(
      io.grpc.Channel channel) {
    io.grpc.stub.AbstractStub.StubFactory<AtmServiceBlockingStub> factory =
      new io.grpc.stub.AbstractStub.StubFactory<AtmServiceBlockingStub>() {
        @java.lang.Override
        public AtmServiceBlockingStub newStub(io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
          return new AtmServiceBlockingStub(channel, callOptions);
        }
      };
    return AtmServiceBlockingStub.newStub(factory, channel);
  }

  /**
   * Creates a new ListenableFuture-style stub that supports unary calls on the service
   */
  public static AtmServiceFutureStub newFutureStub(
      io.grpc.Channel channel) {
    io.grpc.stub.AbstractStub.StubFactory<AtmServiceFutureStub> factory =
      new io.grpc.stub.AbstractStub.StubFactory<AtmServiceFutureStub>() {
        @java.lang.Override
        public AtmServiceFutureStub newStub(io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
          return new AtmServiceFutureStub(channel, callOptions);
        }
      };
    return AtmServiceFutureStub.newStub(factory, channel);
  }

  /**
   * <pre>
   * ATM Service - Gateway acts as server for ATM clients
   * </pre>
   */
  public interface AsyncService {

    /**
     * <pre>
     * Authentication
     * </pre>
     */
    default void initAuth(com.finsync.bankingsystem.gateway.grpc.atm.AuthInitRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getInitAuthMethod(), responseObserver);
    }

    /**
     */
    default void verifyPin(com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationResponse> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getVerifyPinMethod(), responseObserver);
    }

    /**
     */
    default void endSession(com.finsync.bankingsystem.gateway.grpc.atm.SessionEndRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.SessionEndResponse> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getEndSessionMethod(), responseObserver);
    }

    /**
     * <pre>
     * Transactions
     * </pre>
     */
    default void withdraw(com.finsync.bankingsystem.gateway.grpc.atm.WithdrawRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getWithdrawMethod(), responseObserver);
    }

    /**
     */
    default void deposit(com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getDepositMethod(), responseObserver);
    }

    /**
     */
    default void transfer(com.finsync.bankingsystem.gateway.grpc.atm.TransferRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getTransferMethod(), responseObserver);
    }

    /**
     */
    default void getBalance(com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getGetBalanceMethod(), responseObserver);
    }

    /**
     */
    default void changePin(com.finsync.bankingsystem.gateway.grpc.atm.PinChangeRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.PinChangeResponse> responseObserver) {
      io.grpc.stub.ServerCalls.asyncUnimplementedUnaryCall(getChangePinMethod(), responseObserver);
    }
  }

  /**
   * Base class for the server implementation of the service AtmService.
   * <pre>
   * ATM Service - Gateway acts as server for ATM clients
   * </pre>
   */
  public static abstract class AtmServiceImplBase
      implements io.grpc.BindableService, AsyncService {

    @java.lang.Override public final io.grpc.ServerServiceDefinition bindService() {
      return AtmServiceGrpc.bindService(this);
    }
  }

  /**
   * A stub to allow clients to do asynchronous rpc calls to service AtmService.
   * <pre>
   * ATM Service - Gateway acts as server for ATM clients
   * </pre>
   */
  public static final class AtmServiceStub
      extends io.grpc.stub.AbstractAsyncStub<AtmServiceStub> {
    private AtmServiceStub(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      super(channel, callOptions);
    }

    @java.lang.Override
    protected AtmServiceStub build(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      return new AtmServiceStub(channel, callOptions);
    }

    /**
     * <pre>
     * Authentication
     * </pre>
     */
    public void initAuth(com.finsync.bankingsystem.gateway.grpc.atm.AuthInitRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getInitAuthMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     */
    public void verifyPin(com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationResponse> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getVerifyPinMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     */
    public void endSession(com.finsync.bankingsystem.gateway.grpc.atm.SessionEndRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.SessionEndResponse> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getEndSessionMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     * <pre>
     * Transactions
     * </pre>
     */
    public void withdraw(com.finsync.bankingsystem.gateway.grpc.atm.WithdrawRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getWithdrawMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     */
    public void deposit(com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getDepositMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     */
    public void transfer(com.finsync.bankingsystem.gateway.grpc.atm.TransferRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getTransferMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     */
    public void getBalance(com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getGetBalanceMethod(), getCallOptions()), request, responseObserver);
    }

    /**
     */
    public void changePin(com.finsync.bankingsystem.gateway.grpc.atm.PinChangeRequest request,
        io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.PinChangeResponse> responseObserver) {
      io.grpc.stub.ClientCalls.asyncUnaryCall(
          getChannel().newCall(getChangePinMethod(), getCallOptions()), request, responseObserver);
    }
  }

  /**
   * A stub to allow clients to do synchronous rpc calls to service AtmService.
   * <pre>
   * ATM Service - Gateway acts as server for ATM clients
   * </pre>
   */
  public static final class AtmServiceBlockingStub
      extends io.grpc.stub.AbstractBlockingStub<AtmServiceBlockingStub> {
    private AtmServiceBlockingStub(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      super(channel, callOptions);
    }

    @java.lang.Override
    protected AtmServiceBlockingStub build(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      return new AtmServiceBlockingStub(channel, callOptions);
    }

    /**
     * <pre>
     * Authentication
     * </pre>
     */
    public com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse initAuth(com.finsync.bankingsystem.gateway.grpc.atm.AuthInitRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getInitAuthMethod(), getCallOptions(), request);
    }

    /**
     */
    public com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationResponse verifyPin(com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getVerifyPinMethod(), getCallOptions(), request);
    }

    /**
     */
    public com.finsync.bankingsystem.gateway.grpc.atm.SessionEndResponse endSession(com.finsync.bankingsystem.gateway.grpc.atm.SessionEndRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getEndSessionMethod(), getCallOptions(), request);
    }

    /**
     * <pre>
     * Transactions
     * </pre>
     */
    public com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse withdraw(com.finsync.bankingsystem.gateway.grpc.atm.WithdrawRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getWithdrawMethod(), getCallOptions(), request);
    }

    /**
     */
    public com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse deposit(com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getDepositMethod(), getCallOptions(), request);
    }

    /**
     */
    public com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse transfer(com.finsync.bankingsystem.gateway.grpc.atm.TransferRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getTransferMethod(), getCallOptions(), request);
    }

    /**
     */
    public com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse getBalance(com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getGetBalanceMethod(), getCallOptions(), request);
    }

    /**
     */
    public com.finsync.bankingsystem.gateway.grpc.atm.PinChangeResponse changePin(com.finsync.bankingsystem.gateway.grpc.atm.PinChangeRequest request) {
      return io.grpc.stub.ClientCalls.blockingUnaryCall(
          getChannel(), getChangePinMethod(), getCallOptions(), request);
    }
  }

  /**
   * A stub to allow clients to do ListenableFuture-style rpc calls to service AtmService.
   * <pre>
   * ATM Service - Gateway acts as server for ATM clients
   * </pre>
   */
  public static final class AtmServiceFutureStub
      extends io.grpc.stub.AbstractFutureStub<AtmServiceFutureStub> {
    private AtmServiceFutureStub(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      super(channel, callOptions);
    }

    @java.lang.Override
    protected AtmServiceFutureStub build(
        io.grpc.Channel channel, io.grpc.CallOptions callOptions) {
      return new AtmServiceFutureStub(channel, callOptions);
    }

    /**
     * <pre>
     * Authentication
     * </pre>
     */
    public com.google.common.util.concurrent.ListenableFuture<com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse> initAuth(
        com.finsync.bankingsystem.gateway.grpc.atm.AuthInitRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getInitAuthMethod(), getCallOptions()), request);
    }

    /**
     */
    public com.google.common.util.concurrent.ListenableFuture<com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationResponse> verifyPin(
        com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getVerifyPinMethod(), getCallOptions()), request);
    }

    /**
     */
    public com.google.common.util.concurrent.ListenableFuture<com.finsync.bankingsystem.gateway.grpc.atm.SessionEndResponse> endSession(
        com.finsync.bankingsystem.gateway.grpc.atm.SessionEndRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getEndSessionMethod(), getCallOptions()), request);
    }

    /**
     * <pre>
     * Transactions
     * </pre>
     */
    public com.google.common.util.concurrent.ListenableFuture<com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse> withdraw(
        com.finsync.bankingsystem.gateway.grpc.atm.WithdrawRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getWithdrawMethod(), getCallOptions()), request);
    }

    /**
     */
    public com.google.common.util.concurrent.ListenableFuture<com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse> deposit(
        com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getDepositMethod(), getCallOptions()), request);
    }

    /**
     */
    public com.google.common.util.concurrent.ListenableFuture<com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse> transfer(
        com.finsync.bankingsystem.gateway.grpc.atm.TransferRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getTransferMethod(), getCallOptions()), request);
    }

    /**
     */
    public com.google.common.util.concurrent.ListenableFuture<com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse> getBalance(
        com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getGetBalanceMethod(), getCallOptions()), request);
    }

    /**
     */
    public com.google.common.util.concurrent.ListenableFuture<com.finsync.bankingsystem.gateway.grpc.atm.PinChangeResponse> changePin(
        com.finsync.bankingsystem.gateway.grpc.atm.PinChangeRequest request) {
      return io.grpc.stub.ClientCalls.futureUnaryCall(
          getChannel().newCall(getChangePinMethod(), getCallOptions()), request);
    }
  }

  private static final int METHODID_INIT_AUTH = 0;
  private static final int METHODID_VERIFY_PIN = 1;
  private static final int METHODID_END_SESSION = 2;
  private static final int METHODID_WITHDRAW = 3;
  private static final int METHODID_DEPOSIT = 4;
  private static final int METHODID_TRANSFER = 5;
  private static final int METHODID_GET_BALANCE = 6;
  private static final int METHODID_CHANGE_PIN = 7;

  private static final class MethodHandlers<Req, Resp> implements
      io.grpc.stub.ServerCalls.UnaryMethod<Req, Resp>,
      io.grpc.stub.ServerCalls.ServerStreamingMethod<Req, Resp>,
      io.grpc.stub.ServerCalls.ClientStreamingMethod<Req, Resp>,
      io.grpc.stub.ServerCalls.BidiStreamingMethod<Req, Resp> {
    private final AsyncService serviceImpl;
    private final int methodId;

    MethodHandlers(AsyncService serviceImpl, int methodId) {
      this.serviceImpl = serviceImpl;
      this.methodId = methodId;
    }

    @java.lang.Override
    @java.lang.SuppressWarnings("unchecked")
    public void invoke(Req request, io.grpc.stub.StreamObserver<Resp> responseObserver) {
      switch (methodId) {
        case METHODID_INIT_AUTH:
          serviceImpl.initAuth((com.finsync.bankingsystem.gateway.grpc.atm.AuthInitRequest) request,
              (io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse>) responseObserver);
          break;
        case METHODID_VERIFY_PIN:
          serviceImpl.verifyPin((com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationRequest) request,
              (io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationResponse>) responseObserver);
          break;
        case METHODID_END_SESSION:
          serviceImpl.endSession((com.finsync.bankingsystem.gateway.grpc.atm.SessionEndRequest) request,
              (io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.SessionEndResponse>) responseObserver);
          break;
        case METHODID_WITHDRAW:
          serviceImpl.withdraw((com.finsync.bankingsystem.gateway.grpc.atm.WithdrawRequest) request,
              (io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse>) responseObserver);
          break;
        case METHODID_DEPOSIT:
          serviceImpl.deposit((com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest) request,
              (io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse>) responseObserver);
          break;
        case METHODID_TRANSFER:
          serviceImpl.transfer((com.finsync.bankingsystem.gateway.grpc.atm.TransferRequest) request,
              (io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse>) responseObserver);
          break;
        case METHODID_GET_BALANCE:
          serviceImpl.getBalance((com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest) request,
              (io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse>) responseObserver);
          break;
        case METHODID_CHANGE_PIN:
          serviceImpl.changePin((com.finsync.bankingsystem.gateway.grpc.atm.PinChangeRequest) request,
              (io.grpc.stub.StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.PinChangeResponse>) responseObserver);
          break;
        default:
          throw new AssertionError();
      }
    }

    @java.lang.Override
    @java.lang.SuppressWarnings("unchecked")
    public io.grpc.stub.StreamObserver<Req> invoke(
        io.grpc.stub.StreamObserver<Resp> responseObserver) {
      switch (methodId) {
        default:
          throw new AssertionError();
      }
    }
  }

  public static final io.grpc.ServerServiceDefinition bindService(AsyncService service) {
    return io.grpc.ServerServiceDefinition.builder(getServiceDescriptor())
        .addMethod(
          getInitAuthMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.finsync.bankingsystem.gateway.grpc.atm.AuthInitRequest,
              com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse>(
                service, METHODID_INIT_AUTH)))
        .addMethod(
          getVerifyPinMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationRequest,
              com.finsync.bankingsystem.gateway.grpc.atm.PinVerificationResponse>(
                service, METHODID_VERIFY_PIN)))
        .addMethod(
          getEndSessionMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.finsync.bankingsystem.gateway.grpc.atm.SessionEndRequest,
              com.finsync.bankingsystem.gateway.grpc.atm.SessionEndResponse>(
                service, METHODID_END_SESSION)))
        .addMethod(
          getWithdrawMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.finsync.bankingsystem.gateway.grpc.atm.WithdrawRequest,
              com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse>(
                service, METHODID_WITHDRAW)))
        .addMethod(
          getDepositMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest,
              com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse>(
                service, METHODID_DEPOSIT)))
        .addMethod(
          getTransferMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.finsync.bankingsystem.gateway.grpc.atm.TransferRequest,
              com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse>(
                service, METHODID_TRANSFER)))
        .addMethod(
          getGetBalanceMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest,
              com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse>(
                service, METHODID_GET_BALANCE)))
        .addMethod(
          getChangePinMethod(),
          io.grpc.stub.ServerCalls.asyncUnaryCall(
            new MethodHandlers<
              com.finsync.bankingsystem.gateway.grpc.atm.PinChangeRequest,
              com.finsync.bankingsystem.gateway.grpc.atm.PinChangeResponse>(
                service, METHODID_CHANGE_PIN)))
        .build();
  }

  private static abstract class AtmServiceBaseDescriptorSupplier
      implements io.grpc.protobuf.ProtoFileDescriptorSupplier, io.grpc.protobuf.ProtoServiceDescriptorSupplier {
    AtmServiceBaseDescriptorSupplier() {}

    @java.lang.Override
    public com.google.protobuf.Descriptors.FileDescriptor getFileDescriptor() {
      return com.finsync.bankingsystem.gateway.grpc.atm.AtmServiceProto.getDescriptor();
    }

    @java.lang.Override
    public com.google.protobuf.Descriptors.ServiceDescriptor getServiceDescriptor() {
      return getFileDescriptor().findServiceByName("AtmService");
    }
  }

  private static final class AtmServiceFileDescriptorSupplier
      extends AtmServiceBaseDescriptorSupplier {
    AtmServiceFileDescriptorSupplier() {}
  }

  private static final class AtmServiceMethodDescriptorSupplier
      extends AtmServiceBaseDescriptorSupplier
      implements io.grpc.protobuf.ProtoMethodDescriptorSupplier {
    private final java.lang.String methodName;

    AtmServiceMethodDescriptorSupplier(java.lang.String methodName) {
      this.methodName = methodName;
    }

    @java.lang.Override
    public com.google.protobuf.Descriptors.MethodDescriptor getMethodDescriptor() {
      return getServiceDescriptor().findMethodByName(methodName);
    }
  }

  private static volatile io.grpc.ServiceDescriptor serviceDescriptor;

  public static io.grpc.ServiceDescriptor getServiceDescriptor() {
    io.grpc.ServiceDescriptor result = serviceDescriptor;
    if (result == null) {
      synchronized (AtmServiceGrpc.class) {
        result = serviceDescriptor;
        if (result == null) {
          serviceDescriptor = result = io.grpc.ServiceDescriptor.newBuilder(SERVICE_NAME)
              .setSchemaDescriptor(new AtmServiceFileDescriptorSupplier())
              .addMethod(getInitAuthMethod())
              .addMethod(getVerifyPinMethod())
              .addMethod(getEndSessionMethod())
              .addMethod(getWithdrawMethod())
              .addMethod(getDepositMethod())
              .addMethod(getTransferMethod())
              .addMethod(getGetBalanceMethod())
              .addMethod(getChangePinMethod())
              .build();
        }
      }
    }
    return result;
  }
}
