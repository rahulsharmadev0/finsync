package logic.dto;

/**
 * DTOs for PIN Verification
 */
public class PinVerificationDto {
    
    /**
     * Request DTO for PIN verification
     */
    public static class PinVerificationRequest {
        private String atmId;
        private String cardNumber;
        private String pin;
        
        public PinVerificationRequest() {}
        
        public PinVerificationRequest(String atmId, String cardNumber, String pin) {
            this.atmId = atmId;
            this.cardNumber = cardNumber;
            this.pin = pin;
        }
        
        // Getters and Setters
        public String getAtmId() { return atmId; }
        public void setAtmId(String atmId) { this.atmId = atmId; }
        
        public String getCardNumber() { return cardNumber; }
        public void setCardNumber(String cardNumber) { this.cardNumber = cardNumber; }
        
        public String getPin() { return pin; }
        public void setPin(String pin) { this.pin = pin; }
    }
    
    /**
     * Response DTO for PIN verification
     */
    public static class PinVerificationResponse {
        private String sessionToken;
        private String accountId;
        private String cardHolderName;
        private String status;
        private long expiresAt;
        
        public PinVerificationResponse() {}
        
        // Getters and Setters
        public String getSessionToken() { return sessionToken; }
        public void setSessionToken(String sessionToken) { this.sessionToken = sessionToken; }
        
        public String getAccountId() { return accountId; }
        public void setAccountId(String accountId) { this.accountId = accountId; }
        
        public String getCardHolderName() { return cardHolderName; }
        public void setCardHolderName(String cardHolderName) { this.cardHolderName = cardHolderName; }
        
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        
        public long getExpiresAt() { return expiresAt; }
        public void setExpiresAt(long expiresAt) { this.expiresAt = expiresAt; }
    }
}
