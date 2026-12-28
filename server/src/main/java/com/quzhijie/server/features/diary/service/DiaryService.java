package com.quzhijie.server.features.diary.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.quzhijie.server.features.diary.dto.DiaryDraft;
import com.quzhijie.server.features.diary.dto.DiaryResponse;
import com.quzhijie.server.features.diary.dto.DiaryWeather;
import com.quzhijie.server.features.diary.dto.NoteDraft;
import com.quzhijie.server.features.diary.entity.DiaryEntry;
import com.quzhijie.server.features.diary.entity.DiaryNote;
import com.quzhijie.server.features.diary.mapper.DiaryMapper;
import com.quzhijie.server.features.diary.mapper.DiaryNoteMapper;
import com.quzhijie.server.features.diary.mapper.DiaryWeatherMapper;
import com.quzhijie.server.features.files.enums.FilePurpose;
import com.quzhijie.server.features.files.service.StoredFileService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DiaryService {
    // Keep the two diary media tokens in sync with diaryMedia.js. Other text stays literal.
    private static final Pattern IMAGE = Pattern.compile(
            "!\\[(?:[^\\[\\]\\\\\\r\\n]|\\\\[\\\\\\[\\]]){0,120}\\]\\(diary-(?:photo|sticker):([0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12})(?:\\?style=[a-z-]{1,20})?\\)");
    private final DiaryMapper mapper;
    private final DiaryNoteMapper notes;
    private final DiaryWeatherMapper weather;
    private final StoredFileService files;

    private Set<String> imageIds(String body) {
        return IMAGE.matcher(body).results().map(match -> match.group(1)).collect(Collectors.toSet());
    }

    private void requireImages(String body) {
        var ids = imageIds(body);
        var active = files.findActive(ids);
        if (ids.size() != active.size() || active.values().stream().anyMatch(file ->
                !FilePurpose.DIARY_IMAGE.name().equals(file.getPurpose()) || !file.getContentType().startsWith("image/"))) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "正文中的图片已不可用，请移除引用或重新上传");
        }
    }

    @Transactional(readOnly = true)
    public StoredFileService.FileContent publishedImage(LocalDate date, String fileId) {
        var day = read(date);
        if (!imageIds(day.body()).contains(fileId) && day.notes().stream()
                .noneMatch(note -> imageIds(note.body()).contains(fileId))) throw missing();
        return files.content(fileId, false, true, FilePurpose.DIARY_IMAGE);
    }

    public List<DiaryResponse.PublicSummary> published() {
        return mapper.publicIndex();
    }

    private List<DiaryNote> notesFor(LocalDate date, boolean publishedOnly) {
        return notes.selectList(Wrappers.<DiaryNote>lambdaQuery()
                .eq(DiaryNote::getEntryDate, date)
                .eq(publishedOnly, DiaryNote::getStatus, "published")
                .orderByAsc(DiaryNote::getRecordedAt, DiaryNote::getId))
                .stream()
                .sorted(Comparator.comparing((DiaryNote note) -> note.getRecordedAt().toLocalTime())
                        .thenComparing(DiaryNote::getRecordedAt)
                        .thenComparing(DiaryNote::getId))
                .toList();
    }

    @Transactional(readOnly = true)
    public DiaryResponse.Published read(LocalDate date) {
        var entry = mapper.selectById(date);
        if (entry == null) throw missing();
        var visible = notesFor(date, true).stream().map(DiaryResponse.PublicNote::from).toList();
        boolean legacyPublished = entry.getStatus().equals("published");
        if (!legacyPublished && visible.isEmpty()) throw missing();
        String title = legacyPublished || entry.getBody().isEmpty() ? entry.getTitle() : "";
        var snapshot = weather.find(date);
        return new DiaryResponse.Published(date, title, legacyPublished ? entry.getBody() : "", visible,
                weatherEffect(snapshot), DiaryResponse.ReadingWeather.from(snapshot));
    }

    // The visual effect uses a fixed category, independent of the displayed description.
    private static String weatherEffect(DiaryWeather snapshot) {
        if (snapshot == null) return null;
        if (snapshot.weatherCode() != null) {
            return switch (snapshot.weatherCode()) {
                case 0, 1 -> "sun";
                case 2, 3 -> "cloud";
                case 45, 48 -> "fog";
                case 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82, 95, 96, 99 -> "rain";
                case 71, 73, 75, 77, 85, 86 -> "snow";
                default -> null;
            };
        }
        String text = snapshot.description();
        if (text.contains("雪")) return "snow";
        if (text.contains("雨")) return "rain";
        if (text.contains("雾")) return "fog";
        if (text.contains("阴") || text.contains("云")) return "cloud";
        if (text.contains("晴")) return "sun";
        return null;
    }

    public List<DiaryResponse.Summary> list() {
        return mapper.adminIndex();
    }

    public DiaryResponse detail(LocalDate date) {
        var entry = mapper.selectById(date);
        if (entry == null) throw missing();
        return new DiaryResponse(date, entry.getTitle(), entry.getBody(), entry.getStatus(), entry.getRevision(),
                notesFor(date, false).stream().map(DiaryResponse.Note::from).toList(), weather.find(date));
    }

    @Transactional
    public DiaryWeather saveWeather(LocalDate date, DiaryWeather snapshot) {
        if (mapper.lockDay(date) == null) throw missing();
        writeWeather(date, snapshot);
        return weather.find(date);
    }

    private void writeWeather(LocalDate date, DiaryWeather snapshot) {
        if (snapshot.lowTemp().compareTo(snapshot.highTemp()) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "最低气温不能高于最高气温");
        }
        String version = UUID.randomUUID().toString().replace("-", "");
        if (snapshot.version() == null) {
            try {
                weather.insert(date, snapshot, version);
            } catch (DuplicateKeyException duplicate) {
                throw conflict();
            }
        } else if (weather.update(date, snapshot, version) != 1) throw conflict();
    }

    @Transactional
    public void clearWeather(LocalDate date, String version) {
        if (mapper.lockDay(date) == null || weather.delete(date, version) != 1) throw conflict();
    }

    private void validateDate(LocalDate date) {
        if (date.getYear() < 1000 || date.getYear() > 9999) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "日记日期不合法");
        }
    }

    @Transactional
    public DiaryResponse saveNote(LocalDate date, String id, NoteDraft draft) {
        validateDate(date);
        // Serialize creation of the day and changes to its shared title.
        mapper.ensureDay(date);
        if (draft.weather() != null) {
            if (draft.weather().version() != null || draft.revision() != 0) throw conflict();
            writeWeather(date, draft.weather());
        }
        requireImages(draft.body());
        if (draft.title() != null) {
            if (draft.titleRevision() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            int expected = Math.max(1, draft.titleRevision());
            int changed = mapper.update(Wrappers.<DiaryEntry>lambdaUpdate()
                    .eq(DiaryEntry::getEntryDate, date).eq(DiaryEntry::getBody, "")
                    .eq(DiaryEntry::getRevision, expected)
                    .set(DiaryEntry::getTitle, draft.title().strip()).set(DiaryEntry::getRevision, expected + 1));
            if (changed != 1) throw conflict();
        }
        String status = draft.publish() ? "published" : "draft";
        if (draft.revision() == 0) {
            var note = new DiaryNote();
            note.setId(id);
            note.setEntryDate(date);
            LocalTime time = draft.time() != null
                    ? draft.time().truncatedTo(ChronoUnit.MINUTES)
                    : LocalTime.now(ZoneId.of("Asia/Shanghai"));
            note.setRecordedAt(date.atTime(time));
            note.setBody(draft.body());
            note.setStatus(status);
            note.setRevision(1);
            try {
                notes.insert(note);
            } catch (DuplicateKeyException duplicate) {
                throw conflict();
            }
        } else {
            var update = Wrappers.<DiaryNote>lambdaUpdate()
                    .eq(DiaryNote::getId, id).eq(DiaryNote::getEntryDate, date)
                    .eq(DiaryNote::getRevision, draft.revision()).eq(DiaryNote::getStatus, "draft")
                    .set(DiaryNote::getBody, draft.body()).set(DiaryNote::getStatus, status)
                    .set(DiaryNote::getRevision, draft.revision() + 1);
            if (draft.time() != null) {
                update.set(DiaryNote::getRecordedAt, date.atTime(draft.time().truncatedTo(ChronoUnit.MINUTES)));
            }
            int changed = notes.update(update);
            if (changed != 1) throw conflict();
        }
        return detail(date);
    }

    @Transactional
    public Optional<DiaryResponse> deleteDraft(LocalDate date, String id, int revision) {
        validateDate(date);
        // Serialize removal of the last item with other deletions and saveNote's ensureDay.
        if (mapper.lockDay(date) == null) throw conflict();
        int changed;
        if ("legacy".equals(id)) {
            // Without a legacy body the title becomes visible to readers of public notes.
            changed = mapper.update(Wrappers.<DiaryEntry>lambdaUpdate()
                    .eq(DiaryEntry::getEntryDate, date).ne(DiaryEntry::getBody, "")
                    .eq(DiaryEntry::getRevision, revision).eq(DiaryEntry::getStatus, "draft")
                    .set(DiaryEntry::getTitle, "").set(DiaryEntry::getBody, "")
                    .set(DiaryEntry::getRevision, revision + 1));
        } else {
            changed = notes.delete(Wrappers.<DiaryNote>lambdaQuery()
                    .eq(DiaryNote::getEntryDate, date).eq(DiaryNote::getId, id)
                    .eq(DiaryNote::getRevision, revision).eq(DiaryNote::getStatus, "draft"));
        }
        if (changed != 1) throw conflict();
        var day = detail(date);
        if (!day.body().isEmpty() || !day.notes().isEmpty()) return Optional.of(day);
        mapper.deleteById(date);
        return Optional.empty();
    }

    @Transactional
    public DiaryResponse withdrawNote(LocalDate date, String id, int revision) {
        int changed = notes.update(Wrappers.<DiaryNote>lambdaUpdate()
                .eq(DiaryNote::getId, id).eq(DiaryNote::getEntryDate, date)
                .eq(DiaryNote::getRevision, revision).eq(DiaryNote::getStatus, "published")
                .set(DiaryNote::getStatus, "draft").set(DiaryNote::getRevision, revision + 1));
        if (changed != 1) throw conflict();
        return detail(date);
    }

    @Transactional
    public DiaryResponse save(LocalDate date, DiaryDraft draft) {
        validateDate(date);
        requireImages(draft.body());
        if (draft.revision() == 0) {
            var entry = new DiaryEntry();
            entry.setEntryDate(date);
            entry.setTitle(draft.title().strip());
            entry.setBody(draft.body());
            entry.setStatus("draft");
            entry.setRevision(1);
            try {
                mapper.insert(entry);
            } catch (DuplicateKeyException duplicate) {
                throw conflict();
            }
            return detail(date);
        }
        int changed = mapper.update(Wrappers.<DiaryEntry>lambdaUpdate()
                .eq(DiaryEntry::getEntryDate, date)
                .eq(DiaryEntry::getRevision, draft.revision())
                .ne(DiaryEntry::getBody, "")
                .eq(DiaryEntry::getStatus, "draft")
                .set(DiaryEntry::getTitle, draft.title().strip())
                .set(DiaryEntry::getBody, draft.body())
                .set(DiaryEntry::getRevision, draft.revision() + 1));
        if (changed != 1) throw conflict();
        return detail(date);
    }

    @Transactional
    public DiaryResponse setPublished(LocalDate date, int revision, boolean publish) {
        if (publish) requireImages(detail(date).body());
        int changed = mapper.update(Wrappers.<DiaryEntry>lambdaUpdate()
                .eq(DiaryEntry::getEntryDate, date)
                .eq(DiaryEntry::getRevision, revision)
                .ne(DiaryEntry::getBody, "")
                .eq(DiaryEntry::getStatus, publish ? "draft" : "published")
                .set(DiaryEntry::getStatus, publish ? "published" : "draft")
                .set(DiaryEntry::getRevision, revision + 1));
        if (changed != 1) throw conflict();
        return detail(date);
    }

    private ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "日记不存在");
    }

    private ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "该日期的日记已存在或已更新，请先复制未保存的文字，再重新加载。");
    }
}
