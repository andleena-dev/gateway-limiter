package com.example.gateway;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    @GetMapping("/")
    public String home() {
        return "Gateway Limiter Running";
    }

    @GetMapping("/health")
    public String health() {
        return "OK";
    }
}