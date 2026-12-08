package com.major.lead_scout.controller;

import com.major.lead_scout.dto.ApiDtos.*;
import com.major.lead_scout.entity.AppUser;
import com.major.lead_scout.entity.LeadRecord;
import com.major.lead_scout.entity.OutreachDraft;
import com.major.lead_scout.repository.AppUserRepository;
import com.major.lead_scout.repository.LeadRepository;
import com.major.lead_scout.repository.OutreachDraftRepository;
import com.major.lead_scout.service.PipelineService;
import com.major.lead_scout.service.AiAgentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/leads")
public class LeadController {
    private final AppUserRepository users;
    private final LeadRepository leads;
    private final OutreachDraftRepository drafts;
    private final PipelineService pipeline;
    private final AiAgentService aiAgents;

    public LeadController(AppUserRepository users, LeadRepository leads,
                          OutreachDraftRepository drafts, PipelineService pipeline,
                          AiAgentService aiAgents) {
        this.users = users;
        this.leads = leads;
        this.drafts = drafts;
        this.pipeline = pipeline;
        this.aiAgents = aiAgents;
    }

    @GetMapping
    public ResponseEntity<List<LeadResponse>> list(Authentication authentication) {
        AppUser owner = currentUser(authentication);
        List<LeadResponse> response = leads.findByOwnerOrderByScoreDescCreatedAtDesc(owner).stream()
                .map(pipeline::map)
                .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<LeadResponse> detail(Authentication authentication, @PathVariable Long id) {
        LeadRecord lead = ownedLead(authentication, id);
        return ResponseEntity.ok(pipeline.map(lead));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<LeadResponse> status(Authentication authentication, @PathVariable Long id,
                                               @Valid @RequestBody StatusRequest request) {
        LeadRecord lead = ownedLead(authentication, id);
        lead.setStatus(request.status().trim().toUpperCase());
        return ResponseEntity.ok(pipeline.map(leads.save(lead)));
    }

    @PatchMapping("/{id}/outreach")
    public ResponseEntity<OutreachResponse> outreach(Authentication authentication, @PathVariable Long id,
                                                     @RequestBody OutreachResponse request) {
        LeadRecord lead = ownedLead(authentication, id);
        OutreachDraft draft = drafts.findFirstByLeadOrderByCreatedAtDesc(lead)
                .orElseThrow(() -> new IllegalArgumentException("Outreach draft not found"));
        draft.setSubject(request.subject());
        draft.setBody(request.body());
        draft.setStatus(request.status() == null ? "DRAFT" : request.status().toUpperCase());
        OutreachDraft saved = drafts.save(draft);
        return ResponseEntity.ok(new OutreachResponse(saved.getId(), saved.getSubject(),
                saved.getBody(), saved.getStatus()));
    }

    @PostMapping("/{id}/analysis")
    public ResponseEntity<AiAgentService.AnalysisResult> analysis(Authentication authentication, @PathVariable Long id) {
        LeadRecord lead = ownedLead(authentication, id);
        AppUser owner = currentUser(authentication);
        return ResponseEntity.ok(aiAgents.analyze(owner, lead));
    }

    @PostMapping("/{id}/strategy")
    public ResponseEntity<AiAgentService.StrategyResult> strategy(Authentication authentication, @PathVariable Long id) {
        LeadRecord lead = ownedLead(authentication, id);
        AppUser owner = currentUser(authentication);
        return ResponseEntity.ok(aiAgents.strategy(owner, lead));
    }

    @PostMapping("/{id}/outreach/generate")
    public ResponseEntity<AiAgentService.OutreachResult> generateOutreach(Authentication authentication,
                                                                           @PathVariable Long id) {
        LeadRecord lead = ownedLead(authentication, id);
        AppUser owner = currentUser(authentication);
        return ResponseEntity.ok(aiAgents.generateOutreach(owner, lead));
    }

    @GetMapping("/export.csv")
    public ResponseEntity<String> export(Authentication authentication) {
        AppUser owner = currentUser(authentication);
        StringBuilder csv = new StringBuilder("company,domain,industry,location,score,category,status,source\n");
        for (LeadRecord lead : leads.findByOwnerOrderByScoreDescCreatedAtDesc(owner)) {
            var company = lead.getCompany();
            csv.append(csv(company.getName())).append(',')
                    .append(csv(company.getDomain())).append(',')
                    .append(csv(company.getIndustry())).append(',')
                    .append(csv(company.getLocation())).append(',')
                    .append(lead.getScore()).append(',')
                    .append(lead.getCategory()).append(',')
                    .append(lead.getStatus()).append(',')
                    .append(csv(company.getSourceUrl())).append('\n');
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=leads.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv.toString());
    }

    private LeadRecord ownedLead(Authentication authentication, Long id) {
        LeadRecord lead = leads.findById(id).orElseThrow(() -> new IllegalArgumentException("Lead not found"));
        if (!lead.getOwner().getEmail().equalsIgnoreCase(authentication.getName())) {
            throw new IllegalArgumentException("Lead not found");
        }
        return lead;
    }

    private AppUser currentUser(Authentication authentication) {
        return users.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    private String csv(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped.replace("\r", "").replace("\n", " ") + "\"";
    }
}
