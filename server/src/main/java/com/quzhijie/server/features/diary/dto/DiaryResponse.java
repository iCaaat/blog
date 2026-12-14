package com.quzhijie.server.features.diary.dto;

import com.quzhijie.server.features.diary.entity.DiaryEntry;
import java.time.LocalDate;

public record DiaryResponse(LocalDate date, String title, String body, String status, int revision) {
    public static DiaryResponse from(DiaryEntry entry) {
        return new DiaryResponse(entry.getEntryDate(), entry.getTitle(), entry.getBody(),
                entry.getStatus(), entry.getRevision());
    }

    public record Summary(LocalDate date, String title, String status) {}
    public record PublicSummary(LocalDate date, String title) {}
    public record Published(LocalDate date, String title, String body) {}
}
