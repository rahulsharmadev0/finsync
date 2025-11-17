package com.finsync.bankingsystem.gateway.validation;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.rahulsharmadev.validatorsuite.core.ValidationResult;
import com.rahulsharmadev.validatorsuite.core.Validator;

public class BankingValidation {

        public static Validator<String> emailValidator = value -> ValidationResult.of(
                        value != null && value.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$"),
                        "email", "INVALID_FORMAT", "Invalid email format");

        public static Validator<String> phoneNumberValidator = value -> ValidationResult.of(
                        value != null && value.matches("^\\+?[1-9]\\d{1,14}$"),
                        "phoneNumber", "INVALID_FORMAT", "Invalid phone number format");

        public static Validator<String> ifscCodeValidator = value -> ValidationResult.of(
                        value != null && value.matches("^[A-Z]{4}0[A-Z0-9]{6}$"),
                        "ifscCode", "INVALID_FORMAT", "Invalid IFSC code format");

        public static Validator<String> geoCoordinatesValidator = value -> ValidationResult.of(
                        value != null && value.matches(
                                        "^[-+]?([1-8]?\\d(\\.\\d+)?|90(\\.0+)?),\\s*[-+]?((1[0-7]\\d(\\.\\d+)?|180(\\.0+)?|[1-9]?\\d(\\.\\d+)?)$"),
                        "geoCoordinates", "INVALID_FORMAT", "Invalid geo-coordinates format");

        public static Validator<String> accountNumberValidator = value -> ValidationResult.of(
                        value != null && value.matches("^\\d{10,18}$"),
                        "accountNumber", "INVALID_FORMAT", "Account number must be 10-18 digits");

        public static Validator<String> cardNumberValidator = value -> ValidationResult.of(
                        value != null && value.matches("^\\d{16}$"),
                        "cardNumber", "INVALID_FORMAT", "Card number must be 16 digits");

        public static Validator<String> notEmptyValidator = value -> ValidationResult.of(
                        value != null && !value.trim().isEmpty(),
                        "field", "REQUIRED", "Field is required");

        public static Validator<String> nameValidator = value -> ValidationResult.of(
                        value != null && !value.trim().isEmpty() && value.length() >= 2,
                        "name", "INVALID_NAME", "Name must be at least 2 characters");

        public static Validator<BigDecimal> positiveAmountValidator = value -> ValidationResult.of(
                        value != null && value.compareTo(BigDecimal.ZERO) > 0,
                        "amount", "INVALID_AMOUNT", "Amount must be positive");

        public static Validator<LocalDate> ageValidator = value -> {
                if (value == null) {
                        return ValidationResult.of(false, "dateOfBirth", "REQUIRED", "Date of birth is required");
                }
                LocalDate eighteenYearsAgo = LocalDate.now().minusYears(18);
                return ValidationResult.of(
                                value.isBefore(eighteenYearsAgo) || value.isEqual(eighteenYearsAgo),
                                "dateOfBirth", "AGE_RESTRICTION", "Must be at least 18 years old");
        };

        public static Validator<Double> rangeValidator(Double min, Double max) {
                return value -> ValidationResult.of(
                                value != null && value >= min && value <= max,
                                "amount", "OUT_OF_RANGE", "Amount must be between " + min + " and " + max);
        }

}
