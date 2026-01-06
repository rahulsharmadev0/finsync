package com.finsync.reporting.generator;

import com.finsync.reporting.dto.TransactionItemData;
import com.finsync.reporting.dto.TransactionStatementData;
import com.finsync.reporting.engine.DataBinder;
import com.finsync.reporting.engine.JasperEngine;
import com.finsync.reporting.template.TemplateRegistry;
import com.finsync.reporting.template.TemplateResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * Benchmark Test for PDF Generation Analysis.
 * Calculates execution time statistics for diverse scenarios.
 */
class PdfGenerationBenchmarkTest {

    private PdfGenerator pdfGenerator;
    private ExecutorService generatorPool;

    @BeforeEach
    void setUp() {
        // PRODUCTION-like setup
        TemplateRegistry registry = new TemplateRegistry();
        TemplateResolver resolver = new TemplateResolver();
        JasperEngine engine = new JasperEngine();
        DataBinder binder = new DataBinder();
        generatorPool = Executors.newFixedThreadPool(10); // Standard pool size

        pdfGenerator = new PdfGenerator(registry, resolver, engine, binder, generatorPool);
    }

    @AfterEach
    void tearDown() {
        if (generatorPool != null) {
            generatorPool.shutdownNow();
        }
    }

    @Test
    void runPerformanceBenchmark() throws Exception {
        System.out.println("\n========== PDF GENERATION PERFORMANCE REPORT ==========\n");
        System.out.printf("%-20s | %-10s | %-10s | %-10s | %-10s%n", "Scenario", "Min (ms)", "Max (ms)", "Avg (ms)",
                "P95 (ms)");
        System.out.println("-------------------------------------------------------------------------");

        // 1. Warmup
        warmup();

        // 2. Small Payload (10 Items)
        runScenario("Small (10 txns)", 10, 50);

        // 3. Medium Payload (100 Items)
        runScenario("Medium (100 txns)", 100, 50);

        // 4. Large Payload (1000 Items)
        runScenario("Large (1000 txns)", 1000, 10);

        // 5. Concurrent Load (20 parallel requests of 100 items)
        runConcurrentScenario("Concurrent (20x100)", 100, 20);

        System.out.println("=======================================================\n");
    }

    private void warmup() {
        try {
            // Run a few generations to warm up caches and JIT
            TransactionStatementData data = generateData(5);
            for (int i = 0; i < 5; i++) {
                pdfGenerator.generateTransactionStatement(data, "warmup-" + i);
            }
        } catch (Exception e) {
            System.err.println("Warmup failed: " + e.getMessage());
        }
    }

    private void runScenario(String name, int transactionCount, int iterations) {
        TransactionStatementData data = generateData(transactionCount);
        List<Long> latencies = new ArrayList<>();

        for (int i = 0; i < iterations; i++) {
            long start = System.nanoTime();
            try {
                byte[] result = pdfGenerator.generateTransactionStatement(data, "bench-" + name + "-" + i);
                if (result == null || result.length == 0)
                    throw new RuntimeException("Generated empty PDF");
            } catch (Exception e) {
                System.err.println("Error in " + name + ": " + e.getMessage());
            }
            long end = System.nanoTime();
            latencies.add(TimeUnit.NANOSECONDS.toMillis(end - start));
        }

        printMetrics(name, latencies);
    }

    private void runConcurrentScenario(String name, int transactionCount, int concurrencyLevel)
            throws InterruptedException {
        TransactionStatementData data = generateData(transactionCount);
        ExecutorService clientPool = Executors.newFixedThreadPool(concurrencyLevel);
        List<Callable<Long>> tasks = new ArrayList<>();

        for (int i = 0; i < concurrencyLevel; i++) {
            String corrId = "conc-" + i;
            tasks.add(() -> {
                long start = System.nanoTime();
                pdfGenerator.generateTransactionStatement(data, corrId);
                long end = System.nanoTime();
                return TimeUnit.NANOSECONDS.toMillis(end - start);
            });
        }

        long totalStart = System.currentTimeMillis();
        List<Future<Long>> futures = clientPool.invokeAll(tasks);

        List<Long> latencies = futures.stream().map(f -> {
            try {
                return f.get();
            } catch (Exception e) {
                return -1L;
            }
        }).collect(Collectors.toList());

        long totalTime = System.currentTimeMillis() - totalStart;

        clientPool.shutdown();

        printMetrics(name, latencies);
        System.out.println("   -> Total Wall Clock Time for " + concurrencyLevel + " requests: " + totalTime + " ms");
        System.out.println("   -> Throughput: " + (concurrencyLevel / (totalTime / 1000.0)) + " req/sec");
    }

    private void printMetrics(String name, List<Long> latencies) {
        Collections.sort(latencies);
        long min = latencies.get(0);
        long max = latencies.get(latencies.size() - 1);
        double avg = latencies.stream().mapToLong(Long::longValue).average().orElse(0.0);
        long p95 = latencies.get((int) (latencies.size() * 0.95));

        System.out.printf("%-20s | %-10d | %-10d | %-10.2f | %-10d%n", name, min, max, avg, p95);
    }

    private TransactionStatementData generateData(int count) {
        List<TransactionItemData> txns = new ArrayList<>();
        BigDecimal balance = BigDecimal.valueOf(10000);

        for (int i = 0; i < count; i++) {
            txns.add(new TransactionItemData(
                    "2023-01-01",
                    "Txn " + i,
                    "REF" + i,
                    "DEBIT",
                    BigDecimal.valueOf(10),
                    balance));
        }

        return new TransactionStatementData(
                "ACCT123", "User", "Savings", "Addr",
                "2023-01", "2023-02", "Branch", "BrAddr", "123", "email",
                "IFSC", "USD", true, "2023-12-21", txns);
    }
}
