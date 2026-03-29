package com.nanolend.eventprocessor.repository;

import com.nanolend.eventprocessor.domain.EventLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface EventLogRepository extends JpaRepository<EventLog, Long> {

    boolean existsByEventId(String eventId);
}
