package com.echo.voice;

import java.util.UUID;

/** State after the request: does the current user have a voice on this problem, and how many are there? */
public record VoiceResponse(UUID problemId, boolean voiced, int voiceCount) {
}
