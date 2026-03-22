package com.nanolend.loan.service;

import com.nanolend.loan.client.CbsSoapClient;
import com.nanolend.loan.dto.SubscriptionRequest;
import com.nanolend.loan.dto.SubscriptionResponse;
import com.nanolend.loan.entity.Customer;
import com.nanolend.loan.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private final CustomerRepository customerRepository;
    private final CbsSoapClient cbsSoapClient;

    @Transactional
    public SubscriptionResponse subscribe(SubscriptionRequest request) {
        log.info("Processing subscription for customer: {}", request.getCustomerNumber());

        // Call CBS for KYC verification
        Map<String, String> cbsDetails = cbsSoapClient.getCustomerDetails(request.getCustomerNumber());

        String kycStatus;
        boolean isActive;

        if (cbsDetails != null) {
            kycStatus = cbsDetails.getOrDefault("kycStatus", "VERIFIED");
            String status = cbsDetails.getOrDefault("status", "ACTIVE");
            isActive = "ACTIVE".equalsIgnoreCase(status);
            log.info("CBS KYC result for {}: status={}, kycStatus={}", request.getCustomerNumber(), status, kycStatus);
        } else {
            // If CBS is unavailable, proceed with default values for demo
            log.warn("CBS unavailable for customer {}, proceeding with default KYC", request.getCustomerNumber());
            kycStatus = "PENDING";
            isActive = true;
        }

        // Find or create customer
        Customer customer = customerRepository.findById(request.getCustomerNumber())
                .orElse(Customer.builder()
                        .customerNumber(request.getCustomerNumber())
                        .createdAt(Instant.now())
                        .build());

        customer.setFullName(request.getFullName());
        customer.setEmail(request.getEmail());
        customer.setPhoneNumber(request.getPhoneNumber());
        customer.setNationalId(request.getNationalId());
        customer.setIsActive(isActive);
        customer.setIsSubscribed(true);

        customerRepository.save(customer);
        log.info("Customer {} subscribed successfully", request.getCustomerNumber());

        return SubscriptionResponse.builder()
                .customerNumber(customer.getCustomerNumber())
                .fullName(customer.getFullName())
                .isSubscribed(customer.getIsSubscribed())
                .kycStatus(kycStatus)
                .build();
    }
}
