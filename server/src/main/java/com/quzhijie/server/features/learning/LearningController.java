package com.quzhijie.server.features.learning;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/learning")
public class LearningController {
    private final LearningService learning;

    public LearningController(LearningService learning) {
        this.learning = learning;
    }

    @PostMapping("/chat")
    public Answer chat(@Valid @RequestBody Question request) {
        return new Answer(learning.ask(request.question().strip()));
    }

    @PostMapping("/responses")
    public LearningService.TimedAnswer responses(@Valid @RequestBody Question request) {
        return learning.askResponses(request.question().strip());
    }

    public record Question(@NotBlank @Size(max = 2000) String question) {}
    public record Answer(String answer) {}
}
