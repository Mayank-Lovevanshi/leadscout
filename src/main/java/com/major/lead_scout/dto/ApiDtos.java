package com.major.lead_scout.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public class ApiDtos {
    public record RegisterRequest(
            @NotBlank @Size(max = 200) String fullName,
            @Email @NotBlank String email,
            @Size(min = 8, max = 100) String password) {}
    public record LoginRequest(@Email @NotBlank String email,
                               @NotBlank String password) {}
    public record AuthResponse(String token, UserResponse user) {}
    public record UserResponse(Long id, String fullName, String email, String role) {}
    public record SearchRequest(
            @NotBlank @Size(max = 500) String query,
            @Size(max = 100) String industry,
            @Size(max = 100) String location,
            @Size(max = 200) String targetUrl) {}
    public record SearchResponse(Long searchId, int discoveredCount, String status, List<LeadResponse> leads) {}
    public record LeadResponse(Long id, String companyName, String domain, String industry,
                               String location, int score, String category, String status,
                               String description, String evidence, String insights,
                               String sourceUrl, OutreachResponse outreach) {}
    public record OutreachResponse(Long id, String subject, String body, String status) {}
    public record StatusRequest(@NotBlank @Size(max = 30) String status) {}
}
