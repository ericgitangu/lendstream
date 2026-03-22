package com.nanolend.cbs.endpoint;

import com.nanolend.cbs.data.CustomerDataStore;
import com.nanolend.cbs.schema.transaction.GetTransactionsRequest;
import com.nanolend.cbs.schema.transaction.GetTransactionsResponse;
import com.nanolend.cbs.schema.transaction.TransactionRecord;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.springframework.ws.soap.server.endpoint.annotation.SoapFault;
import org.springframework.ws.soap.server.endpoint.annotation.FaultCode;

import java.util.List;

@Endpoint
public class TransactionEndpoint {

    private static final String NAMESPACE_URI = "http://nanolend.com/cbs/transaction";

    private final CustomerDataStore dataStore;

    public TransactionEndpoint(CustomerDataStore dataStore) {
        this.dataStore = dataStore;
    }

    @PayloadRoot(namespace = NAMESPACE_URI, localPart = "GetTransactionsRequest")
    @ResponsePayload
    public GetTransactionsResponse getTransactions(@RequestPayload GetTransactionsRequest request) {
        String customerNumber = request.getCustomerNumber();

        if (customerNumber == null || customerNumber.isBlank()) {
            throw new CustomerNotFoundException("Customer number must not be empty");
        }

        if (!dataStore.customerExists(customerNumber)) {
            throw new CustomerNotFoundException("Customer not found: " + customerNumber);
        }

        List<CustomerDataStore.TransactionData> data = dataStore.getTransactions(customerNumber);

        GetTransactionsResponse response = new GetTransactionsResponse();
        for (CustomerDataStore.TransactionData td : data) {
            TransactionRecord record = new TransactionRecord();
            record.setAccountNumber(td.accountNumber());
            record.setMonthlyBalance(td.monthlyBalance());
            record.setCreditTransactionsAmount(td.creditTransactionsAmount());
            record.setDebitTransactionsAmount(td.debitTransactionsAmount());
            record.setAtmTransactionsNumber(td.atmTransactionsNumber());
            record.setBouncedChequesDebitNumber(td.bouncedChequesDebitNumber());
            record.setAlternativeChannelTransactions(td.alternativeChannelTransactions());
            response.getTransactions().add(record);
        }

        return response;
    }

    @SoapFault(faultCode = FaultCode.CLIENT)
    public static class CustomerNotFoundException extends RuntimeException {
        public CustomerNotFoundException(String message) {
            super(message);
        }
    }
}
