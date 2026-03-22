package com.nanolend.loan.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nanolend.loan.client.ScoringClient;
import com.nanolend.loan.dto.*;
import com.nanolend.loan.entity.*;
import com.nanolend.loan.exception.ActiveLoanExistsException;
import com.nanolend.loan.exception.CustomerNotSubscribedException;
import com.nanolend.loan.exception.LoanNotRepayableException;
import com.nanolend.loan.exception.LoanRejectedException;
import com.nanolend.loan.exception.TopUpNotEligibleException;
import com.nanolend.loan.repository.CustomerRepository;
import com.nanolend.loan.repository.EventOutboxRepository;
import com.nanolend.loan.repository.LoanRepaymentRepository;
import com.nanolend.loan.repository.LoanRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class LoanService {

    private static final int SCORE_THRESHOLD = 300;
    private static final int LOAN_TERM_DAYS = 30;
    private static final List<LoanStatus> ACTIVE_STATUSES = List.of(
            LoanStatus.APPLIED, LoanStatus.SCORING, LoanStatus.PROCESSING, LoanStatus.APPROVED, LoanStatus.DELINQUENT
    );
    private static final List<LoanStatus> REPAYABLE_STATUSES = List.of(
            LoanStatus.APPROVED, LoanStatus.DELINQUENT
    );

    private final LoanRepository loanRepository;
    private final LoanRepaymentRepository repaymentRepository;
    private final CustomerRepository customerRepository;
    private final EventOutboxRepository eventOutboxRepository;
    private final ScoringClient scoringClient;
    private final ObjectMapper objectMapper;

    @Transactional
    public LoanDTO createLoan(CreateLoanRequest request) {
        log.info("Creating loan for customer: {}, amount: {}", request.getCustomerNumber(), request.getAmount());

        BigDecimal amount = request.getAmount();
        if (amount.compareTo(BigDecimal.valueOf(100)) < 0 || amount.compareTo(BigDecimal.valueOf(50000)) > 0) {
            throw new IllegalArgumentException("Loan amount must be between 100 and 50000");
        }

        boolean hasActiveLoans = loanRepository.existsByCustomerNumberAndStatusIn(
                request.getCustomerNumber(), ACTIVE_STATUSES
        );
        if (hasActiveLoans) {
            throw new ActiveLoanExistsException(
                    "Customer " + request.getCustomerNumber() + " already has an active loan"
            );
        }

        Customer customer = customerRepository.findById(request.getCustomerNumber())
                .orElseThrow(() -> new EntityNotFoundException(
                        "Customer not found: " + request.getCustomerNumber()
                ));

        if (!Boolean.TRUE.equals(customer.getIsSubscribed())) {
            throw new CustomerNotSubscribedException(
                    "Customer " + request.getCustomerNumber() + " is not subscribed. Please subscribe first."
            );
        }

        Loan loan = Loan.builder()
                .customerNumber(request.getCustomerNumber())
                .requestedAmount(amount)
                .status(LoanStatus.APPLIED)
                .retryCount(0)
                .build();
        loan = loanRepository.save(loan);
        log.info("Loan created with id: {}, status: APPLIED", loan.getId());

        try {
            ScoreInitiateResponse initiateResponse = scoringClient.initiateScore(request.getCustomerNumber());

            if (initiateResponse != null && initiateResponse.getToken() != null) {
                loan.setScoringToken(initiateResponse.getToken());
                loan.setStatus(LoanStatus.SCORING);
                loan = loanRepository.save(loan);
                log.info("Loan {} moved to SCORING, token: {}", loan.getId(), initiateResponse.getToken());

                // If not a fallback token, try to query the score immediately
                if (!initiateResponse.getToken().startsWith("FALLBACK-")) {
                    ScoreResponse scoreResponse = scoringClient.queryScore(initiateResponse.getToken());
                    if (scoreResponse != null) {
                        loan = processScoreResult(loan, scoreResponse);
                    }
                    // If scoreResponse is null (fallback), loan stays in SCORING for async processing
                }
            }
        } catch (Exception e) {
            log.error("Error during scoring for loan {}: {}", loan.getId(), e.getMessage());
            loan.setStatus(LoanStatus.FAILED);
            loan = loanRepository.save(loan);
        }

        writeOutboxEvent(loan, "LOAN_CREATED");

        return LoanDTO.fromEntity(loan);
    }

    private Loan processScoreResult(Loan loan, ScoreResponse scoreResponse) {
        loan.setScore(scoreResponse.getScore());
        loan.setExclusion(scoreResponse.getExclusion());
        loan.setExclusionReason(scoreResponse.getExclusionReason());

        if (Boolean.TRUE.equals(scoreResponse.getExclusion())) {
            loan.setStatus(LoanStatus.REJECTED);
            loan.setExclusionReason(scoreResponse.getExclusionReason());
            log.info("Loan {} REJECTED due to exclusion: {}", loan.getId(), scoreResponse.getExclusionReason());
        } else if (scoreResponse.getScore() != null && scoreResponse.getScore() >= SCORE_THRESHOLD) {
            // Determine interest rate by tier
            double interestRate = calculateInterestRate(scoreResponse.getScore());
            loan.setInterestRate(interestRate);

            // For top-up loans, the amount is already validated against repayment history
            // so we don't cap by score limit. For standard loans, cap by score limit.
            BigDecimal approvedAmount = loan.getRequestedAmount();
            boolean isTopUp = "TOPUP".equals(loan.getLoanType());
            if (!isTopUp && scoreResponse.getLimitAmount() != null &&
                scoreResponse.getLimitAmount().compareTo(approvedAmount) < 0) {
                approvedAmount = scoreResponse.getLimitAmount();
            }
            loan.setApprovedAmount(approvedAmount);
            loan.setDueDate(Instant.now().plus(java.time.Duration.ofDays(LOAN_TERM_DAYS)));
            loan.setStatus(LoanStatus.APPROVED);
            log.info("Loan {} APPROVED - score: {}, rate: {}%, amount: {}, due: {}",
                    loan.getId(), scoreResponse.getScore(), interestRate, approvedAmount, loan.getDueDate());
        } else {
            loan.setStatus(LoanStatus.REJECTED);
            log.info("Loan {} REJECTED - score: {} below threshold {}",
                    loan.getId(), scoreResponse.getScore(), SCORE_THRESHOLD);
        }

        return loanRepository.save(loan);
    }

    /**
     * Interest rate tiers:
     * 300-500  -> 25%
     * 500-650  -> 18%
     * 650-750  -> 12%
     * 750+     -> 8%
     */
    private double calculateInterestRate(int score) {
        if (score >= 750) return 8.0;
        if (score >= 650) return 12.0;
        if (score >= 500) return 18.0;
        return 25.0; // 300-499
    }

    @Transactional(readOnly = true)
    public LoanDTO getLoan(Long id) {
        Loan loan = loanRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Loan not found: " + id));
        return LoanDTO.fromEntity(loan);
    }

    @Transactional(readOnly = true)
    public List<LoanDTO> getLoansByCustomer(String customerNumber) {
        return loanRepository.findByCustomerNumber(customerNumber)
                .stream()
                .map(LoanDTO::fromEntity)
                .toList();
    }

    @Transactional
    public LoanDTO updateLoanStatus(Long id, LoanStatus status) {
        Loan loan = loanRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Loan not found: " + id));

        LoanStatus previousStatus = loan.getStatus();
        loan.setStatus(status);

        if (status == LoanStatus.COMPLETED) {
            loan.setCompletedAt(Instant.now());
        }

        loan = loanRepository.save(loan);
        log.info("Loan {} status updated: {} -> {}", id, previousStatus, status);

        writeOutboxEvent(loan, "LOAN_STATUS_UPDATED");

        return LoanDTO.fromEntity(loan);
    }

    @Transactional
    public RepaymentResponse makeRepayment(Long loanId, RepaymentRequest request) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new EntityNotFoundException("Loan not found: " + loanId));

        if (!REPAYABLE_STATUSES.contains(loan.getStatus())) {
            throw new LoanNotRepayableException(
                    "Loan #" + loanId + " is not eligible for repayment (status: " + loan.getStatus() + ")"
            );
        }

        BigDecimal outstanding = loan.getApprovedAmount().subtract(loan.getTotalRepaid());
        BigDecimal paymentAmount = request.getAmount();

        if (paymentAmount.compareTo(outstanding) > 0) {
            throw new LoanNotRepayableException(
                    "Payment of KES " + paymentAmount + " exceeds outstanding balance of KES " + outstanding
            );
        }

        // Determine if this repayment is late
        boolean isLate = loan.getDueDate() != null && Instant.now().isAfter(loan.getDueDate());

        LoanRepayment repayment = LoanRepayment.builder()
                .loanId(loanId)
                .amount(paymentAmount)
                .late(isLate)
                .paidAt(Instant.now())
                .build();
        repayment = repaymentRepository.save(repayment);

        loan.setTotalRepaid(loan.getTotalRepaid().add(paymentAmount));
        BigDecimal newOutstanding = loan.getApprovedAmount().subtract(loan.getTotalRepaid());
        boolean fullyRepaid = newOutstanding.compareTo(BigDecimal.ZERO) <= 0;

        if (fullyRepaid) {
            loan.setStatus(LoanStatus.COMPLETED);
            loan.setCompletedAt(Instant.now());
            log.info("Loan {} fully repaid — status set to COMPLETED", loanId);
        }

        loan = loanRepository.save(loan);

        writeRepaymentOutboxEvent(loan, repayment, isLate);
        if (fullyRepaid) {
            writeOutboxEvent(loan, "LOAN_COMPLETED");
        }

        // Fire-and-forget score adjustments
        if (isLate) {
            scoringClient.adjustScore(loan.getCustomerNumber(), loanId, "LATE_REPAYMENT", -10);
        } else {
            scoringClient.adjustScore(loan.getCustomerNumber(), loanId, "ON_TIME_REPAYMENT", 5);
        }
        if (fullyRepaid) {
            scoringClient.adjustScore(loan.getCustomerNumber(), loanId, "LOAN_COMPLETED", 25);
        }

        return RepaymentResponse.builder()
                .id(repayment.getId())
                .loanId(loanId)
                .amount(paymentAmount)
                .late(isLate)
                .paidAt(repayment.getPaidAt())
                .totalRepaid(loan.getTotalRepaid())
                .remainingBalance(newOutstanding.max(BigDecimal.ZERO))
                .fullyRepaid(fullyRepaid)
                .build();
    }

    @Transactional(readOnly = true)
    public List<RepaymentResponse> getRepayments(Long loanId) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new EntityNotFoundException("Loan not found: " + loanId));
        BigDecimal approved = loan.getApprovedAmount() != null ? loan.getApprovedAmount() : BigDecimal.ZERO;

        return repaymentRepository.findByLoanIdOrderByPaidAtDesc(loanId).stream()
                .map(r -> RepaymentResponse.builder()
                        .id(r.getId())
                        .loanId(r.getLoanId())
                        .amount(r.getAmount())
                        .late(Boolean.TRUE.equals(r.getLate()))
                        .paidAt(r.getPaidAt())
                        .totalRepaid(loan.getTotalRepaid())
                        .remainingBalance(approved.subtract(loan.getTotalRepaid()).max(BigDecimal.ZERO))
                        .fullyRepaid(loan.getStatus() == LoanStatus.COMPLETED)
                        .build())
                .toList();
    }

    private static final double TOPUP_MIN_REPAYMENT_PERCENT = 25.0;

    @Transactional(readOnly = true)
    public TopUpEligibilityResponse checkTopUpEligibility(String customerNumber) {
        log.info("Checking top-up eligibility for customer: {}", customerNumber);

        // Top-ups are only for partially repaid APPROVED loans
        Optional<Loan> optLoan = loanRepository.findFirstByCustomerNumberAndStatusInOrderByCreatedAtDesc(
                customerNumber, List.of(LoanStatus.APPROVED)
        );

        if (optLoan.isEmpty()) {
            return TopUpEligibilityResponse.builder()
                    .eligible(false)
                    .reason("No active APPROVED loan found. Fully repaid customers can apply for a new loan.")
                    .build();
        }

        Loan loan = optLoan.get();

        if (loan.getTotalRepaid() == null || loan.getTotalRepaid().compareTo(BigDecimal.ZERO) <= 0) {
            return TopUpEligibilityResponse.builder()
                    .eligible(false)
                    .parentLoanId(loan.getId())
                    .repaidAmount(BigDecimal.ZERO)
                    .repaymentPercentage(0.0)
                    .reason("No repayments have been made on the current loan")
                    .build();
        }

        BigDecimal approvedAmount = loan.getApprovedAmount();
        BigDecimal totalRepaid = loan.getTotalRepaid();
        double repaymentPercentage = totalRepaid
                .divide(approvedAmount, 4, RoundingMode.HALF_UP)
                .doubleValue() * 100.0;

        if (repaymentPercentage < TOPUP_MIN_REPAYMENT_PERCENT) {
            return TopUpEligibilityResponse.builder()
                    .eligible(false)
                    .parentLoanId(loan.getId())
                    .repaidAmount(totalRepaid)
                    .repaymentPercentage(repaymentPercentage)
                    .reason("Minimum " + (int) TOPUP_MIN_REPAYMENT_PERCENT + "% repayment required. Current: "
                            + String.format("%.1f", repaymentPercentage) + "%")
                    .build();
        }

        if (loan.getDueDate() != null && Instant.now().isAfter(loan.getDueDate())) {
            return TopUpEligibilityResponse.builder()
                    .eligible(false)
                    .parentLoanId(loan.getId())
                    .repaidAmount(totalRepaid)
                    .repaymentPercentage(repaymentPercentage)
                    .reason("Loan is past due date and not eligible for top-up")
                    .build();
        }

        // Max top-up = amount repaid so far (borrow back what you've paid)
        return TopUpEligibilityResponse.builder()
                .eligible(true)
                .parentLoanId(loan.getId())
                .maxTopUpAmount(totalRepaid)
                .repaidAmount(totalRepaid)
                .repaymentPercentage(repaymentPercentage)
                .build();
    }

    @Transactional
    public LoanDTO createTopUpLoan(TopUpLoanRequest request) {
        log.info("Creating top-up loan for customer: {}, amount: {}", request.getCustomerNumber(), request.getAmount());

        TopUpEligibilityResponse eligibility = checkTopUpEligibility(request.getCustomerNumber());
        if (!eligibility.isEligible()) {
            throw new TopUpNotEligibleException(eligibility.getReason());
        }

        // Cap requested amount to maxTopUpAmount
        BigDecimal amount = request.getAmount();
        if (amount.compareTo(eligibility.getMaxTopUpAmount()) > 0) {
            amount = eligibility.getMaxTopUpAmount();
            log.info("Top-up amount capped to maxTopUpAmount: {}", amount);
        }

        // Create new loan with parent reference
        Loan loan = Loan.builder()
                .customerNumber(request.getCustomerNumber())
                .requestedAmount(amount)
                .status(LoanStatus.APPLIED)
                .retryCount(0)
                .parentLoanId(eligibility.getParentLoanId())
                .loanType("TOPUP")
                .build();
        loan = loanRepository.save(loan);
        log.info("Top-up loan created with id: {}, parentLoanId: {}", loan.getId(), loan.getParentLoanId());

        // Initiate scoring
        try {
            ScoreInitiateResponse initiateResponse = scoringClient.initiateScore(request.getCustomerNumber());

            if (initiateResponse != null && initiateResponse.getToken() != null) {
                loan.setScoringToken(initiateResponse.getToken());
                loan.setStatus(LoanStatus.SCORING);
                loan = loanRepository.save(loan);
                log.info("Top-up loan {} moved to SCORING, token: {}", loan.getId(), initiateResponse.getToken());

                if (!initiateResponse.getToken().startsWith("FALLBACK-")) {
                    ScoreResponse scoreResponse = scoringClient.queryScore(initiateResponse.getToken());
                    if (scoreResponse != null) {
                        loan = processScoreResult(loan, scoreResponse);
                    }
                }
            }
        } catch (Exception e) {
            log.error("Error during scoring for top-up loan {}: {}", loan.getId(), e.getMessage());
            loan.setStatus(LoanStatus.FAILED);
            loan = loanRepository.save(loan);
        }

        // If approved, add the top-up amount to the parent loan's approved balance
        if (loan.getStatus() == LoanStatus.APPROVED && eligibility.getParentLoanId() != null) {
            Loan parentLoan = loanRepository.findById(eligibility.getParentLoanId())
                    .orElseThrow(() -> new EntityNotFoundException("Parent loan not found: " + eligibility.getParentLoanId()));
            BigDecimal topUpApproved = loan.getApprovedAmount();
            parentLoan.setApprovedAmount(parentLoan.getApprovedAmount().add(topUpApproved));
            loanRepository.save(parentLoan);
            log.info("Parent loan {} approved amount increased by {} to {}",
                    parentLoan.getId(), topUpApproved, parentLoan.getApprovedAmount());

            // Mark the top-up loan record as COMPLETED (it's been folded into the parent)
            loan.setStatus(LoanStatus.COMPLETED);
            loan.setCompletedAt(Instant.now());
            loan = loanRepository.save(loan);
        }

        // Write outbox event with parentLoanId in payload
        writeTopUpOutboxEvent(loan, eligibility.getParentLoanId());

        // Fire-and-forget score adjustment for approved top-up
        if (loan.getApprovedAmount() != null && loan.getApprovedAmount().compareTo(BigDecimal.ZERO) > 0) {
            scoringClient.adjustScore(request.getCustomerNumber(), loan.getId(), "TOPUP_APPROVED", 10);
        }

        return LoanDTO.fromEntity(loan);
    }

    private void writeTopUpOutboxEvent(Loan loan, Long parentLoanId) {
        try {
            String customerName = customerRepository.findById(loan.getCustomerNumber())
                    .map(Customer::getFullName)
                    .orElse("");

            Map<String, Object> eventPayload = new HashMap<>();
            eventPayload.put("loanId", loan.getId());
            eventPayload.put("customerNumber", loan.getCustomerNumber());
            eventPayload.put("customerName", customerName);
            eventPayload.put("amount", loan.getRequestedAmount());
            eventPayload.put("approvedAmount", loan.getApprovedAmount());
            eventPayload.put("score", loan.getScore());
            eventPayload.put("interestRate", loan.getInterestRate());
            eventPayload.put("totalRepaid", loan.getTotalRepaid());
            eventPayload.put("dueDate", loan.getDueDate() != null ? loan.getDueDate().toString() : null);
            eventPayload.put("status", loan.getStatus().name());
            eventPayload.put("parentLoanId", parentLoanId);
            eventPayload.put("loanType", "TOPUP");
            eventPayload.put("eventType", "LOAN_TOPUP_CREATED");
            eventPayload.put("timestamp", Instant.now().toString());

            EventOutbox outbox = EventOutbox.builder()
                    .aggregateId(loan.getId().toString())
                    .eventType("LOAN_TOPUP_CREATED")
                    .payload(objectMapper.writeValueAsString(eventPayload))
                    .published(false)
                    .createdAt(Instant.now())
                    .build();

            eventOutboxRepository.save(outbox);
            log.debug("Outbox event written: LOAN_TOPUP_CREATED for loan {}", loan.getId());
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize top-up outbox event for loan {}", loan.getId(), e);
        }
    }

    private void writeRepaymentOutboxEvent(Loan loan, LoanRepayment repayment, boolean isLate) {
        try {
            String customerName = customerRepository.findById(loan.getCustomerNumber())
                    .map(Customer::getFullName)
                    .orElse("");

            Map<String, Object> eventPayload = new HashMap<>();
            eventPayload.put("loanId", loan.getId());
            eventPayload.put("customerNumber", loan.getCustomerNumber());
            eventPayload.put("customerName", customerName);
            eventPayload.put("amount", repayment.getAmount());
            eventPayload.put("approvedAmount", loan.getApprovedAmount());
            eventPayload.put("totalRepaid", loan.getTotalRepaid());
            eventPayload.put("score", loan.getScore());
            eventPayload.put("interestRate", loan.getInterestRate());
            eventPayload.put("status", loan.getStatus().name());
            eventPayload.put("dueDate", loan.getDueDate() != null ? loan.getDueDate().toString() : null);
            eventPayload.put("late", isLate);
            eventPayload.put("eventType", "LOAN_REPAYMENT");
            eventPayload.put("timestamp", Instant.now().toString());

            EventOutbox outbox = EventOutbox.builder()
                    .aggregateId(loan.getId().toString())
                    .eventType("LOAN_REPAYMENT")
                    .payload(objectMapper.writeValueAsString(eventPayload))
                    .published(false)
                    .createdAt(Instant.now())
                    .build();

            eventOutboxRepository.save(outbox);
            log.debug("Outbox event written: LOAN_REPAYMENT for loan {}", loan.getId());
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize repayment outbox event for loan {}", loan.getId(), e);
        }
    }

    private void writeOutboxEvent(Loan loan, String eventType) {
        try {
            // Resolve customer name for the read model projection
            String customerName = customerRepository.findById(loan.getCustomerNumber())
                    .map(Customer::getFullName)
                    .orElse("");

            // Use HashMap because Map.of() does not allow null values
            Map<String, Object> eventPayload = new HashMap<>();
            eventPayload.put("loanId", loan.getId());
            eventPayload.put("customerNumber", loan.getCustomerNumber());
            eventPayload.put("customerName", customerName);
            eventPayload.put("amount", loan.getRequestedAmount());
            eventPayload.put("approvedAmount", loan.getApprovedAmount());
            eventPayload.put("score", loan.getScore());
            eventPayload.put("interestRate", loan.getInterestRate());
            eventPayload.put("totalRepaid", loan.getTotalRepaid());
            eventPayload.put("dueDate", loan.getDueDate() != null ? loan.getDueDate().toString() : null);
            eventPayload.put("status", loan.getStatus().name());
            eventPayload.put("eventType", eventType);
            eventPayload.put("timestamp", Instant.now().toString());

            EventOutbox outbox = EventOutbox.builder()
                    .aggregateId(loan.getId().toString())
                    .eventType(eventType)
                    .payload(objectMapper.writeValueAsString(eventPayload))
                    .published(false)
                    .createdAt(Instant.now())
                    .build();

            eventOutboxRepository.save(outbox);
            log.debug("Outbox event written: {} for loan {}", eventType, loan.getId());
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize outbox event for loan {}", loan.getId(), e);
        }
    }
}
