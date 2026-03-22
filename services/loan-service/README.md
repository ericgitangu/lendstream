# Loan Service

Core lending API — loan applications, repayments, top-ups, customer onboarding.

## Stack
Java 21, Spring Boot 3.3, Spring Data JPA, Flyway, Resilience4j

## Key Design Choices
- **Transactional outbox** — loan state changes and events written atomically. No dual-write.
- **SOAP/WSDL** — JAXB-generated client for CBS KYC verification (real-world banking integration pattern)
- **Circuit breaker** — Resilience4j wraps scoring-engine calls; fallback queues to Kafka `scoring-fallback` topic
- **Interest rate tiers** — score-based: 750+ → 8%, 650-750 → 12%, 500-650 → 18%, 300-500 → 25%

## API
Full OpenAPI spec at `/swagger-ui/index.html` when running.

## Build
```
mvn clean package -DskipTests
```
