package com.finsync.bankingsystem.gateway.domain.utils;

import com.finsync.bankingsystem.gateway.domain.model.Account;
import com.finsync.bankingsystem.gateway.domain.model.Atm;
import com.finsync.bankingsystem.gateway.domain.model.Card;
import com.finsync.bankingsystem.gateway.domain.model.Customer;
import com.finsync.bankingsystem.gateway.domain.model.Transaction;
import com.finsync.bankingsystem.gateway.domain.model.User;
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

}
