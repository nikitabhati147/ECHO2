package com.echo.problem;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * What a client sends to report a problem. Validated before it reaches the service:
 * bad input is rejected with 400 at the edge, never stored.
 */
public record CreateProblemRequest(
        @NotBlank @Size(min = 10, max = 140) String title,
        @NotBlank @Size(min = 30, max = 5000) String description,
        @NotNull Category category,
        @NotBlank @Size(max = 120) String locality,
        @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude) {
}
