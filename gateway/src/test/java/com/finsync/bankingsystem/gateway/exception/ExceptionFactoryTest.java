package com.finsync.bankingsystem.gateway.exception;

import com.finsync.bankingsystem.gateway.core.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.*;

class ExceptionFactoryTest {

    // Test enum implementing ApiException
    enum TestException implements ApiException {
        TEST_ERROR(HttpStatus.BAD_REQUEST, "Test error message");

        private final HttpStatus status;
        private final String message;

        TestException(HttpStatus status, String message) {
            this.status = status;
            this.message = message;
        }

        @Override
        public HttpStatus getHttpStatus() {
            return status;
        }

        @Override
        public String getMessage() {
            return message;
        }

        @Override
        public int getCode() {
            return status.value();
        }
    }

    @Test
    void testToExceptionDefaults() {
        RuntimeException ex = TestException.TEST_ERROR.toException();

        assertTrue(ex instanceof ApiException.Wrapper);
        assertEquals("Test error message", ex.getMessage());

        ApiException.Wrapper wrapper = (ApiException.Wrapper) ex;
        assertEquals(TestException.TEST_ERROR, wrapper.getApiException());
        assertEquals(HttpStatus.BAD_REQUEST, wrapper.getApiException().getHttpStatus());
    }

    @Test
    void testToExceptionWithCustomMessage() {
        RuntimeException ex = TestException.TEST_ERROR.toException("Custom detail");

        assertTrue(ex instanceof ApiException.Wrapper);
        assertEquals("Custom detail", ex.getMessage());

        ApiException.Wrapper wrapper = (ApiException.Wrapper) ex;
        assertEquals(TestException.TEST_ERROR, wrapper.getApiException());
    }

    @Test
    void testToExceptionWithCause() {
        IllegalArgumentException cause = new IllegalArgumentException("Original cause");
        RuntimeException ex = TestException.TEST_ERROR.toException("Wrapper message", cause);

        assertTrue(ex instanceof ApiException.Wrapper);
        assertEquals("Wrapper message", ex.getMessage());
        assertEquals(cause, ex.getCause());

        ApiException.Wrapper wrapper = (ApiException.Wrapper) ex;
        assertEquals(TestException.TEST_ERROR, wrapper.getApiException());
    }

    @Test
    void testWrapperStaticFactory() {
        ApiException.Wrapper wrapper = ApiException.Wrapper.of(TestException.TEST_ERROR);
        assertNotNull(wrapper);
        assertEquals(TestException.TEST_ERROR, wrapper.getApiException());
    }
}
