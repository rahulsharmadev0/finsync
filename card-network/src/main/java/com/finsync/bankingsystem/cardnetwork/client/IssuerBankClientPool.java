package com.finsync.bankingsystem.cardnetwork.client;

import com.finsync.bankingsystem.gateway.grpc.IssuerBankServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.PreDestroy;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Connection pool for managing gRPC channels to issuer banks.
 * Maintains persistent connections and provides blocking stubs for communication.
 */
@Slf4j
@Component
public class IssuerBankClientPool {
    
    private final Map<String, ManagedChannel> channelCache = new ConcurrentHashMap<>();
    
    /**
     * Get or create a blocking stub for the given issuer bank endpoint.
     * Channels are cached and reused for performance.
     * 
     * @param endpoint gRPC endpoint (e.g., "localhost:9091")
     * @return Blocking stub for IssuerBankService
     */
    public IssuerBankServiceGrpc.IssuerBankServiceBlockingStub getStub(String endpoint) {
        ManagedChannel channel = channelCache.computeIfAbsent(endpoint, this::createChannel);
        return IssuerBankServiceGrpc.newBlockingStub(channel);
    }
    
    /**
     * Create a new managed channel with keep-alive and timeout settings.
     * 
     * @param endpoint Target endpoint
     * @return Configured ManagedChannel
     */
    private ManagedChannel createChannel(String endpoint) {
        log.info("Creating new gRPC channel to issuer bank: {}", endpoint);
        
        return ManagedChannelBuilder.forTarget(endpoint)
                .usePlaintext() // For development; use TLS in production
                .keepAliveTime(30, TimeUnit.SECONDS)
                .keepAliveTimeout(10, TimeUnit.SECONDS)
                .keepAliveWithoutCalls(true)
                .maxInboundMessageSize(4 * 1024 * 1024) // 4MB
                .build();
    }
    
    /**
     * Shutdown all managed channels gracefully on application shutdown.
     */
    @PreDestroy
    public void shutdown() {
        log.info("Shutting down all gRPC channels to issuer banks...");
        
        channelCache.forEach((endpoint, channel) -> {
            try {
                log.info("Shutting down channel to: {}", endpoint);
                channel.shutdown();
                
                if (!channel.awaitTermination(5, TimeUnit.SECONDS)) {
                    log.warn("Channel to {} did not terminate gracefully, forcing shutdown", endpoint);
                    channel.shutdownNow();
                }
            } catch (InterruptedException e) {
                log.error("Interrupted while shutting down channel to: {}", endpoint, e);
                channel.shutdownNow();
                Thread.currentThread().interrupt();
            }
        });
        
        channelCache.clear();
        log.info("All gRPC channels shut down successfully");
    }
    
    /**
     * Get the number of active channels in the pool.
     * 
     * @return Number of cached channels
     */
    public int getActiveChannelCount() {
        return channelCache.size();
    }
    
    /**
     * Manually close a specific channel (useful for testing or error recovery).
     * 
     * @param endpoint Endpoint to close
     */
    public void closeChannel(String endpoint) {
        ManagedChannel channel = channelCache.remove(endpoint);
        if (channel != null) {
            log.info("Manually closing channel to: {}", endpoint);
            channel.shutdown();
        }
    }
}
