package com.major.lead_scout.repository;

import com.major.lead_scout.entity.LeadRecord;
import com.major.lead_scout.entity.OutreachDraft;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface OutreachDraftRepository extends JpaRepository<OutreachDraft, Long> {
    List<OutreachDraft> findByLead(LeadRecord lead);
    Optional<OutreachDraft> findFirstByLeadOrderByCreatedAtDesc(LeadRecord lead);
}
