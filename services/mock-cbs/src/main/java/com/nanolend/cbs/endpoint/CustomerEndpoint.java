package com.nanolend.cbs.endpoint;

import com.nanolend.cbs.data.CustomerDataStore;
import com.nanolend.cbs.schema.customer.GetCustomerDetailsRequest;
import com.nanolend.cbs.schema.customer.GetCustomerDetailsResponse;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.springframework.ws.soap.server.endpoint.annotation.SoapFault;
import org.springframework.ws.soap.server.endpoint.annotation.FaultCode;

@Endpoint
public class CustomerEndpoint {

    private static final String NAMESPACE_URI = "http://nanolend.com/cbs/customer";

    private final CustomerDataStore dataStore;

    public CustomerEndpoint(CustomerDataStore dataStore) {
        this.dataStore = dataStore;
    }

    @PayloadRoot(namespace = NAMESPACE_URI, localPart = "GetCustomerDetailsRequest")
    @ResponsePayload
    public GetCustomerDetailsResponse getCustomerDetails(@RequestPayload GetCustomerDetailsRequest request) {
        String customerNumber = request.getCustomerNumber();

        if (customerNumber == null || customerNumber.isBlank()) {
            throw new CustomerNotFoundException("Customer number must not be empty");
        }

        CustomerDataStore.CustomerData data = dataStore.getCustomer(customerNumber);
        if (data == null) {
            throw new CustomerNotFoundException("Customer not found: " + customerNumber);
        }

        GetCustomerDetailsResponse response = new GetCustomerDetailsResponse();
        response.setFullName(data.fullName());
        response.setEmail(data.email());
        response.setPhoneNumber(data.phoneNumber());
        response.setNationalId(data.nationalId());
        response.setDateOfBirth(data.dateOfBirth());
        response.setAddress(data.address());
        response.setActive(data.active());

        return response;
    }

    @SoapFault(faultCode = FaultCode.CLIENT)
    public static class CustomerNotFoundException extends RuntimeException {
        public CustomerNotFoundException(String message) {
            super(message);
        }
    }
}
