Flow

```
Request → Controller (route handler)
        → Service (business logic)
        → Repository (database interaction)
```

| Mistake                                         | Why It’s Bad                        |
| ----------------------------------------------- | ----------------------------------- |
| Business logic inside controller                | Breaks reusability, hard to test    |
| Repository doing calculations or sending emails | Violates Single Responsibility      |
| Service layer just calling repository           | No added value, useless abstraction |

---

## Required Operation

Their should be a User Session b/w ATM with server

- Cash withdraw transaction
  transaction start:

  - check sufficient balance
  - if true, subtract balance
  - add transaction in transaction table
    transaction end;

- Cast deposit transaction

- Fund Transfer

- Get Balance

- Get Account Details by id (account, ifsc)

- Atm Pin Change

- Atm Login
  - Send OTP

---

Unused dependencies:

- org.springframework.boot:spring-boot-starter-amqp
- org.springframework.boot:spring-boot-starter-data-jdbc
- org.springframework.boot:spring-boot-starter-data-redis-reactive
- org.springframework.boot:spring-boot-starter-security
- org.springframework.boot:spring-boot-starter-web
- org.springframework.boot:spring-boot-starter-test
- io.projectreactor:reactor-test
- org.springframework.amqp:spring-rabbit-test
- org.springframework.security:spring-security-test
