package com.quzhijie.server.features.health.controller;

import com.quzhijie.server.features.health.dto.MedicineCatalog;
import com.quzhijie.server.features.health.service.MedicineCatalogService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/health/medicines")
public class AdminMedicineController {
    private final MedicineCatalogService catalog;

    @GetMapping
    public List<MedicineCatalog.Item> list() {
        return catalog.adminList();
    }

    @PutMapping("/{id}")
    public MedicineCatalog.Item save(@PathVariable UUID id, @Valid @RequestBody MedicineCatalog.Draft draft) {
        return catalog.save(id.toString(), draft);
    }

    @PostMapping(path = "/{id}/attachments/{kind}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MedicineCatalog.Item upload(@PathVariable UUID id, @PathVariable String kind,
                                       @RequestParam @Min(1) int revision, @RequestPart MultipartFile file) {
        try (var content = file.getInputStream()) {
            return catalog.upload(id.toString(), MedicineCatalog.AttachmentKind.fromPath(kind), revision,
                    file.getOriginalFilename(), file.getSize(), content);
        } catch (IOException failure) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "上传内容暂时无法读取", failure);
        }
    }

    @DeleteMapping("/{id}/attachments/{kind}")
    public MedicineCatalog.Item remove(@PathVariable UUID id, @PathVariable String kind,
                                       @RequestParam @Min(1) int revision) {
        return catalog.removeAttachment(id.toString(), MedicineCatalog.AttachmentKind.fromPath(kind), revision);
    }
}
