package com.nanolend.cbs.endpoint;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.ws.test.server.MockWebServiceClient;
import org.springframework.xml.transform.StringSource;

import static org.springframework.ws.test.server.RequestCreators.withPayload;
import static org.springframework.ws.test.server.ResponseMatchers.*;

@SpringBootTest
class TransactionEndpointTest {

    @Autowired
    private ApplicationContext applicationContext;

    private MockWebServiceClient mockClient;

    @BeforeEach
    void setUp() {
        mockClient = MockWebServiceClient.createClient(applicationContext);
    }

    @Test
    void getTransactions_validCustomer_returnsData() {
        StringSource request = new StringSource(
                """
                <GetTransactionsRequest xmlns="http://nanolend.com/cbs/transaction">
                    <customerNumber>KE001</customerNumber>
                </GetTransactionsRequest>
                """
        );

        mockClient.sendRequest(withPayload(request))
                .andExpect(noFault());
    }

    @Test
    void getTransactions_invalidCustomer_returnsSoapFault() {
        StringSource request = new StringSource(
                """
                <GetTransactionsRequest xmlns="http://nanolend.com/cbs/transaction">
                    <customerNumber>INVALID</customerNumber>
                </GetTransactionsRequest>
                """
        );

        mockClient.sendRequest(withPayload(request))
                .andExpect(clientOrSenderFault());
    }
}
