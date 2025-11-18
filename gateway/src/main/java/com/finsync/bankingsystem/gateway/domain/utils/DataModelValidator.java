package com.finsync.bankingsystem.gateway.domain.utils;

import com.finsync.bankingsystem.gateway.domain.model.Account;
import com.finsync.bankingsystem.gateway.domain.model.Atm;
import com.finsync.bankingsystem.gateway.domain.model.Card;
import com.finsync.bankingsystem.gateway.domain.model.Customer;
import com.finsync.bankingsystem.gateway.domain.model.Transaction;
import com.finsync.bankingsystem.gateway.domain.model.User;
import com.finsync.bankingsystem.gateway.dto.customer.CreateCustomerRequest;
import com.finsync.bankingsystem.gateway.validation.BankingValidation;
import com.rahulsharmadev.validatorsuite.core.ValidationResult;
import com.rahulsharmadev.validatorsuite.core.ValidatorSuite;

public interface DataModelValidator {

	public static ValidationResult validateAccount(Account account) {
		return ValidatorSuite.checkAll(account)
				.onField("accountNumber", Account::getAccountNumber, BankingValidation.accountNumberValidator)
				.onField("ifscCode", Account::getIfscCode, BankingValidation.ifscCodeValidator)
				.result();
	}

	public static ValidationResult validateAtm(Atm atm) {
		return ValidatorSuite.checkAll(atm)
				.onField("geoCoordinates", Atm::getGeoCoordinates, BankingValidation.geoCoordinatesValidator)
				.onField("ifscCode", Atm::getIfscCode, BankingValidation.ifscCodeValidator)
				.result();
	}

	public static ValidationResult validateCustomer(Customer customer) {
		return ValidatorSuite.checkAll(customer)
                        .onField("email", Customer::getEmail, BankingValidation.emailValidator)
                        .onField("phone", Customer::getPhone, BankingValidation.phoneNumberValidator)
                        .onField("dateOfBirth", Customer::getDateOfBirth, BankingValidation.ageValidator)
                        .onField("firstName", Customer::getFirstName, BankingValidation.nameValidator)
                        .onField("lastName", Customer::getLastName, BankingValidation.nameValidator)
                        .onField("address", Customer::getAddress, BankingValidation.notEmptyValidator)
                        .onField("city", Customer::getCity, BankingValidation.notEmptyValidator)
                        .onField("state", Customer::getState, BankingValidation.notEmptyValidator)
                        .onField("postalCode", Customer::getPostalCode, BankingValidation.notEmptyValidator)
                        .onField("country", Customer::getCountry, BankingValidation.notEmptyValidator)
                        .onField("customerNumber", Customer::getCustomerNumber, BankingValidation.notEmptyValidator)
                        .result();
	}

	public static ValidationResult validationCreateCustomerRequest(CreateCustomerRequest request) {
		return ValidatorSuite.checkAll(request)
				.onField("email", CreateCustomerRequest::getEmail, BankingValidation.emailValidator)
				.onField("phone", CreateCustomerRequest::getPhone, BankingValidation.phoneNumberValidator)
				.onField("firstName", CreateCustomerRequest::getFirstName, BankingValidation.nameValidator)
				.onField("lastName", CreateCustomerRequest::getLastName, BankingValidation.nameValidator)
				 .onField("dateOfBirth", CreateCustomerRequest::getDateOfBirth, BankingValidation.ageValidator)
				.result();
	}

	public static ValidationResult validateCard(Card card) {
		return ValidatorSuite.checkAll(card)
				.onField("cardNumber", Card::getCardNumber, BankingValidation.cardNumberValidator)
				.result();
	}

	public static ValidationResult validateTransaction(Transaction transaction) {
		return ValidatorSuite.checkAll(transaction)
				.onField("amount", Transaction::getAmount, BankingValidation.positiveAmountValidator)
				.result();
	}

	public static ValidationResult validateUser(User user) {
		return ValidatorSuite.checkAll(user)
				.onField("email", User::getEmail, BankingValidation.emailValidator)
				.onField("username", User::getUsername, BankingValidation.nameValidator)
				.result();
	}

	// ========== ATM & Transaction DTO Validators ==========

	public static ValidationResult validateWithdrawRequest(
			com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawRequest request) {
		return ValidatorSuite.checkAll(request)
				.onField("sessionToken", com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawRequest::getSessionToken,
						BankingValidation.sessionTokenValidator)
				.onField("atmId", com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawRequest::getAtmId,
						BankingValidation.atmIdValidator)
				.onField("amount", com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawRequest::getAmount,
						BankingValidation.transactionAmountValidator)
				.onField("encryptedPin", com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawRequest::getEncryptedPin,
						BankingValidation.encryptedPinValidator)
				.result();
	}

