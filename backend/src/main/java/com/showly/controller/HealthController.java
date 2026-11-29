package com.showly.controller;

import com.showly.config.MongoConnectionLogger;
import com.showly.dto.ApiStatusResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class HealthController {

    private final MongoConnectionLogger mongoConnectionLogger;

    @GetMapping("/health")
    public ApiStatusResponse health() {
        return new ApiStatusResponse(mongoConnectionLogger.isMongoReachable() ? "UP" : "DOWN");
    }
}

