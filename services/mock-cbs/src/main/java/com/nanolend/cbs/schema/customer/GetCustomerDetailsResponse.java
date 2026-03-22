package com.nanolend.cbs.schema.customer;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;

@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "", propOrder = {
        "fullName", "email", "phoneNumber", "nationalId",
        "dateOfBirth", "address", "isActive"
})
@XmlRootElement(name = "GetCustomerDetailsResponse", namespace = "http://nanolend.com/cbs/customer")
public class GetCustomerDetailsResponse {

    @XmlElement(required = true, namespace = "http://nanolend.com/cbs/customer")
    private String fullName;

    @XmlElement(required = true, namespace = "http://nanolend.com/cbs/customer")
    private String email;

    @XmlElement(required = true, namespace = "http://nanolend.com/cbs/customer")
    private String phoneNumber;

    @XmlElement(required = true, namespace = "http://nanolend.com/cbs/customer")
    private String nationalId;

    @XmlElement(required = true, namespace = "http://nanolend.com/cbs/customer")
    private String dateOfBirth;

    @XmlElement(required = true, namespace = "http://nanolend.com/cbs/customer")
    private String address;

    @XmlElement(namespace = "http://nanolend.com/cbs/customer")
    private boolean isActive;

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public String getNationalId() {
        return nationalId;
    }

    public void setNationalId(String nationalId) {
        this.nationalId = nationalId;
    }

    public String getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(String dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        isActive = active;
    }
}
