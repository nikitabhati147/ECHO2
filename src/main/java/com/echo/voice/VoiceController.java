package com.echo.voice;

import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * PUT and DELETE rather than POST because both are idempotent: "my voice is on" sent twice
 * is the same as sent once. A double click or a network retry does no harm.
 */
@RestController
@RequestMapping("/api/v1/problems/{problemId}/voice")
class VoiceController {

    private final VoiceService service;

    VoiceController(VoiceService service) {
        this.service = service;
    }

    @PutMapping
    VoiceResponse add(@PathVariable UUID problemId) {
        return service.add(problemId);
    }

    @DeleteMapping
    VoiceResponse remove(@PathVariable UUID problemId) {
        return service.remove(problemId);
    }
}
