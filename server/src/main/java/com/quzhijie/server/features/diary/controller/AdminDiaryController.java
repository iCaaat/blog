package com.quzhijie.server.features.diary.controller;

import com.quzhijie.server.features.diary.dto.DiaryDraft;
import com.quzhijie.server.features.diary.dto.DiaryResponse;
import com.quzhijie.server.features.diary.dto.DiaryWeather;
import com.quzhijie.server.features.diary.dto.NoteDraft;
import com.quzhijie.server.features.diary.service.DiaryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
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

    @PutMapping("/{date}/weather")
    public DiaryWeather saveWeather(@PathVariable LocalDate date, @Valid @RequestBody DiaryWeather snapshot) {
        return diary.saveWeather(date, snapshot);
    }

    @DeleteMapping("/{date}/weather")
    public ResponseEntity<Void> clearWeather(@PathVariable LocalDate date, @RequestParam String version) {
        diary.clearWeather(date, version);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{date}/notes/{id:[0-9a-f]{32}}")
    public DiaryResponse saveNote(@PathVariable LocalDate date, @PathVariable String id,
                                  @Valid @RequestBody NoteDraft draft) {
        return diary.saveNote(date, id, draft);
    }

    @DeleteMapping("/{date}/notes/{id:legacy|[0-9a-f]{32}}")
    public ResponseEntity<DiaryResponse> deleteDraft(@PathVariable LocalDate date, @PathVariable String id,
                                                     @RequestParam @Positive int revision) {
        return diary.deleteDraft(date, id, revision)
                .map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/{date}/notes/{id:[0-9a-f]{32}}/unpublish")
    public DiaryResponse withdrawNote(@PathVariable LocalDate date, @PathVariable String id,
                                      @RequestParam @Positive int revision) {
        return diary.withdrawNote(date, id, revision);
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
