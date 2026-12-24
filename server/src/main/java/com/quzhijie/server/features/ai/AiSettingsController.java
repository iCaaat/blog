package com.quzhijie.server.features.ai;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/ai")
public class AiSettingsController {
    private final AiSettingsService settings;
    private final AiModelService models;

    public AiSettingsController(AiSettingsService settings, AiModelService models) {
        this.settings = settings;
        this.models = models;
    }

    @GetMapping("/config")
    public AiSettings.View get() {
        return settings.view();
    }

    @PutMapping("/config")
    public AiSettings.View save(@Valid @RequestBody AiSettings.Draft draft) {
        return settings.save(draft);
    }

    @PostMapping("/test")
    public AiSettings.TestResult test() {
        return models.test();
    }
}
