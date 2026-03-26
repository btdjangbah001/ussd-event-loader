package com.assessment.ussd.loader.ussdeventloader.repository;

import com.assessment.ussd.loader.ussdeventloader.domain.CallDetailRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CallDetailRecordRepository extends JpaRepository<CallDetailRecord, Long> {
}