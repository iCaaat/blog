package com.quzhijie.server.features.health.service;

import com.quzhijie.server.features.files.entity.StoredFile;
import com.quzhijie.server.features.files.service.StoredFileService;
import com.quzhijie.server.features.health.dto.MedicineCatalog;
import com.quzhijie.server.features.health.mapper.MedicineCatalogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class MedicineCatalogService {
    private final MedicineCatalogMapper medicines;
    private final StoredFileService files;

    public List<MedicineCatalog.Item> adminList() {
        var entries = medicines.list(false);
        var attachments = attachmentFiles(entries);
        return entries.stream().map(entry -> item(entry, attachments)).toList();
    }

    public List<MedicineCatalog.Choice> activeChoices() {
        var entries = medicines.list(true);
        var attachments = attachmentFiles(entries);
        return entries.stream().map(entry -> new MedicineCatalog.Choice(entry.id(), entry.name(),
                entry.specification(), entry.manufacturer(), entry.defaultDosage(), entry.defaultFrequency(),
                entry.notes(), attachment(attachments.get(entry.imageFileId())), attachment(attachments.get(entry.leafletFileId())))).toList();
    }

    public MedicineCatalog.Entry requireActive(String id) {
        var entry = medicines.find(id);
        if (entry == null || !entry.active()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择已启用的药品");
        }
        return entry;
    }

    public MedicineCatalog.Item save(String id, MedicineCatalog.Draft draft) {
        var existing = medicines.find(id);
        var entry = new MedicineCatalog.Entry(id, draft.name().strip(), optional(draft.specification()),
                optional(draft.manufacturer()), optional(draft.defaultDosage()), optional(draft.defaultFrequency()),
                optional(draft.notes()), draft.active(),
                existing == null ? null : existing.imageFileId(), existing == null ? null : existing.leafletFileId(),
                draft.revision() + 1);
        if (draft.revision() == 0) {
            try {
                medicines.insert(entry);
            } catch (DuplicateKeyException duplicate) {
                if (!entry.equals(medicines.find(id))) throw conflict();
            }
        } else if (medicines.update(entry, draft.revision()) == 0 && !entry.equals(medicines.find(id))) {
            if (existing == null) throw missing();
            throw conflict();
        }
        return detail(id);
    }

    public MedicineCatalog.Item upload(String id, MedicineCatalog.AttachmentKind kind, int revision,
                                       String name, long size, InputStream input) {
        var current = requireRevision(id, revision);
        var uploaded = files.upload(name, null, kind.purpose(), size, input);
        try {
            updateAttachment(id, kind, uploaded.getId(), revision);
        } catch (RuntimeException failure) {
            cleanupUnlinked(uploaded.getId());
            throw failure;
        }
        cleanupUnlinked(current.attachmentId(kind));
        return detail(id);
    }

    public MedicineCatalog.Item removeAttachment(String id, MedicineCatalog.AttachmentKind kind, int revision) {
        var current = requireRevision(id, revision);
        String previous = current.attachmentId(kind);
        if (previous != null) {
            updateAttachment(id, kind, null, revision);
            cleanupUnlinked(previous);
        }
        return detail(id);
    }

    public StoredFileService.FileContent attachmentContent(String id, MedicineCatalog.AttachmentKind kind) {
        String fileId = require(id).attachmentId(kind);
        if (fileId == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "该药品暂无附件");
        return files.content(fileId, false, kind == MedicineCatalog.AttachmentKind.IMAGE, kind.purpose());
    }

    private void updateAttachment(String id, MedicineCatalog.AttachmentKind kind, String fileId, int revision) {
        int changed = kind == MedicineCatalog.AttachmentKind.IMAGE
                ? medicines.setImage(id, fileId, revision) : medicines.setLeaflet(id, fileId, revision);
        if (changed != 1) throw conflict();
    }

    private void cleanupUnlinked(String fileId) {
        if (fileId == null) return;
        try {
            if (medicines.references(fileId) == 0) files.deleteMedicineAttachment(fileId);
        } catch (RuntimeException failure) {
            // Keep a possibly referenced file if the database result cannot be confirmed.
            log.warn("药品附件 {} 的清理未完成", fileId, failure);
        }
    }

    private MedicineCatalog.Item detail(String id) {
        var entry = require(id);
        return item(entry, attachmentFiles(List.of(entry)));
    }

    private MedicineCatalog.Entry require(String id) {
        var entry = medicines.find(id);
        if (entry == null) throw missing();
        return entry;
    }

    private MedicineCatalog.Entry requireRevision(String id, int revision) {
        var entry = require(id);
        if (entry.revision() != revision) throw conflict();
        return entry;
    }

    private Map<String, StoredFile> attachmentFiles(List<MedicineCatalog.Entry> entries) {
        var ids = new HashSet<String>();
        for (var entry : entries) {
            if (entry.imageFileId() != null) ids.add(entry.imageFileId());
            if (entry.leafletFileId() != null) ids.add(entry.leafletFileId());
        }
        // HashMap allows lookup by null when a medicine has no attachment.
        return new java.util.HashMap<>(files.findActive(ids));
    }

    private MedicineCatalog.Item item(MedicineCatalog.Entry entry, Map<String, StoredFile> attachments) {
        return new MedicineCatalog.Item(entry.id(), entry.name(), entry.specification(), entry.manufacturer(),
                entry.defaultDosage(), entry.defaultFrequency(), entry.notes(), entry.active(),
                attachment(attachments.get(entry.imageFileId())), attachment(attachments.get(entry.leafletFileId())), entry.revision());
    }

    private MedicineCatalog.Attachment attachment(StoredFile file) {
        return file == null ? null : new MedicineCatalog.Attachment(file.getId(), file.getOriginalName(),
                file.getContentType(), file.getSizeBytes());
    }

    private String optional(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "药品已被修改，请刷新后重试");
    }

    private ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "药品不存在");
    }
}
