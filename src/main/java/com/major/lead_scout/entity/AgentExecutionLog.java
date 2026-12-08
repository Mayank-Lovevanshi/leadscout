package com.major.lead_scout.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "agent_execution_logs")
public class AgentExecutionLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JsonIgnore
    private AppUser owner;
    @Column(nullable = false, length = 50)
    private String agentName;
    @Column(nullable = false, length = 30)
    private String status;
    private Long leadId;
    @Column(length = 2000)
    private String message;
    @Column(nullable = false)
    private Instant startedAt = Instant.now();
    private Instant completedAt;

    protected AgentExecutionLog() {}

    public AgentExecutionLog(AppUser owner, String agentName, Long leadId) {
        this.owner = owner;
        this.agentName = agentName;
        this.leadId = leadId;
        this.status = "RUNNING";
    }

    public void success(String message) { this.status = "SUCCESS"; this.message = message; this.completedAt = Instant.now(); }
    public void failure(String message) { this.status = "FAILED"; this.message = message; this.completedAt = Instant.now(); }
    public Long getId() { return id; }
    public String getAgentName() { return agentName; }
    public String getStatus() { return status; }
    public Long getLeadId() { return leadId; }
    public String getMessage() { return message; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }
}
