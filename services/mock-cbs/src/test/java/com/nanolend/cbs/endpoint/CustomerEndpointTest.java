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
class CustomerEndpointTest {

    @Autowired
    private ApplicationContext applicationContext;

    private MockWebServiceClient mockClient;

    @BeforeEach
    void setUp() {
        mockClient = MockWebServiceClient.createClient(applicationContext);
    }

    @Test
    void getCustomerDetails_validCustomer_returnsData() {
        StringSource request = new StringSource(
                """
                <GetCustomerDetailsRequest xmlns="http://nanolend.com/cbs/customer">
                    <customerNumber>KE001</customerNumber>
                </GetCustomerDetailsRequest>
                """
        );

        mockClient.sendRequest(withPayload(request))
                .andExpect(noFault())
                .andExpect(payload(new StringSource(
                        """
                        <GetCustomerDetailsResponse xmlns="http://nanolend.com/cbs/customer">
                            <fullName>Wanjiku Kamau</fullName>
                            <email>wanjiku.kamau@email.co.ke</email>
                            <phoneNumber>+254700000001</phoneNumber>
                            <nationalId>29384756</nationalId>
                            <dateOfBirth>1990-03-15</dateOfBirth>
                            <address>45 Kenyatta Avenue, Nairobi</address>
                            <isActive>true</isActive>
                        </GetCustomerDetailsResponse>
                        """
                )));
    }

    @Test
    void getCustomerDetails_invalidCustomer_returnsSoapFault() {
        StringSource request = new StringSource(
                """
                <GetCustomerDetailsRequest xmlns="http://nanolend.com/cbs/customer">
                    <customerNumber>INVALID</customerNumber>
                </GetCustomerDetailsRequest>
                """
        );

        mockClient.sendRequest(withPayload(request))
                .andExpect(clientOrSenderFault());
    }

    @Test
    void getCustomerDetails_anotherValidCustomer_returnsCorrectData() {
        StringSource request = new StringSource(
                """
                <GetCustomerDetailsRequest xmlns="http://nanolend.com/cbs/customer">
                    <customerNumber>KE005</customerNumber>
                </GetCustomerDetailsRequest>
                """
        );

        mockClient.sendRequest(withPayload(request))
                .andExpect(noFault())
                .andExpect(payload(new StringSource(
                        """
                        <GetCustomerDetailsResponse xmlns="http://nanolend.com/cbs/customer">
                            <fullName>Nafula Wekesa</fullName>
                            <email>nafula.wekesa@email.co.ke</email>
                            <phoneNumber>+254700000005</phoneNumber>
                            <nationalId>42196837</nationalId>
                            <dateOfBirth>1995-06-12</dateOfBirth>
                            <address>56 Mumias Road, Kakamega</address>
                            <isActive>true</isActive>
                        </GetCustomerDetailsResponse>
                        """
                )));
    }
}
