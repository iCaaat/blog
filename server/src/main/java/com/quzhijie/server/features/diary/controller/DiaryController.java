package com.quzhijie.server.features.diary.controller;

import com.quzhijie.server.features.diary.dto.DiaryResponse;
import com.quzhijie.server.features.diary.service.DiaryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/diary")
public class DiaryController {
    private final DiaryService diary;

    @GetMapping
    public List<DiaryResponse.PublicSummary> list() {
        return diary.published();
    }

    @GetMapping("/{date}")
    public DiaryResponse.Published read(@PathVariable LocalDate date) {
        return diary.read(date);
    }
}
