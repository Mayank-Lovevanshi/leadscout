package com.major.lead_scout.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;

@Entity
@Table(name = "companies", indexes = @Index(name = "idx_company_domain", columnList = "domain"))
public class Company {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JsonIgnore
    private AppUser owner;
    @Column(nullable = false)
    private String name;
    @Column(length = 500)
    private String domain;
    @Column(length = 100)
    private String industry;
    @Column(length = 200)
    private String location;
    @Column(length = 4000)
    private String description;
    @Column(length = 4000)
    private String services;
    @Column(length = 1000)
    private String sourceUrl;
    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public Company() {}
    public Company(AppUser owner, String name, String domain) {
        this.owner = owner;
        this.name = name;
        this.domain = domain;
    }
    public Long getId() { return id; }
    public AppUser getOwner() { return owner; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDomain() { return domain; }
    public void setDomain(String domain) { this.domain = domain; }
    public String getIndustry() { return industry; }
    public void setIndustry(String industry) { this.industry = industry; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getServices() { return services; }
    public void setServices(String services) { this.services = services; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public Instant getCreatedAt() { return createdAt; }
}
