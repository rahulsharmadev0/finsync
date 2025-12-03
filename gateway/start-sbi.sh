#!/bin/bash

# Start SBI Bank Infrastructure and Application
# This script starts MySQL and Redis for SBI Bank, then runs the gateway application

echo "🏦 Starting SBI Bank Infrastructure..."

# Start docker containers for SBI
docker-compose -f docker-compose-sbi.yml up -d

echo "⏳ Waiting for SBI infrastructure to be ready..."
sleep 10

echo "🚀 Starting SBI Bank Gateway Application..."
echo "   HTTP Server: http://localhost:8082"
echo "   gRPC Server: localhost:9092"
echo "   MySQL: localhost:3302"
echo "   Redis: localhost:6302"
echo ""

# Start the Spring Boot application with SBI profile
mvn spring-boot:run -Dspring-boot.run.profiles=sbi
