#!/bin/bash

# Function to kill background processes on exit
cleanup() {
    echo "Stopping all services..."
    kill $(jobs -p) 2>/dev/null
    wait
}
trap cleanup EXIT

echo "Starting Banking System Demo..."

# 1. Start Card Network
echo "Starting Card Network..."
java -jar card-network.jar > card-network.log 2>&1 &
PID_CN=$!
echo "Card Network started (PID: $PID_CN)"
sleep 10

# 2. Start HDFC Gateway
echo "Starting HDFC Gateway..."
java -jar gateway.jar --spring.profiles.active=hdfc > gateway-hdfc.log 2>&1 &
PID_HDFC=$!
echo "HDFC Gateway started (PID: $PID_HDFC)"
sleep 10

# 3. Start SBI Gateway
echo "Starting SBI Gateway..."
java -jar gateway.jar --spring.profiles.active=sbi > gateway-sbi.log 2>&1 &
PID_SBI=$!
echo "SBI Gateway started (PID: $PID_SBI)"
sleep 10

# 4. Start Frontend
echo "Starting Frontend (Port 8089)..."
if [ -f "jetty-runner.jar" ]; then
    java -jar jetty-runner.jar --port 8089 bsync-atm.war > frontend.log 2>&1 &
    PID_FE=$!
    echo "Frontend started (PID: $PID_FE)"
else
    echo "ERROR: jetty-runner.jar not found. Cannot start frontend."
fi

# 5. Wait
echo "--------------------------------------------------"
echo "Services are running."
echo "HDFC: http://localhost:8081"
echo "SBI:  http://localhost:8082"
echo "Frontend: http://localhost:8089"
echo "Check *.log files for output."
echo "Press Ctrl+C to stop."
echo "--------------------------------------------------"

# Wait forever
wait
