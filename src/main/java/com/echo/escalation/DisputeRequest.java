package com.echo.escalation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DisputeRequest(@NotBlank @Size(max = 400) String reason) {
}
