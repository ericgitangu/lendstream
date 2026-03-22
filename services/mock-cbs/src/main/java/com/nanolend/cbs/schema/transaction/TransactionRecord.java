package com.nanolend.cbs.schema.transaction;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlType;
import java.math.BigDecimal;

@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "TransactionRecord", namespace = "http://nanolend.com/cbs/transaction", propOrder = {
        "accountNumber", "monthlyBalance", "creditTransactionsAmount",
        "debitTransactionsAmount", "atmTransactionsNumber",
        "bouncedChequesDebitNumber", "alternativeChannelTransactions"
})
public class TransactionRecord {

    @XmlElement(required = true, namespace = "http://nanolend.com/cbs/transaction")
    private String accountNumber;

    @XmlElement(required = true, namespace = "http://nanolend.com/cbs/transaction")
    private BigDecimal monthlyBalance;

    @XmlElement(required = true, namespace = "http://nanolend.com/cbs/transaction")
    private BigDecimal creditTransactionsAmount;

    @XmlElement(required = true, namespace = "http://nanolend.com/cbs/transaction")
    private BigDecimal debitTransactionsAmount;

    @XmlElement(namespace = "http://nanolend.com/cbs/transaction")
    private int atmTransactionsNumber;

    @XmlElement(namespace = "http://nanolend.com/cbs/transaction")
    private int bouncedChequesDebitNumber;

    @XmlElement(namespace = "http://nanolend.com/cbs/transaction")
    private int alternativeChannelTransactions;

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public BigDecimal getMonthlyBalance() {
        return monthlyBalance;
    }

    public void setMonthlyBalance(BigDecimal monthlyBalance) {
        this.monthlyBalance = monthlyBalance;
    }

    public BigDecimal getCreditTransactionsAmount() {
        return creditTransactionsAmount;
    }

    public void setCreditTransactionsAmount(BigDecimal creditTransactionsAmount) {
        this.creditTransactionsAmount = creditTransactionsAmount;
    }

    public BigDecimal getDebitTransactionsAmount() {
        return debitTransactionsAmount;
    }

    public void setDebitTransactionsAmount(BigDecimal debitTransactionsAmount) {
        this.debitTransactionsAmount = debitTransactionsAmount;
    }

    public int getAtmTransactionsNumber() {
        return atmTransactionsNumber;
    }

    public void setAtmTransactionsNumber(int atmTransactionsNumber) {
        this.atmTransactionsNumber = atmTransactionsNumber;
    }

    public int getBouncedChequesDebitNumber() {
        return bouncedChequesDebitNumber;
    }

    public void setBouncedChequesDebitNumber(int bouncedChequesDebitNumber) {
        this.bouncedChequesDebitNumber = bouncedChequesDebitNumber;
    }

    public int getAlternativeChannelTransactions() {
        return alternativeChannelTransactions;
    }

    public void setAlternativeChannelTransactions(int alternativeChannelTransactions) {
        this.alternativeChannelTransactions = alternativeChannelTransactions;
    }
}
