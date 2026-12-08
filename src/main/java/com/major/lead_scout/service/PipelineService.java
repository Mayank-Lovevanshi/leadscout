package com.major.lead_scout.service;

import com.major.lead_scout.dto.ApiDtos.*;
import com.major.lead_scout.entity.*;
import com.major.lead_scout.repository.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class PipelineService {
    private static final Logger logger = LoggerFactory.getLogger(PipelineService.class);

    private final AppUserRepository users;
    private final CompanyRepository companies;
    private final LeadRepository leads;
    private final SearchRunRepository searchRuns;
    private final OutreachDraftRepository drafts;
    private final CompanySearchService companySearchService;
    private final RagService ragService;
    private final int timeoutMs;

    public PipelineService(AppUserRepository users, CompanyRepository companies,
                           LeadRepository leads, SearchRunRepository searchRuns,
                           OutreachDraftRepository drafts,
                           CompanySearchService companySearchService,
                           RagService ragService,
                           @Value("${leadscout.research.timeout-ms:8000}") int timeoutMs) {
        this.users = users;
        this.companies = companies;
        this.leads = leads;
        this.searchRuns = searchRuns;
        this.drafts = drafts;
        this.companySearchService = companySearchService;
        this.ragService = ragService;
        this.timeoutMs = timeoutMs;
    }

    @Transactional
    public SearchResponse run(Authentication authentication, SearchRequest request) {
        AppUser owner = currentUser(authentication);
        SearchRun run = new SearchRun(owner, request.query());
        run.setStatus("RUNNING");
        searchRuns.save(run);

        List<DiscoveryResult> discovered;
        try {
            discovered = discover(request);
        } catch (RuntimeException exception) {
            run.setStatus("FAILED");
            logger.error("Pipeline discovery failed for search run {}", run.getId(), exception);
            searchRuns.save(run);
            throw exception;
        }
        List<LeadResponse> leadResponses = new ArrayList<>();
        for (DiscoveryResult result : discovered) {
            String domain = safeDomain(result.url());
            Company company = companies.findByOwnerAndDomainIgnoreCase(owner, domain)
                    .orElseGet(() -> new Company(owner, result.title(), domain));
            company.setDomain(domain);
            company.setName(result.title());
            company.setSourceUrl(result.url());

            if (isHttpUrl(result.url())) {
                try {
                    Document document = Jsoup.connect(result.url())
                            .timeout(timeoutMs)
                            .userAgent("LeadScoutAI/1.0 (authorized public research)")
                            .followRedirects(true)
                            .get();
                    String description = document.select("meta[name=description]")
                            .attr("content");
                    if (description.isBlank()) {
                        description = document.select("main p, article p").stream()
                                .map(p -> p.text())
                                .filter(text -> !text.isBlank())
                                .findFirst().orElse(document.title());
                    }
                    company.setDescription(description.isBlank() ? null : description.substring(0, Math.min(description.length(), 4000)));
                    company.setServices(document.select("h1,h2,h3").stream()
                            .map(element -> element.text())
                            .filter(text -> !text.isBlank())
                            .distinct()
                            .limit(12)
                            .reduce((a, b) -> a + " | " + b).orElse(null));
                } catch (Exception ignored) {
                    company.setDescription("Public extraction unavailable for this source.");
                }
            }
            if (request.industry() != null && !request.industry().isBlank()) company.setIndustry(request.industry());
            if (request.location() != null && !request.location().isBlank()) company.setLocation(request.location());
            companies.save(company);
            if (ragService.isEnabled()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        try {
                            ragService.indexCompany(company);
                        } catch (RuntimeException exception) {
                            logger.warn("RAG indexing failed for company {}", company.getId(), exception);
                        }
                    }
                });
            }

            LeadRecord lead = new LeadRecord(owner, company, 0, "COLD");
            lead.setStatus("NEW");
            int score = score(company, request);
            lead.setScore(score);
            lead.setCategory(score >= 75 ? "HOT" : score >= 45 ? "WARM" : "COLD");
            String evidence = "Verified source: " + company.getSourceUrl();
            String insights = "Evidence-grounded profile. "
                    + (company.getDescription() == null ? "No public description was available. " : "Public description identified. ")
                    + "Hypothesis: a tailored solution may align with the company's publicly stated offerings.";
            lead.setEvidence(evidence);
            lead.setInsights(insights);
            LeadRecord saved = leads.save(lead);
            OutreachDraft draft = new OutreachDraft(saved,
                    "A focused conversation with " + company.getName(),
                    "Hello " + company.getName() + " team,\n\n"
                            + "I reviewed " + company.getName() + "'s public website and saw "
                            + (company.getServices() == null || company.getServices().isBlank()
                            ? "potential areas where a tailored solution could help." : "work related to " + company.getServices() + ".")
                            + "\n\nWould a brief conversation be useful?\n\nBest,\nLeadScout-AI");
            drafts.save(draft);
            leadResponses.add(map(saved));
        }

        run.setStatus("COMPLETED");
        run.setDiscoveredCount(discovered.size());
        searchRuns.save(run);
        return new SearchResponse(run.getId(), discovered.size(), run.getStatus(), leadResponses);
    }

    private List<DiscoveryResult> discover(SearchRequest request) {
        List<DiscoveryResult> results = new ArrayList<>();
        if (request.targetUrl() != null && !request.targetUrl().isBlank() && isHttpUrl(request.targetUrl())) {
            results.add(new DiscoveryResult(readName(request.targetUrl()), request.targetUrl()));
            return results;
        }
        for (CompanySearchService.DiscoveryResult result :
                companySearchService.search(request.query(), request.industry(), request.location())) {
            results.add(new DiscoveryResult(result.title(), result.url()));
        }
        return results;
    }

    private int score(Company company, SearchRequest request) {
        int score = 10;
        if (company.getSourceUrl() != null && !company.getSourceUrl().isBlank()) score += 20;
        if (company.getDescription() != null && !company.getDescription().isBlank()
                && !"Public extraction unavailable".equals(company.getDescription())) score += 20;
        if (request.industry() != null && !request.industry().isBlank()
                && company.getIndustry() != null) score += 20;
        if (request.location() != null && !request.location().isBlank()
                && company.getLocation() != null) score += 15;
        if (company.getServices() != null && !company.getServices().isBlank()) score += 15;
        return Math.min(100, score);
    }

    public LeadResponse map(LeadRecord lead) {
        OutreachDraft draft = drafts.findFirstByLeadOrderByCreatedAtDesc(lead).orElse(null);
        OutreachResponse outreach = draft == null ? null :
                new OutreachResponse(draft.getId(), draft.getSubject(), draft.getBody(), draft.getStatus());
        Company company = lead.getCompany();
        return new LeadResponse(lead.getId(), company.getName(), company.getDomain(),
                company.getIndustry(), company.getLocation(), lead.getScore(), lead.getCategory(),
                lead.getStatus(), company.getDescription(), lead.getEvidence(), lead.getInsights(),
                company.getSourceUrl(), outreach);
    }

    private AppUser currentUser(Authentication authentication) {
        return users.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    private boolean isHttpUrl(String url) {
        try {
            URI uri = URI.create(url);
            return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null;
        } catch (Exception exception) {
            return false;
        }
    }

    private String safeDomain(String url) {
        try {
            String host = URI.create(url).getHost();
            return host == null ? url : host.toLowerCase(Locale.ROOT);
        } catch (Exception exception) {
            return url;
        }
    }

    private String readName(String url) {
        try {
            String host = URI.create(url).getHost();
            if (host == null) return url;
            return host.replaceFirst("^www\\.", "");
        } catch (Exception exception) {
            return url;
        }
    }

    private record DiscoveryResult(String title, String url) {}
}
