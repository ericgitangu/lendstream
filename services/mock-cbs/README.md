# Mock CBS

SOAP/WSDL simulator for Core Banking System KYC verification. WSDL-first contract at `/ws/customer.wsdl`.

Real-world CBS systems (Temenos T24, Finacle, Flexcube) expose SOAP APIs. This mock returns deterministic customer data for a set of test national IDs.

## Stack
Java 21, Spring Web Services, JAXB
