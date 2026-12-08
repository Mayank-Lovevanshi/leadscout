package com.major.lead_scout.repository;

import com.major.lead_scout.entity.AgentExecutionLog;
import com.major.lead_scout.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AgentExecutionLogRepository extends JpaRepository<AgentExecutionLog, Long> {
    List<AgentExecutionLog> findTop50ByOwnerOrderByStartedAtDesc(AppUser owner);
}
