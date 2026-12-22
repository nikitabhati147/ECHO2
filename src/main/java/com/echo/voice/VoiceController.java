package com.echo.voice;

import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * PUT and DELETE rather than POST because both are idempotent: "my voice is on" sent twice
 * is the same as sent once. A double click or a network retry does no harm.
 */
@RestController
@RequestMapping("/api/v1")
class VoiceController {

    private final VoiceService service;

    VoiceController(VoiceService service) {
        this.service = service;
    }

    @GetMapping("/voices/mine")
    List<UUID> mine(@RequestParam @Size(max = 50) List<UUID> problemIds) {
        return service.voicedByMe(problemIds);
    }

    @PutMapping("/problems/{problemId}/voice")
    VoiceResponse add(@PathVariable UUID problemId) {
        return service.add(problemId);
    }

    @DeleteMapping("/problems/{problemId}/voice")
    VoiceResponse remove(@PathVariable UUID problemId) {
        return service.remove(problemId);
    }
}
