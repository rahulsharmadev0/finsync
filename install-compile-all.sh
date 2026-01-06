#!/bin/bash
set -e

echo "=========================================="
echo " 🚀 STARTING FULL BUILD PROCESS"
echo "=========================================="

build_module() {
    echo "------------------------------------------"
    echo " BUILDING $1..."
    echo "------------------------------------------"
    cd "$1"
    mvn clean install -DskipTests -Dprotoc.skip.cleanup=true
    cd ..
}


# 1. Core Dependencies (Order matters)
build_module "proto-definitions" 
build_module "hsm-module"
build_module "async-mail-module"
build_module "otp-module"
build_module "doc-reporting-module"

# 2. Services (gateway MUST be built before card-network)
build_module "gateway"
build_module "card-network"

# 3. Frontend
build_module "bsync-atm-frontend"

echo "=========================================="
echo " 🎉 ALL PROJECTS BUILT SUCCESSFULLY!"
echo "=========================================="
