package logic.dto;

/**
 * DTOs for Session Management
 */
public class SessionEndDto {
    
    /**
     * Request DTO for ending session
     */
    public static class SessionEndRequest {
        private String sessionToken;
        private String atmId;
        
        public SessionEndRequest() {}
        
        public SessionEndRequest(String sessionToken, String atmId) {
            this.sessionToken = sessionToken;
            this.atmId = atmId;
        }
        
        // Getters and Setters
        public String getSessionToken() { return sessionToken; }
        public void setSessionToken(String sessionToken) { this.sessionToken = sessionToken; }
        
        public String getAtmId() { return atmId; }
        public void setAtmId(String atmId) { this.atmId = atmId; }
    }
    
    /**
     * Response DTO for session end
     */
    public static class SessionEndResponse {
        private String status;
        private String message;
        
        public SessionEndResponse() {}
        
        // Getters and Setters
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
    }
}
