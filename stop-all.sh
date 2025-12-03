#!/bin/bash

# Stop All Banking System Services
# This script stops all Docker containers for the banking system

echo "🛑 Stopping Banking System Services..."
echo ""

# Get the script directory
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"

# Stop HDFC Bank
echo "Stopping HDFC Bank infrastructure..."
cd "$SCRIPT_DIR/gateway"
docker-compose -f docker-compose-hdfc.yml down
echo "   ✅ HDFC Bank stopped"

# Stop SBI Bank
echo "Stopping SBI Bank infrastructure..."
docker-compose -f docker-compose-sbi.yml down
echo "   ✅ SBI Bank stopped"

# Stop Card Network
echo "Stopping Card Network..."
cd "$SCRIPT_DIR/card-network"
docker-compose down
echo "   ✅ Card Network stopped"

echo ""
echo "🎉 All services stopped successfully!"
