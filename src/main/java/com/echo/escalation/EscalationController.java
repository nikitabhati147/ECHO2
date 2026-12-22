package com.echo.escalation;

import com.echo.problem.ProblemResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class EscalationController {

    private final EscalationService service;

    EscalationController(EscalationService service) {
        this.service = service;
    }

    @GetMapping("/problems/{id}/timeline")
    List<TimelineEntry> timeline(@PathVariable UUID id) {
        return service.timeline(id);
    }

    @PostMapping("/problems/{id}/dispute")
    ProblemResponse dispute(@PathVariable UUID id, @Valid @RequestBody DisputeRequest request) {
        return service.dispute(id, request.reason());
    }

    /** Only reads. Email scanners open links by themselves, so opening one must never change anything. */
    @GetMapping("/replies/{token}")
    ReplyPageResponse replyPage(@PathVariable String token) {
        return service.replyPage(token);
    }

    @PostMapping("/replies/{token}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reply(@PathVariable String token, @Valid @RequestBody ReplyRequest request) {
        service.reply(token, request);
    }
}
