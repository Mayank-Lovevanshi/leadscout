package com.major.lead_scout.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;

@Entity
@Table(name = "leads", indexes = {@Index(name = "idx_lead_owner", columnList = "owner_id"), @Index(name = "idx_lead_score", columnList = "score")})
public class LeadRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JsonIgnore
    private AppUser owner;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Company company;
    @Column(nullable = false)
    private int score;
    @Column(length = 20, nullable = false)
    private String category;
    @Column(length = 100)
    private String status = "NEW";
    @Column(length = 4000)
    private String evidence;
    @Column(length = 4000)
    private String insights;
    @Column(nullable = false)
    private Instant createdAt = Instant.now();
    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    public LeadRecord() {}
    public LeadRecord(AppUser owner, Company company, int score, String category) {
        this.owner = owner;
        this.company = company;
        this.score = score;
        this.category = category;
    }
    public Long getId() { return id; }
    public AppUser getOwner() { return owner; }
    public Company getCompany() { return company; }
    public int getScore() { return score; }
    public void setScore(int score) { this.score = score; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; this.updatedAt = Instant.now(); }
    public String getEvidence() { return evidence; }
    public void setEvidence(String evidence) { this.evidence = evidence; }
    public String getInsights() { return insights; }
    public void setInsights(String insights) { this.insights = insights; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
