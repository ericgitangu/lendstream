package com.nanolend.cbs.schema.transaction;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.ArrayList;
import java.util.List;

@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "", propOrder = {"transactions"})
@XmlRootElement(name = "GetTransactionsResponse", namespace = "http://nanolend.com/cbs/transaction")
public class GetTransactionsResponse {

    @XmlElement(namespace = "http://nanolend.com/cbs/transaction")
    private List<TransactionRecord> transactions;

    public List<TransactionRecord> getTransactions() {
        if (transactions == null) {
            transactions = new ArrayList<>();
        }
        return transactions;
    }

    public void setTransactions(List<TransactionRecord> transactions) {
        this.transactions = transactions;
    }
}
