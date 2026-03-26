package com.assessment.ussd.loader.ussdeventloader.repository;

import com.assessment.ussd.loader.ussdeventloader.domain.CdrLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CdrLogRepository extends JpaRepository<CdrLog, Long> {
}
