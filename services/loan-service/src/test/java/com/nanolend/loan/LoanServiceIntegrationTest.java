package com.nanolend.loan;

import com.nanolend.loan.client.ScoringClient;
import com.nanolend.loan.dto.CreateLoanRequest;
import com.nanolend.loan.dto.LoanDTO;
import com.nanolend.loan.dto.ScoreInitiateResponse;
import com.nanolend.loan.dto.ScoreResponse;
import com.nanolend.loan.entity.Customer;
import com.nanolend.loan.entity.LoanStatus;
import com.nanolend.loan.repository.CustomerRepository;
import com.nanolend.loan.repository.LoanRepository;
import com.nanolend.loan.service.LoanService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.bean.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class LoanServiceIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(DockerImageName.parse("postgres:16-alpine"))
            .withDatabaseName("loan_db")
            .withUsername("postgres")
            .withPassword("postgres");

    @Container
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.0"));

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @Autowired
    private LoanService loanService;

    @Autowired
    private LoanRepository loanRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @MockBean
    private ScoringClient scoringClient;

    private Customer testCustomer;

    @BeforeEach
    void setUp() {
        // The Flyway migration seeds customers, but we create a dedicated test customer
        // to avoid conflicts with seeded data
        testCustomer = customerRepository.findById("KE001").orElseGet(() -> {
            Customer c = Customer.builder()
                    .customerNumber("KE001")
                    .fullName("Wanjiku Kamau")
                    .email("wanjiku@email.com")
                    .phoneNumber("+254700000001")
                    .nationalId("12345678")
                    .isActive(true)
                    .isSubscribed(true)
                    .createdAt(Instant.now())
                    .build();
            return customerRepository.save(c);
        });
    }

    @Test
    @DisplayName("Full loan lifecycle: create -> scoring -> approval")
    void fullLoanLifecycle() {
        // Clear any active loans for this customer from seed data
        loanRepository.findByCustomerNumber("KE001").stream()
                .filter(l -> l.getStatus() == LoanStatus.APPLIED ||
                             l.getStatus() == LoanStatus.SCORING ||
                             l.getStatus() == LoanStatus.PROCESSING)
                .forEach(l -> {
                    l.setStatus(LoanStatus.CANCELLED);
                    loanRepository.save(l);
                });

        when(scoringClient.initiateScore(anyString()))
                .thenReturn(ScoreInitiateResponse.builder()
                        .token("integration-tok-001")
                        .status("COMPLETED")
                        .build());

        when(scoringClient.queryScore("integration-tok-001"))
                .thenReturn(ScoreResponse.builder()
                        .score(700)
                        .limitAmount(BigDecimal.valueOf(20000))
                        .exclusion(false)
                        .build());

        CreateLoanRequest request = CreateLoanRequest.builder()
                .customerNumber("KE001")
                .amount(BigDecimal.valueOf(8000))
                .build();

        LoanDTO loan = loanService.createLoan(request);

        assertThat(loan).isNotNull();
        assertThat(loan.getId()).isNotNull();
        assertThat(loan.getCustomerNumber()).isEqualTo("KE001");
        assertThat(loan.getRequestedAmount()).isEqualByComparingTo(BigDecimal.valueOf(8000));
        assertThat(loan.getStatus()).isEqualTo(LoanStatus.APPROVED);
        assertThat(loan.getScore()).isEqualTo(700);
        assertThat(loan.getInterestRate()).isEqualTo(12.0);
        assertThat(loan.getApprovedAmount()).isEqualByComparingTo(BigDecimal.valueOf(8000));

        // Verify persisted in DB
        LoanDTO fetched = loanService.getLoan(loan.getId());
        assertThat(fetched.getStatus()).isEqualTo(LoanStatus.APPROVED);

        // Update status to COMPLETED
        LoanDTO completed = loanService.updateLoanStatus(loan.getId(), LoanStatus.COMPLETED);
        assertThat(completed.getStatus()).isEqualTo(LoanStatus.COMPLETED);
        assertThat(completed.getCompletedAt()).isNotNull();
    }

    @Test
    @DisplayName("Loan rejection with low score persists in DB")
    void loanRejection_persistsInDb() {
        // Clear active loans
        loanRepository.findByCustomerNumber("KE001").stream()
                .filter(l -> l.getStatus() == LoanStatus.APPLIED ||
                             l.getStatus() == LoanStatus.SCORING ||
                             l.getStatus() == LoanStatus.PROCESSING)
                .forEach(l -> {
                    l.setStatus(LoanStatus.CANCELLED);
                    loanRepository.save(l);
                });

        when(scoringClient.initiateScore(anyString()))
                .thenReturn(ScoreInitiateResponse.builder()
                        .token("integration-tok-002")
                        .status("COMPLETED")
                        .build());

        when(scoringClient.queryScore("integration-tok-002"))
                .thenReturn(ScoreResponse.builder()
                        .score(150)
                        .exclusion(false)
                        .build());

        CreateLoanRequest request = CreateLoanRequest.builder()
                .customerNumber("KE001")
                .amount(BigDecimal.valueOf(3000))
                .build();

        LoanDTO loan = loanService.createLoan(request);

        assertThat(loan.getStatus()).isEqualTo(LoanStatus.REJECTED);
        assertThat(loan.getScore()).isEqualTo(150);
        assertThat(loan.getApprovedAmount()).isNull();

        // Verify persisted
        LoanDTO fetched = loanService.getLoan(loan.getId());
        assertThat(fetched.getStatus()).isEqualTo(LoanStatus.REJECTED);
    }

    @Test
    @DisplayName("Get loans by customer returns seeded and created loans")
    void getLoansByCustomer() {
        var loans = loanService.getLoansByCustomer("KE001");
        assertThat(loans).isNotEmpty();
        assertThat(loans).allMatch(l -> l.getCustomerNumber().equals("KE001"));
    }
}
