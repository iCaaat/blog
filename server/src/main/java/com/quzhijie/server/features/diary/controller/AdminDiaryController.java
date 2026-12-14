package com.quzhijie.server.features.diary.controller;

import com.quzhijie.server.features.diary.dto.DiaryDraft;
import com.quzhijie.server.features.diary.dto.DiaryResponse;
import com.quzhijie.server.features.diary.service.DiaryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/diary")
public class AdminDiaryController {
    private final DiaryService diary;

    @GetMapping
    public List<DiaryResponse.Summary> list() {
        return diary.list();
    }

    @GetMapping("/{date}")
    public DiaryResponse detail(@PathVariable LocalDate date) {
        return diary.detail(date);
    }

    @PutMapping("/{date}")
    public DiaryResponse save(@PathVariable LocalDate date, @Valid @RequestBody DiaryDraft draft) {
        return diary.save(date, draft);
    }

    @PostMapping("/{date}/publish")
    public DiaryResponse publish(@PathVariable LocalDate date, @RequestParam @Positive int revision) {
        return diary.setPublished(date, revision, true);
    }

    @PostMapping("/{date}/unpublish")
    public DiaryResponse unpublish(@PathVariable LocalDate date, @RequestParam @Positive int revision) {
        return diary.setPublished(date, revision, false);
    }
}
