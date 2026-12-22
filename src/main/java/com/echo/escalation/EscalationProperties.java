package com.echo.escalation;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param voiceThreshold    voices needed before the first authority is contacted
 * @param responseWindow    how long an authority has to reply
 * @param resolutionWindow  how long it has to fix the problem after acknowledging it
 * @param publicUrl         where the site lives, used in emailed links
 */
@Validated
@ConfigurationProperties("app.escalation")
public record EscalationProperties(
        @Min(1) int voiceThreshold,
        @NotNull Duration responseWindow,
        @NotNull Duration resolutionWindow,
        @NotBlank String publicUrl) {
}
