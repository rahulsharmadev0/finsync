#!/bin/bash

# Card Transactions - Pagination & Filtering Test Script
# This script tests the new pagination and filtering features

BASE_URL="http://localhost:8080"
CARD_ID="CARD-001"

echo "======================================"
echo "Card Transactions API Testing"
echo "======================================"
echo ""

# Colors for output
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Test counter
PASS=0
FAIL=0

# Function to test endpoint
test_endpoint() {
    local name=$1
    local url=$2
    local expected_status=${3:-200}
    
    echo -n "Testing: $name... "
    
    response=$(curl -s -w "\n%{http_code}" "$url")
    http_code=$(echo "$response" | tail -n1)
    body=$(echo "$response" | head -n-1)
    
    if [ "$http_code" -eq "$expected_status" ]; then
        echo -e "${GREEN}PASS${NC} (HTTP $http_code)"
        PASS=$((PASS + 1))
        
        # Show summary of data returned
        if [ "$http_code" -eq 200 ]; then
            count=$(echo "$body" | jq -r '.data | length' 2>/dev/null)
            total=$(echo "$body" | jq -r '.metadata.totalRecords // "N/A"' 2>/dev/null)
            echo "  → Returned $count transactions (Total: $total)"
        fi
    else
        echo -e "${RED}FAIL${NC} (Expected $expected_status, got $http_code)"
        FAIL=$((FAIL + 1))
        echo "  Response: $body" | head -c 200
        echo ""
    fi
    echo ""
}

echo "1. Testing Simple Endpoint (Backward Compatibility)"
echo "------------------------------------------------"
test_endpoint "Get all transactions (simple)" \
    "$BASE_URL/api/cards/$CARD_ID/transactions"

echo ""
echo "2. Testing Pagination"
echo "------------------------------------------------"
test_endpoint "Page 0, size 10" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?page=0&size=10"

test_endpoint "Page 1, size 10" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?page=1&size=10"

test_endpoint "Large page size (100)" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?page=0&size=100"

echo ""
echo "3. Testing Filters - Transaction Type"
echo "------------------------------------------------"
test_endpoint "Filter by WITHDRAWAL" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?transactionType=WITHDRAWAL"

test_endpoint "Filter by DEPOSIT" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?transactionType=DEPOSIT"

test_endpoint "Filter by TRANSFER" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?transactionType=TRANSFER"

echo ""
echo "4. Testing Filters - Transaction Status"
echo "------------------------------------------------"
test_endpoint "Filter by APPROVED" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?transactionStatus=APPROVED"

test_endpoint "Filter by DECLINED" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?transactionStatus=DECLINED"

echo ""
echo "5. Testing Filters - Channel Type"
echo "------------------------------------------------"
test_endpoint "Filter by ATM" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?channelType=ATM"

test_endpoint "Filter by UPI" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?channelType=UPI"

echo ""
echo "6. Testing Filters - Amount Range"
echo "------------------------------------------------"
test_endpoint "Min amount 1000" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?minAmount=1000"

test_endpoint "Max amount 10000" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?maxAmount=10000"

test_endpoint "Amount range 1000-10000" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?minAmount=1000&maxAmount=10000"

echo ""
echo "7. Testing Filters - Date Range"
echo "------------------------------------------------"
test_endpoint "October 2025" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?startDate=2025-10-01T00:00:00&endDate=2025-10-31T23:59:59"

echo ""
echo "8. Testing Combined Filters"
echo "------------------------------------------------"
test_endpoint "Multiple filters combined" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?transactionType=WITHDRAWAL&transactionStatus=APPROVED&channelType=ATM&minAmount=1000&page=0&size=5"

echo ""
echo "9. Testing Validation Errors"
echo "------------------------------------------------"
test_endpoint "Invalid page number (-1)" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?page=-1" \
    400

test_endpoint "Invalid page size (101)" \
    "$BASE_URL/api/cards/$CARD_ID/transactions/filter?size=101" \
    400

test_endpoint "Invalid card ID" \
    "$BASE_URL/api/cards/INVALID-CARD/transactions/filter" \
    404

echo ""
echo "======================================"
echo "Test Summary"
echo "======================================"
echo -e "${GREEN}Passed: $PASS${NC}"
echo -e "${RED}Failed: $FAIL${NC}"
echo ""

if [ $FAIL -eq 0 ]; then
    echo -e "${GREEN}✅ All tests passed!${NC}"
    exit 0
else
    echo -e "${RED}❌ Some tests failed!${NC}"
    exit 1
fi
