# Bank Configurations:

## 1. HDFC

- server.address=localhost:8081
- grpc.server.address=0.0.0.0
- grpc.server.port=9091

MYSql Configurations:

- jdbc:mysql://localhost:3301/banking_system

Redis Configurations:

- spring.data.redis.host=localhost
- spring.data.redis.port=6301

## 2. SBI

- server.address=localhost:8082
- grpc.server.address=0.0.0.0
- grpc.server.port=9092

MYSql Configurations:

- jdbc:mysql://localhost:3302/banking_system

Redis Configurations:

- spring.data.redis.host=localhost
- spring.data.redis.port=6302

---

# Card Network Configurations:

- server.port=8086
- grpc.server.port=9096
- grpc.server.address=0.0.0.0

MYSql Configurations:

- jdbc:mysql://localhost:3306/card_network_db

Redis Configurations:

- spring.data.redis.host=localhost
- spring.data.redis.port=6306

---

With the above configuration, set up my project configurations, sorted, I can do real production demo.

Overview of Critical Components:
for two bank, we need to do two different ports and different database and different redis for each bank.
