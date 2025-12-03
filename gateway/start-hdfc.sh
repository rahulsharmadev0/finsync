#!/bin/bash

# Start HDFC Bank Infrastructure and Application
# This script starts MySQL and Redis for HDFC Bank, then runs the gateway application

echo "🏦 Starting HDFC Bank Infrastructure..."

# Start docker containers for HDFC
docker-compose -f docker-compose-hdfc.yml up -d

echo "⏳ Waiting for HDFC infrastructure to be ready..."
sleep 10

echo "🚀 Starting HDFC Bank Gateway Application..."
echo "   HTTP Server: http://localhost:8081"
echo "   gRPC Server: localhost:9091"
echo "   MySQL: localhost:3301"
echo "   Redis: localhost:6301"
echo ""

# Start the Spring Boot application with HDFC profile
mvn spring-boot:run -Dspring-boot.run.profiles=hdfc
