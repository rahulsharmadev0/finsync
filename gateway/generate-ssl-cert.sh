#!/bin/bash

# Script to generate self-signed SSL certificate for development
# For production, use certificates from a trusted CA (Let's Encrypt, DigiCert, etc.)

KEYSTORE_DIR="src/main/resources/keystore"
KEYSTORE_FILE="$KEYSTORE_DIR/banking-system.p12"
KEYSTORE_PASSWORD="changeit"
KEY_ALIAS="banking-system"
VALIDITY_DAYS=365

echo "================================================"
echo "Generating Self-Signed SSL Certificate"
echo "================================================"
echo ""
echo "⚠️  WARNING: This is for DEVELOPMENT only!"
echo "   For production, use certificates from a trusted CA"
echo ""

# Create keystore directory if it doesn't exist
mkdir -p "$KEYSTORE_DIR"

# Generate keystore with self-signed certificate
keytool -genkeypair \
  -alias "$KEY_ALIAS" \
  -keyalg RSA \
  -keysize 2048 \
  -storetype PKCS12 \
  -keystore "$KEYSTORE_FILE" \
  -validity $VALIDITY_DAYS \
  -storepass "$KEYSTORE_PASSWORD" \
  -keypass "$KEYSTORE_PASSWORD" \
  -dname "CN=localhost, OU=Development, O=FinSync Banking, L=Springfield, ST=IL, C=US" \
  -ext "SAN=DNS:localhost,IP:127.0.0.1"

if [ $? -eq 0 ]; then
    echo ""
    echo "✅ Certificate generated successfully!"
    echo ""
    echo "📁 Location: $KEYSTORE_FILE"
    echo "🔑 Password: $KEYSTORE_PASSWORD"
    echo "🏷️  Alias: $KEY_ALIAS"
    echo "📅 Validity: $VALIDITY_DAYS days"
    echo ""
    echo "Add these properties to application.properties:"
    echo ""
    echo "server.ssl.enabled=true"
    echo "server.ssl.key-store=classpath:keystore/banking-system.p12"
    echo "server.ssl.key-store-password=$KEYSTORE_PASSWORD"
    echo "server.ssl.key-store-type=PKCS12"
    echo "server.ssl.key-alias=$KEY_ALIAS"
    echo ""
    echo "⚠️  For production:"
    echo "   1. Obtain certificate from trusted CA (Let's Encrypt, etc.)"
    echo "   2. Use strong, unique passwords"
    echo "   3. Store passwords in secure vaults (AWS Secrets Manager, Azure Key Vault)"
    echo "   4. Enable HSTS, OCSP stapling"
    echo "   5. Use TLS 1.3"
    echo ""
else
    echo ""
    echo "❌ Certificate generation failed!"
    exit 1
fi
