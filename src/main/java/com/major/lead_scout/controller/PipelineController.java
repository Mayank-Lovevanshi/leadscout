package com.major.lead_scout.controller;

import com.major.lead_scout.dto.ApiDtos.*;
import com.major.lead_scout.service.PipelineService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pipeline")
public class PipelineController {
    private final PipelineService pipeline;

    public PipelineController(PipelineService pipeline) {
        this.pipeline = pipeline;
    }

    @PostMapping("/run")
    public ResponseEntity<SearchResponse> run(Authentication authentication,
                                              @Valid @RequestBody SearchRequest request) {
        return ResponseEntity.ok(pipeline.run(authentication, request));
    }
}
