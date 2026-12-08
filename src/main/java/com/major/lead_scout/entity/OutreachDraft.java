package com.major.lead_scout.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "outreach_drafts")
public class OutreachDraft {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private LeadRecord lead;
    @Column(length = 500)
    private String subject;
    @Column(length = 10000)
    private String body;
    @Column(length = 30, nullable = false)
    private String status = "DRAFT";
    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public OutreachDraft() {}
    public OutreachDraft(LeadRecord lead, String subject, String body) {
        this.lead = lead;
        this.subject = subject;
        this.body = body;
    }
    public Long getId() { return id; }
    public LeadRecord getLead() { return lead; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
