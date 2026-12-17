package com.quzhijie.server.features.diary.dto;

import com.quzhijie.server.features.diary.entity.DiaryNote;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;

public record DiaryResponse(LocalDate date, String title, String body, String status, int revision,
                            List<Note> notes, DiaryWeather weather) {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    public record Note(String id, String time, String body, String status, int revision) {
        public static Note from(DiaryNote note) {
            return new Note(note.getId(), TIME.format(note.getRecordedAt()), note.getBody(), note.getStatus(), note.getRevision());
        }
    }

    public record PublicNote(String time, String body) {
        public static PublicNote from(DiaryNote note) {
            return new PublicNote(TIME.format(note.getRecordedAt()), note.getBody());
        }
    }

    public record Summary(LocalDate date, String title, String status) {}
    public record PublicSummary(LocalDate date, String title) {}
    public record ReadingWeather(String city, String description, BigDecimal lowTemp, BigDecimal highTemp) {
        public static ReadingWeather from(DiaryWeather snapshot) {
            return snapshot == null ? null : new ReadingWeather(snapshot.city(), snapshot.description(),
                    snapshot.lowTemp(), snapshot.highTemp());
        }
    }
    public record Published(LocalDate date, String title, String body, List<PublicNote> notes,
                            String weatherEffect, ReadingWeather weather) {}
}
