# Document Reporting Module

## Overview

The `doc-reporting-module` is a pure Java library responsible for generating secure, read-only PDF documents for the banking system. It uses **JasperReports** as the underlying engine and is designed for high performance, thread safety, and resource isolation.

This module is **synchronous** from the API perspective but uses an internal **ThreadPoolExecutor** to offload heavy rendering tasks, ensuring that the calling service remains responsive.

## Key Features

- **Pure Java:** No external service dependencies.
- **Thread Safe:** Internal concurrency management using `ExecutorService`.
- **Pre-compiled Templates:** Uses `.jasper` files compiled at build time (never at runtime).
- **High Performance:** Internal caching of templates and optimized data binding.
- **Fail-Fast:** Explicit validations for required data fields.

## Usage

### dependency

```xml
<dependency>
    <groupId>com.finsync.reporting</groupId>
    <artifactId>doc-reporting-module</artifactId>
    <version>1.0.0</version>
</dependency>
```

### Code Example

```java
// 1. Initialize Generator (Singleton recommended)
PdfGenerator generator = new PdfGenerator();

// 2. Prepare Data
TransactionStatementData data = new TransactionStatementData(
    "1234567890", "John Doe", "Savings", ...
);

// 3. Generate PDF (Synchronous call, internal async execution)
try {
    byte[] pdfBytes = generator.generateTransactionStatement(data, "correlation-id-123");

    // Save or send bytes...
} catch (PdfGenerationException e) {
    // Handle error
}
```

## Performance Benchmark

The module includes a comprehensive performance benchmark suite (`PdfGenerationBenchmarkTest`) covering various load scenarios.

**Environment:**

- **CPU:** Apple Silicon / Modern Multi-core
- **JVM:** Java 21
- **Pool Size:** 10 threads

**Results:**

| Scenario        | Transactions   | Min (ms) | Max (ms) | Avg (ms)   | P95 (ms) |
| :-------------- | :------------- | :------- | :------- | :--------- | :------- |
| **Small Load**  | 10             | ~11      | ~24      | **14.28**  | 21       |
| **Medium Load** | 100            | ~13      | ~29      | **15.90**  | 18       |
| **Large Load**  | 1000           | ~156     | ~321     | **189.60** | 321      |
| **Concurrent**  | 100 (x20 reqs) | ~16      | ~40      | **28.50**  | 40       |

### Analysis

- **Throughput:** ~277 requests/second under concurrent load.
- **Latency:** Extremely low overhead (~15ms) for typical statements.
- **Pagination:** Linear scaling for multi-page reports (4 pages ~190ms).
- **Concurrency:** Thread pool effectively isolates parallel requests, maintaining low latency even under load.

## Project Structure

```
src/
├── main/
│   ├── java/com/finsync/reporting/
│   │   ├── generator/       # Public API (PdfGenerator)
│   │   ├── engine/          # JasperReports core wrappers
│   │   ├── template/        # Template resolution & caching
│   │   └── dto/             # Data Transfer Objects
│   └── resources/templates/ # Jasper template source files
└── test/
    └── java/com/finsync/reporting/generator/
        ├── PdfGeneratorTest.java            # Unit tests
        ├── PdfGenerationIntegrationTest.java # Integration tests
        └── PdfGenerationBenchmarkTest.java   # Performance benchmarks
```

## Testing

Run all tests including benchmarks:

```bash
mvn test
```

_Note: Due to JasperReports reflection requirements on Java 21, surefire is configured with `--add-opens` flags automatically._
