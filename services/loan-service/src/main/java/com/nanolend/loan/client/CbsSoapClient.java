package com.nanolend.loan.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

@Slf4j
@Component
public class CbsSoapClient {

    private final String cbsUrl;

    public CbsSoapClient(@Value("${nanolend.cbs.url}") String cbsUrl) {
        this.cbsUrl = cbsUrl;
    }

    /**
     * Call the mock CBS SOAP endpoint to get customer details for KYC verification.
     * Returns a map with customer details or null if not found.
     */
    public Map<String, String> getCustomerDetails(String customerNumber) {
        log.info("Calling CBS SOAP for customer: {}", customerNumber);

        String soapRequest = buildSoapRequest(customerNumber);

        try {
            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(cbsUrl + "/ws/customer"))
                    .header("Content-Type", "text/xml; charset=utf-8")
                    .header("SOAPAction", "GetCustomerDetails")
                    .POST(HttpRequest.BodyPublishers.ofString(soapRequest))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                return parseSoapResponse(response.body());
            } else {
                log.warn("CBS SOAP call returned status: {}", response.statusCode());
                return null;
            }
        } catch (Exception e) {
            log.error("CBS SOAP call failed for customer: {}", customerNumber, e);
            return null;
        }
    }

    private String buildSoapRequest(String customerNumber) {
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/"
                              xmlns:cbs="http://nanolend.com/cbs">
                <soapenv:Header/>
                <soapenv:Body>
                    <cbs:GetCustomerDetailsRequest>
                        <cbs:CustomerNumber>%s</cbs:CustomerNumber>
                    </cbs:GetCustomerDetailsRequest>
                </soapenv:Body>
            </soapenv:Envelope>
            """.formatted(customerNumber);
    }

    private Map<String, String> parseSoapResponse(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            // Prevent XXE attacks
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);

            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new InputSource(new StringReader(xml)));

            String customerNumber = getElementText(doc, "CustomerNumber");
            String fullName = getElementText(doc, "FullName");
            String status = getElementText(doc, "Status");
            String kycStatus = getElementText(doc, "KycStatus");

            if (customerNumber == null) {
                log.warn("Customer not found in CBS response");
                return null;
            }

            return Map.of(
                    "customerNumber", customerNumber,
                    "fullName", fullName != null ? fullName : "",
                    "status", status != null ? status : "UNKNOWN",
                    "kycStatus", kycStatus != null ? kycStatus : "PENDING"
            );
        } catch (Exception e) {
            log.error("Failed to parse CBS SOAP response", e);
            return null;
        }
    }

    private String getElementText(Document doc, String tagName) {
        NodeList nodes = doc.getElementsByTagName(tagName);
        if (nodes.getLength() == 0) {
            // Try with namespace prefix
            nodes = doc.getElementsByTagNameNS("*", tagName);
        }
        if (nodes.getLength() > 0) {
            return nodes.item(0).getTextContent();
        }
        return null;
    }
}
