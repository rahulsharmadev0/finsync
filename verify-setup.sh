#!/bin/bash

# Verify Banking System Setup
# This script checks if all infrastructure components are running correctly

echo "🔍 Verifying Banking System Setup..."
echo "======================================"
echo ""

# Function to check if a port is listening
check_port() {
    local port=$1
    local service=$2
    if lsof -Pi :$port -sTCP:LISTEN -t >/dev/null 2>&1; then
        echo "✅ $service (port $port) - RUNNING"
        return 0
    else
        echo "❌ $service (port $port) - NOT RUNNING"
        return 1
    fi
}

# Check Docker containers
echo "📦 Docker Containers:"
echo "--------------------"
containers=(
    "card-network-mysql:Card Network MySQL"
    "card-network-redis:Card Network Redis"
    "card-network-service:Card Network Service"
    "hdfc_mysql:HDFC MySQL"
    "hdfc_redis:HDFC Redis"
    "sbi_mysql:SBI MySQL"
    "sbi_redis:SBI Redis"
)

all_containers_running=true
for container_info in "${containers[@]}"; do
    IFS=':' read -r container_name display_name <<< "$container_info"
    if docker ps --filter "name=$container_name" --filter "status=running" | grep -q "$container_name"; then
        echo "✅ $display_name"
    else
        echo "❌ $display_name - NOT RUNNING"
        all_containers_running=false
    fi
done

echo ""
echo "🌐 Port Availability:"
echo "--------------------"

# Check database ports
check_port 3306 "Card Network MySQL"
check_port 3301 "HDFC MySQL"
check_port 3302 "SBI MySQL"

echo ""

# Check Redis ports
check_port 6306 "Card Network Redis"
check_port 6301 "HDFC Redis"
check_port 6302 "SBI Redis"

echo ""

# Check application ports
check_port 8086 "Card Network HTTP"
check_port 9096 "Card Network gRPC"

app_ports_ready=true
if ! check_port 8081 "HDFC HTTP"; then
    app_ports_ready=false
fi
if ! check_port 9091 "HDFC gRPC"; then
    app_ports_ready=false
fi
if ! check_port 8082 "SBI HTTP"; then
    app_ports_ready=false
fi
if ! check_port 9092 "SBI gRPC"; then
    app_ports_ready=false
fi

echo ""
echo "======================================"

if [ "$all_containers_running" = true ]; then
    echo "✅ All infrastructure containers are running!"
else
    echo "⚠️  Some infrastructure containers are not running."
    echo "   Run: ./start-all.sh"
fi

if [ "$app_ports_ready" = false ]; then
    echo ""
    echo "⚠️  Bank applications are not running yet."
    echo ""
    echo "🚀 Start applications with:"
    echo "   Terminal 1: cd card-network && mvn spring-boot:run"
    echo "   Terminal 2: cd gateway && mvn spring-boot:run -Dspring-boot.run.profiles=hdfc"
    echo "   Terminal 3: cd gateway && mvn spring-boot:run -Dspring-boot.run.profiles=sbi"
else
    echo "✅ All applications are running and ready!"
fi

echo ""
