# finsync (Banking System)

Lightweight monorepo for banking backend and ATM frontend components used for development and demos.

## Overview

This repository contains multiple modules for a banking demo system including the gateway, card network, ATM frontend, and various modules used for testing and integration. The README below explains how to build and run the services locally and includes demo ATM credentials.

## Prerequisites

- Java 17+ (or the version required by each module)
- Maven 3.6+
- Docker & Docker Compose (for local DBs and dependent services)
- Git

## Quick setup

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

## Run services (local development)

Open separate terminals for each service you want to run.

- Gateway (profiles available for different banks):

  Path: `gateway`

  Run HDFC profile:
  ```bash
  mvn spring-boot:run -Dspring-boot.run.profiles=hdfc
  ```

  Run SBI profile:
  ```bash
  mvn spring-boot:run -Dspring-boot.run.profiles=sbi
  ```

- Card Network backend:

  Path: `card-network`

  ```bash
  mvn spring-boot:run
  ```

- ZK ATM Client-Server (ATM frontend):

  Path: `bsync-atm-frontend`

  ```bash
  mvn jetty:run
  ```

Other modules (e.g., `async-mail-module`, `otp-module`, `hsm-module`, `proto-definitions`) can be built with Maven from their module directories.

## Build & tests

To run a module build or tests from the repo root using Maven reactor features:

```bash
mvn -am -pl <module-path> clean package
# Example: mvn -am -pl gateway clean package
```

Or build all modules using the provided script:

```bash
./install-compile-all.sh
```

## Demo ATM accounts (for local testing)

Use the following test cards/accounts when interacting with the ATM frontend in demo mode.

- Amit Kumar (HDFC)
  - Account: 2001000000001
  - Card: 4111200020000001
  - Expiry: 01/2029
  - CVV: 123
  - PIN: 1234

- RahulSharma (SBI)
  - Account: 1001000000001
  - Card: 4532123456789001
  - Expiry: 01/2029
  - CVV: 123
  - PIN: 1234

## Development notes

- The repo is organized as a multi-module Maven project. Each top-level folder contains its own `pom.xml`.
- Use the `-Dspring-boot.run.profiles=...` property to run the gateway with different bank profiles.
- `bsync-atm-frontend` uses Jetty for local UI development.

## Useful commands

- Start all services (if scripts are configured):

```bash
./start-all.sh
```

- Stop all services:

```bash
./stop-all.sh
```

- Prepare client demo (frontend packaging, assets):

```bash
./prepare_client_demo.sh
```

## Troubleshooting

- If services fail to start, check container logs and application logs in the module `target` or `logs/` directories.
- Verify Java and Maven versions match project requirements.

## Contributing

Feel free to open issues or pull requests. For larger changes, discuss the approach first via issue or PR description.

## License & Acknowledgements

See repository-level license if present. Contact the repository maintainer for commercial or redistribution questions.

---

If you'd like, I can also:

- Add a small table of contents at the top
- Add module-level run examples for any specific module (e.g., `gateway` or `card-network`)
- Create a CONTRIBUTING.md template

Tell me which next step you'd like.