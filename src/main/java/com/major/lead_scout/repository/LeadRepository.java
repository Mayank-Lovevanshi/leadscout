package com.major.lead_scout.repository;

import com.major.lead_scout.entity.AppUser;
import com.major.lead_scout.entity.LeadRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface LeadRepository extends JpaRepository<LeadRecord, Long> {
    List<LeadRecord> findByOwnerOrderByScoreDescCreatedAtDesc(AppUser owner);
    long countByOwner(AppUser owner);
    long countByOwnerAndScoreGreaterThanEqual(AppUser owner, int score);
}
