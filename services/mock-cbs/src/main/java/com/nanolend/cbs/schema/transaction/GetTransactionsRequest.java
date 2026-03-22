package com.nanolend.cbs.schema.transaction;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;

@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "", propOrder = {"customerNumber"})
@XmlRootElement(name = "GetTransactionsRequest", namespace = "http://nanolend.com/cbs/transaction")
public class GetTransactionsRequest {

    @XmlElement(required = true, namespace = "http://nanolend.com/cbs/transaction")
    private String customerNumber;

    public String getCustomerNumber() {
        return customerNumber;
    }

    public void setCustomerNumber(String customerNumber) {
        this.customerNumber = customerNumber;
    }
}
