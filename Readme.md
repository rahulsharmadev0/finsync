## START:

--
Open 4 T
--

PATH: finsync

- CMD: ./install-compile-all.sh

## Start DBs:

- Docker image run:
  CMD: docker compose up -d

## Conformation is Images are runnning or not:

- CMD: docker container ls

## Start Banking Backend:
Run cmd on different terminals
PATH: finsync/gateway

CMD:
- HDFC:mvn spring-boot:run -Dspring-boot.run.profiles=hdfc
- SBI: mvn spring-boot:run -Dspring-boot.run.profiles=sbi


## CARD NETWORK BACKEND

PATH: finsync/card-network

CMD: mvn spring-boot:run


## ZK ATM Clent-Server 

PATH: finsync/bsync-atm-frontend
CMD: mvn jetty:run

---

User for ATM use:

Accounts:

Amit Kumar (HDFC):
A/c: 2001000000001
Card: 4111200020000001
Expiry: 01/2029
CVV: 123
Pin: 1234

---

RahulSharma (SBI): 
A/c: 1001000000001
Card: 4532123456789001
Expiry: 01/2029
CVV: 123
Pin: 1234