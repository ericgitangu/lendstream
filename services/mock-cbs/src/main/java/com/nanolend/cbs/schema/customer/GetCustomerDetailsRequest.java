package com.nanolend.cbs.schema.customer;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;

@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "", propOrder = {"customerNumber"})
@XmlRootElement(name = "GetCustomerDetailsRequest", namespace = "http://nanolend.com/cbs/customer")
public class GetCustomerDetailsRequest {

    @XmlElement(required = true, namespace = "http://nanolend.com/cbs/customer")
    private String customerNumber;

    public String getCustomerNumber() {
        return customerNumber;
    }

    public void setCustomerNumber(String customerNumber) {
        this.customerNumber = customerNumber;
    }
}
