package com.nanolend.loan.repository;

import com.nanolend.loan.entity.Loan;
import com.nanolend.loan.entity.LoanStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LoanRepository extends JpaRepository<Loan, Long> {

    List<Loan> findByCustomerNumber(String customerNumber);

    boolean existsByCustomerNumberAndStatusIn(String customerNumber, List<LoanStatus> statuses);

    Optional<Loan> findFirstByCustomerNumberAndStatusInOrderByCreatedAtDesc(String customerNumber, List<LoanStatus> statuses);
}
