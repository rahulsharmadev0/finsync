package logic.dto;

/**
 * DTOs for ATM Authentication Initialization
 */
public class AuthInitDto {
    
    /**
     * Request DTO for card validation
     */
    public static class AuthInitRequest {
        private String atmId;
        private String cardNumber;
        private String expiry;
        private String cvv;
        
        public AuthInitRequest() {}
        
        public AuthInitRequest(String atmId, String cardNumber, String expiry, String cvv) {
            this.atmId = atmId;
            this.cardNumber = cardNumber;
            this.expiry = expiry;
            this.cvv = cvv;
        }
        
        // Getters and Setters
        public String getAtmId() { return atmId; }
        public void setAtmId(String atmId) { this.atmId = atmId; }
        
        public String getCardNumber() { return cardNumber; }
        public void setCardNumber(String cardNumber) { this.cardNumber = cardNumber; }
        
        public String getExpiry() { return expiry; }
        public void setExpiry(String expiry) { this.expiry = expiry; }
        
        public String getCvv() { return cvv; }
        public void setCvv(String cvv) { this.cvv = cvv; }
    }
    
    /**
     * Response DTO for card validation
     */
    public static class AuthInitResponse {
        private String cardHolderName;
        private String accountType;
        private String accountNumber;
        private String cardNumber; // Masked
        private String expiryDate;
        private String cardStatus;
        private String cardType;
        private String status;
        
        public AuthInitResponse() {}
        
        // Getters and Setters
        public String getCardHolderName() { return cardHolderName; }
        public void setCardHolderName(String cardHolderName) { this.cardHolderName = cardHolderName; }
        
        public String getAccountType() { return accountType; }
        public void setAccountType(String accountType) { this.accountType = accountType; }
        
        public String getAccountNumber() { return accountNumber; }
        public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }
        
        public String getCardNumber() { return cardNumber; }
        public void setCardNumber(String cardNumber) { this.cardNumber = cardNumber; }
        
        public String getExpiryDate() { return expiryDate; }
        public void setExpiryDate(String expiryDate) { this.expiryDate = expiryDate; }
        
        public String getCardStatus() { return cardStatus; }
        public void setCardStatus(String cardStatus) { this.cardStatus = cardStatus; }
        
        public String getCardType() { return cardType; }
        public void setCardType(String cardType) { this.cardType = cardType; }
        
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
    }
}
