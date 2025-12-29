# Bank System API Gateway

A production-grade ATM Gateway REST API implementation based on the ATM-Flow.md design specification.

## Architecture Overview

This project implements a secure ATM ↔ CBS (Core Banking System) communication gateway with:

- **Spring Boot 3.5.6** - Latest Spring Boot framework
- **Spring JDBC** - Direct JDBC without JPA/Hibernate
- **Redis** - Session and idempotency management
- **MySQL** - Core banking data storage
- **mTLS Support** - Mutual TLS for secure ATM communication (configurable)

## Key Features

### 1. **Session Management**
- Redis-based ATM session storage
- 3-minute session timeout
- TLS session binding
- Session validation on every request

### 2. **Idempotency Support**
- Prevents duplicate transaction processing
- 24-hour idempotency key retention
- Cached response replay for duplicate requests

### 3. **Transaction Safety**
- Atomic database operations with Spring @Transactional
- Balance verification before withdrawal/transfer
- ATM cash balance tracking
- Comprehensive transaction logging

### 4. **Security**
- Card validation (status, expiry, fraud checks)
- PIN verification (HSM-ready architecture)
- Account status validation
- Failed PIN attempt tracking (auto-block after 3 attempts)

## REST API Endpoints

Comming soon


TODO:

