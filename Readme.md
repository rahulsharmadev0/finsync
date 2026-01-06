## START:

PATH: finsync

- CMD: ./install-compile-all.sh

## Start DBs:

- Docker image run:
  CMD: docker compose up -d

## Conformation is Images are runnning or not:

- CMD: docker container ls

## Start Banking Backend:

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