#!/bin/bash

# Complete Banking System Startup Script
# Starts Card Network, HDFC Bank, and SBI Bank in sequence

echo "🏛️  Starting Complete Banking System Demo"
echo "=========================================="
echo ""

# Get the script directory
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"

# Start Card Network first (required by banks)
echo "1️⃣  Starting Card Network..."
cd "$SCRIPT_DIR/card-network"
docker-compose up -d
echo "   ✅ Card Network infrastructure started"
echo "   📍 HTTP: localhost:8086 | gRPC: localhost:9096"
echo ""

# Wait for Card Network to be fully ready
sleep 15

# Start HDFC Bank
echo "2️⃣  Starting HDFC Bank..."
cd "$SCRIPT_DIR/gateway"
docker-compose -f docker-compose-hdfc.yml up -d
echo "   ✅ HDFC Bank infrastructure started"
echo "   📍 HTTP: localhost:8081 | gRPC: localhost:9091"
echo ""

# Start SBI Bank
echo "3️⃣  Starting SBI Bank..."
docker-compose -f docker-compose-sbi.yml up -d
echo "   ✅ SBI Bank infrastructure started"
echo "   📍 HTTP: localhost:8082 | gRPC: localhost:9093"
echo ""

echo "=========================================="
echo "🎉 All Infrastructure Started Successfully!"
echo ""
echo "📋 Summary:"
echo "   Card Network: HTTP=8086, gRPC=9096, MySQL=3306, Redis=6306"
echo "   HDFC Bank:    HTTP=8081, gRPC=9091, MySQL=3301, Redis=6301"
echo "   SBI Bank:     HTTP=8082, gRPC=9093, MySQL=3302, Redis=6302"
echo ""
echo "🚀 To start the applications:"
echo "   Terminal 1: cd gateway && mvn spring-boot:run -Dspring-boot.run.profiles=hdfc"
echo "   Terminal 2: cd gateway && mvn spring-boot:run -Dspring-boot.run.profiles=sbi"
echo "   Terminal 3: cd card-network && mvn spring-boot:run"
echo ""
echo "🛑 To stop all services:"
echo "   Run: ./stop-all.sh"
