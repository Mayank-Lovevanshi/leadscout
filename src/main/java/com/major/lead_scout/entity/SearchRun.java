package com.major.lead_scout.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;

@Entity
@Table(name = "search_runs")
public class SearchRun {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JsonIgnore
    private AppUser owner;
    @Column(nullable = false, length = 1000)
    private String criteria;
    @Column(nullable = false, length = 30)
    private String status = "COMPLETED";
    private int discoveredCount;
    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public SearchRun() {}
    public SearchRun(AppUser owner, String criteria) { this.owner = owner; this.criteria = criteria; }
    public Long getId() { return id; }
    public AppUser getOwner() { return owner; }
    public String getCriteria() { return criteria; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getDiscoveredCount() { return discoveredCount; }
    public void setDiscoveredCount(int discoveredCount) { this.discoveredCount = discoveredCount; }
    public Instant getCreatedAt() { return createdAt; }
}
