
#!/bin/bash
set -e

echo "=================================================="
echo "      Banking System - Client Demo Builder"
echo "=================================================="

# 1. Build Dependencies
echo "[1/9] Building HSM Module..."
mvn clean install -f hsm-module/pom.xml -DskipTests

echo "[2/9] Building Proto Definitions..."
# Note: Using 'install' without 'clean' to avoid protobuf plugin file locking issues on some systems
mvn install -f proto-definitions/pom.xml -DskipTests

echo "[3/9] Building Async Mail Module..."
mvn clean install -f async-mail-module/pom.xml -DskipTests

echo "[4/9] Building OTP Module..."
mvn clean install -f otp-module/pom.xml -DskipTests

echo "[5/9] Building Doc Reporting Module..."
mvn clean install -f doc-reporting-module/pom.xml -DskipTests

echo "[6/9] Building Validator Suite..."
mvn clean install -f validatorsuite/pom.xml -DskipTests

# 2. Build Services
echo "[7/9] Building Gateway Service..."
mvn clean package -f gateway/pom.xml -DskipTests

echo "[8/9] Building Card Network Service..."
mvn clean package -f card-network/pom.xml -DskipTests

echo "[9/9] Building Frontend WebApp..."
mvn clean package -f bsync-atm-frontend/pom.xml -DskipTests

# 3. Assemble Demo Package
echo "--------------------------------------------------"
echo "Assembling 'client_demo' package..."
rm -rf client_demo
mkdir -p client_demo

# Copy Jars/Wars
cp gateway/target/gateway-0.0.1-SNAPSHOT-exec.jar client_demo/gateway.jar
cp card-network/target/card-network-0.0.1-SNAPSHOT.jar client_demo/card-network.jar
cp bsync-atm-frontend/target/bsync-atm-1.0.0.war client_demo/bsync-atm.war

# Download Jetty Runner
echo "Downloading Jetty Runner..."
curl -L -o client_demo/jetty-runner.jar https://repo1.maven.org/maven2/org/eclipse/jetty/jetty-runner/9.4.56.v20240826/jetty-runner-9.4.56.v20240826.jar

# Create Runner Script
cat << 'EOF' > client_demo/start_demo.sh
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
EOF

chmod +x client_demo/start_demo.sh

# Create README
cat << 'EOF' > client_demo/README.txt
Banking System Demo Package
===========================

Contents:
- gateway.jar
- card-network.jar
- bsync-atm.war
- jetty-runner.jar
- start_demo.sh

Instructions:
1. Ensure Database (MySQL) and Redis are running.
2. Run ./start_demo.sh
3. Open http://localhost:8089 for the frontend.

URLs:
- HDFC Gateway: http://localhost:8081
- SBI Gateway: http://localhost:8082
- Frontend: http://localhost:8089
EOF

echo "=================================================="
echo "Done! Demo package created in 'client_demo/'"
echo "=================================================="
