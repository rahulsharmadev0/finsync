# finsync (Banking System)

Lightweight monorepo for banking backend and ATM frontend components used for development and demos.

## Overview

This repository contains multiple modules for a banking demo system including the gateway, card network, ATM frontend, and various modules used for testing and integration. The README below explains how to build and run the services locally and includes demo ATM credentials.

> NOTE: For detailed documentation of architecture, design, and modules, please refer to the [Documentation](./Documentation.md).

## Prerequisites

- Java 17+ (or the version required by each module)
- Maven 3.6+
- Docker & Docker Compose (for local DBs and dependent services)
- Git

## Step 1: Build All Modules & Start Infrastructure

1. From the repository root run the build helper (compiles all modules):

```bash
./install-compile-all.sh
```

2. Start infrastructure (DBs, other containers):

```bash
docker compose up -d
```

3. Verify containers are running:

```bash
docker container ls
```

## Step 2: Prepare Demo Package

From repository root, run:

```bash
chmod +x prepare_client_demo.sh
./prepare_client_demo.sh
```

✅ This will create a folder:

```
client_demo/
```

Inside it you will find:

```
client_demo/
  gateway.jar
  card-network.jar
  bsync-atm.war
  jetty-runner.jar
```

---

## Step 3: Run Services (Open Separate Terminals)

> ✅ IMPORTANT: Run each service in a separate terminal window.

Move to demo folder:

```bash
cd client_demo
```

---

### Terminal 1 — Start Card Network

```bash
java -jar card-network.jar
```

📄 Output log (optional):

```bash
java -jar card-network.jar > card-network.log 2>&1
```

---

### Terminal 2 — Start Gateway (HDFC)

```bash
java -jar gateway.jar --spring.profiles.active=hdfc
```

📄 Output log (optional):

```bash
java -jar gateway.jar --spring.profiles.active=hdfc > gateway-hdfc.log 2>&1
```

✅ HDFC Gateway URL:
[http://localhost:8081](http://localhost:8081)

---

### Terminal 3 — Start Gateway (SBI)

```bash
java -jar gateway.jar --spring.profiles.active=sbi
```

📄 Output log (optional):

```bash
java -jar gateway.jar --spring.profiles.active=sbi > gateway-sbi.log 2>&1
```

✅ SBI Gateway URL:
[http://localhost:8082](http://localhost:8082)

---

### Terminal 4 — Start ATM Frontend (WAR)

Make sure `jetty-runner.jar` exists:

```bash
ls -l jetty-runner.jar
```

Run frontend on port **8089**:

```bash
java -jar jetty-runner.jar --port 8089 bsync-atm.war
```

📄 Output log (optional):

```bash
java -jar jetty-runner.jar --port 8089 bsync-atm.war > frontend.log 2>&1
```

✅ ATM Frontend URL:
[http://localhost:8089](http://localhost:8089)

---

## 🌐 Demo URLs Summary

| Component    | URL                                            |
| ------------ | ---------------------------------------------- |
| HDFC Gateway | [http://localhost:8081](http://localhost:8081) |
| SBI Gateway  | [http://localhost:8082](http://localhost:8082) |
| ATM Frontend | [http://localhost:8089](http://localhost:8089) |

---

## 🛑 Stop Demo

To stop services, press:

```bash
CTRL + C
```

in each terminal.

To stop infra containers:

```bash
docker compose down
```

---

## ✅ Troubleshooting

### Port already in use (8081/8082/8089)

Find process using port:

```bash
lsof -i :8089 # Check your port here

kill -9 <PID> # Kill it
```

### Demo folder not created?

Run again:

```bash
./prepare_client_demo.sh
```

### jetty-runner.jar missing?

Re-run script OR manually download:

```bash
curl -L -o jetty-runner.jar https://repo1.maven.org/maven2/org/eclipse/jetty/jetty-runner/9.4.56.v20240826/jetty-runner-9.4.56.v20240826.jar
```
