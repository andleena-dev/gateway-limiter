package com.example.gateway;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RateLimitController {

    @GetMapping("/api/data")
    public ResponseEntity<String> getData(
            @RequestHeader(value = "X-User-Id", defaultValue = "guest") String userId) {
        return ResponseEntity.ok("Data OK for " + userId);
    }
}