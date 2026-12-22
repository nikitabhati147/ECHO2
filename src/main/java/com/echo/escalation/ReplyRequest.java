package com.echo.escalation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** An authority's reply. The message is shown publicly on the problem's timeline. */
public record ReplyRequest(@NotNull Action action, @NotBlank @Size(max = 400) String message) {

    public enum Action {
        /** "We're on it": gives them more time, once. */
        ACKNOWLEDGE,
        RESOLVE
    }
}
