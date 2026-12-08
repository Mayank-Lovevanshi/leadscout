package com.major.lead_scout.repository;

import com.major.lead_scout.entity.AppUser;
import com.major.lead_scout.entity.SearchRun;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SearchRunRepository extends JpaRepository<SearchRun, Long> {
    List<SearchRun> findTop10ByOwnerOrderByCreatedAtDesc(AppUser owner);
}