	public static ValidationResult validateDepositRequest(
			com.finsync.bankingsystem.gateway.dto.DepositDto.DepositRequest request) {
		return ValidatorSuite.checkAll(request)
				.onField("sessionToken", com.finsync.bankingsystem.gateway.dto.DepositDto.DepositRequest::getSessionToken,
						BankingValidation.sessionTokenValidator)
				.onField("atmId", com.finsync.bankingsystem.gateway.dto.DepositDto.DepositRequest::getAtmId,
						BankingValidation.atmIdValidator)
				.onField("amount", com.finsync.bankingsystem.gateway.dto.DepositDto.DepositRequest::getAmount,
						BankingValidation.transactionAmountValidator)
				.onField("encryptedPin", com.finsync.bankingsystem.gateway.dto.DepositDto.DepositRequest::getEncryptedPin,
						BankingValidation.encryptedPinValidator)
				.result();
	}

	public static ValidationResult validateTransferRequest(
			com.finsync.bankingsystem.gateway.dto.TransferDto.TransferRequest request) {
		return ValidatorSuite.checkAll(request)
				.onField("sessionToken", com.finsync.bankingsystem.gateway.dto.TransferDto.TransferRequest::getSessionToken,
						BankingValidation.sessionTokenValidator)
				.onField("atmId", com.finsync.bankingsystem.gateway.dto.TransferDto.TransferRequest::getAtmId,
						BankingValidation.atmIdValidator)
				.onField("recipientAccountNumber", com.finsync.bankingsystem.gateway.dto.TransferDto.TransferRequest::getRecipientAccountNumber,
						BankingValidation.accountNumberValidator)
				.onField("recipientBankIfsc", com.finsync.bankingsystem.gateway.dto.TransferDto.TransferRequest::getRecipientBankIfsc,
						BankingValidation.ifscCodeValidator)
				.onField("amount", com.finsync.bankingsystem.gateway.dto.TransferDto.TransferRequest::getAmount,
						BankingValidation.transactionAmountValidator)
				.onField("encryptedPin", com.finsync.bankingsystem.gateway.dto.TransferDto.TransferRequest::getEncryptedPin,
						BankingValidation.encryptedPinValidator)
				.result();
	}

	public static ValidationResult validateAuthInitRequest(
			com.finsync.bankingsystem.gateway.dto.AuthInitDto.AuthInitRequest request) {
		return ValidatorSuite.checkAll(request)
				.onField("atmId", com.finsync.bankingsystem.gateway.dto.AuthInitDto.AuthInitRequest::getAtmId,
						BankingValidation.atmIdValidator)
				.onField("cardNumber", com.finsync.bankingsystem.gateway.dto.AuthInitDto.AuthInitRequest::getCardNumber,
						BankingValidation.cardNumberValidator)
				.onField("cvvHash", com.finsync.bankingsystem.gateway.dto.AuthInitDto.AuthInitRequest::getCvvHash,
						BankingValidation.cvvHashValidator)
				.result();
	}

	public static ValidationResult validatePinChangeRequest(
			com.finsync.bankingsystem.gateway.dto.PinChangeDto.PinChangeRequest request) {
		return ValidatorSuite.checkAll(request)
				.onField("sessionToken", com.finsync.bankingsystem.gateway.dto.PinChangeDto.PinChangeRequest::getSessionToken,
						BankingValidation.sessionTokenValidator)
				.onField("atmId", com.finsync.bankingsystem.gateway.dto.PinChangeDto.PinChangeRequest::getAtmId,
						BankingValidation.atmIdValidator)
				.onField("encryptedOldPin", com.finsync.bankingsystem.gateway.dto.PinChangeDto.PinChangeRequest::getEncryptedOldPin,
						BankingValidation.encryptedPinValidator)
				.onField("encryptedNewPin", com.finsync.bankingsystem.gateway.dto.PinChangeDto.PinChangeRequest::getEncryptedNewPin,
						BankingValidation.encryptedPinValidator)
				.result();
	}

	public static ValidationResult validateIssueCardRequest(
			com.finsync.bankingsystem.gateway.dto.card.IssueCardRequest request) {
		return ValidatorSuite.checkAll(request)
				.onField("accountId", com.finsync.bankingsystem.gateway.dto.card.IssueCardRequest::getAccountId,
						BankingValidation.notEmptyValidator)
				.result();
	}

}
