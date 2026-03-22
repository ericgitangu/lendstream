package com.nanolend.loan.repository;

import com.nanolend.loan.entity.EventOutbox;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EventOutboxRepository extends JpaRepository<EventOutbox, Long> {

    List<EventOutbox> findByPublishedFalseOrderByCreatedAtAsc();
}
