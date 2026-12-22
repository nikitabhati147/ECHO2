package com.echo.common.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The few settings the web page needs, so the browser never has to hard-code them. */
@RestController
class SiteConfigController {

    private final SiteConfig config;

    SiteConfigController(@Value("${app.escalation.voice-threshold}") int voiceThreshold,
                         @Value("${app.mail.mode}") String mailMode) {
        this.config = new SiteConfig(voiceThreshold, "demo".equals(mailMode));
    }

    record SiteConfig(int voiceThreshold, boolean demo) {
    }

    @GetMapping("/api/v1/config")
    SiteConfig config() {
        return config;
    }
}
