package com.major.lead_scout.controller;

import com.major.lead_scout.entity.AppUser;
import com.major.lead_scout.repository.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final AppUserRepository users;
    private final LeadRepository leads;
    private final SearchRunRepository searchRuns;
    private final AgentExecutionLogRepository agentLogs;

    public DashboardController(AppUserRepository users, LeadRepository leads,
                               SearchRunRepository searchRuns,
                               AgentExecutionLogRepository agentLogs) {
        this.users = users;
        this.leads = leads;
        this.searchRuns = searchRuns;
        this.agentLogs = agentLogs;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> get(Authentication authentication) {
        AppUser owner = users.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        var allLeads = leads.findByOwnerOrderByScoreDescCreatedAtDesc(owner);
        long hot = allLeads.stream().filter(lead -> "HOT".equals(lead.getCategory())).count();
        long warm = allLeads.stream().filter(lead -> "WARM".equals(lead.getCategory())).count();
        long cold = allLeads.stream().filter(lead -> "COLD".equals(lead.getCategory())).count();
        Map<String, Long> industries = allLeads.stream()
                .filter(lead -> lead.getCompany().getIndustry() != null)
                .collect(Collectors.groupingBy(lead -> lead.getCompany().getIndustry(), Collectors.counting()));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalCompanies", allLeads.size());
        result.put("qualifiedLeads", allLeads.stream().filter(lead -> lead.getScore() >= 45).count());
        result.put("hotLeads", hot);
        result.put("warmLeads", warm);
        result.put("coldLeads", cold);
        result.put("averageScore", allLeads.isEmpty() ? 0 :
                allLeads.stream().mapToInt(lead -> lead.getScore()).average().orElse(0));
        result.put("industries", industries);
        result.put("recentSearches", searchRuns.findTop10ByOwnerOrderByCreatedAtDesc(owner));
        result.put("recentLeads", allLeads.stream().limit(5).toList());
        result.put("agentExecutions", agentLogs.findTop50ByOwnerOrderByStartedAtDesc(owner));
        return ResponseEntity.ok(result);
    }
}
