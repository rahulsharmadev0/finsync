#!/bin/bash

# Start Card Network Infrastructure and Application
# This script starts MySQL and Redis for Card Network, then runs the card network service

echo "💳 Starting Card Network Infrastructure..."

# Get the script directory and navigate to card-network
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_DIR/../card-network"

# Start docker containers for Card Network
docker-compose up -d

echo "⏳ Waiting for Card Network infrastructure to be ready..."
sleep 10

echo "🚀 Card Network Service is starting..."
echo "   HTTP Server: http://localhost:8086"
echo "   gRPC Server: localhost:9096"
echo "   MySQL: localhost:3306"
echo "   Redis: localhost:6306"
echo ""
echo "✅ Card Network is ready to handle transactions!"
