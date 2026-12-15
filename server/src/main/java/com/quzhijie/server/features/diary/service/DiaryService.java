package com.quzhijie.server.features.diary.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.quzhijie.server.features.diary.dto.DiaryDraft;
import com.quzhijie.server.features.diary.dto.DiaryResponse;
import com.quzhijie.server.features.diary.entity.DiaryEntry;
import com.quzhijie.server.features.diary.mapper.DiaryMapper;
import com.quzhijie.server.features.files.enums.FilePurpose;
import com.quzhijie.server.features.files.service.StoredFileService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DiaryService {
    // Keep the two diary media tokens in sync with diaryMedia.js. Other text stays literal.
    private static final Pattern IMAGE = Pattern.compile(
            "!\\[(?:[^\\[\\]\\\\\\r\\n]|\\\\[\\\\\\[\\]]){0,120}\\]\\(diary-(?:photo|sticker):([0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12})\\)");
    private final DiaryMapper mapper;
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

    public StoredFileService.FileContent publishedImage(LocalDate date, String fileId) {
        if (!imageIds(read(date).body()).contains(fileId)) throw missing();
        return files.content(fileId, false, true, FilePurpose.DIARY_IMAGE);
    }

    public List<DiaryResponse.PublicSummary> published() {
        return mapper.selectList(Wrappers.<DiaryEntry>lambdaQuery()
                .select(DiaryEntry::getEntryDate, DiaryEntry::getTitle)
                .eq(DiaryEntry::getStatus, "published")
                .orderByDesc(DiaryEntry::getEntryDate)).stream()
                .map(e -> new DiaryResponse.PublicSummary(e.getEntryDate(), e.getTitle())).toList();
    }

    public DiaryResponse.Published read(LocalDate date) {
        var entry = mapper.selectOne(Wrappers.<DiaryEntry>lambdaQuery()
                .eq(DiaryEntry::getEntryDate, date).eq(DiaryEntry::getStatus, "published"));
        if (entry == null) throw missing();
        return new DiaryResponse.Published(date, entry.getTitle(), entry.getBody());
    }

    public List<DiaryResponse.Summary> list() {
        return mapper.selectList(Wrappers.<DiaryEntry>lambdaQuery()
                .select(DiaryEntry::getEntryDate, DiaryEntry::getTitle, DiaryEntry::getStatus)
                .orderByDesc(DiaryEntry::getEntryDate)).stream()
                .map(e -> new DiaryResponse.Summary(e.getEntryDate(), e.getTitle(), e.getStatus())).toList();
    }

    public DiaryResponse detail(LocalDate date) {
        var entry = mapper.selectById(date);
        if (entry == null) throw missing();
        return DiaryResponse.from(entry);
    }

    @Transactional
    public DiaryResponse save(LocalDate date, DiaryDraft draft) {
        if (date.getYear() < 1000 || date.getYear() > 9999) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "日记日期不合法");
        }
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
            return DiaryResponse.from(entry);
        }
        int changed = mapper.update(Wrappers.<DiaryEntry>lambdaUpdate()
                .eq(DiaryEntry::getEntryDate, date)
                .eq(DiaryEntry::getRevision, draft.revision())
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
