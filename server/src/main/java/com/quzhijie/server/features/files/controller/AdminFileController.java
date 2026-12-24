package com.quzhijie.server.features.files.controller;

import com.quzhijie.server.features.files.dto.FileItem;
import com.quzhijie.server.features.files.dto.FilePage;
import com.quzhijie.server.features.files.entity.FileFolder;
import com.quzhijie.server.features.files.enums.FilePurpose;
import com.quzhijie.server.features.files.enums.FileVisibility;
import com.quzhijie.server.features.files.service.FileFolderService;
import com.quzhijie.server.features.files.service.FileIconService;
import com.quzhijie.server.features.files.service.StoredFileService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin")
public class AdminFileController {
    private final StoredFileService files;
    private final FileFolderService folders;
    private final FileIconService icons;

    @GetMapping("/file-folders")
    public List<FileFolder> folders(@RequestParam(required = false) UUID parentId) {
        return folders.children(folderId(parentId));
    }

    @PostMapping("/file-folders")
    @ResponseStatus(HttpStatus.CREATED)
    public FileFolder createFolder(@Valid @RequestBody CreateFolder request) {
        return folders.create(folderId(request.parentId()), request.name());
    }

    @GetMapping("/file-folders/{id}/path")
    public List<FileFolder> folderPath(@PathVariable UUID id) {
        return folders.path(id.toString());
    }

    @PatchMapping("/file-folders/{id}/name")
    public FileFolder renameFolder(@PathVariable UUID id, @Valid @RequestBody RenameFile request) {
        return folders.rename(id.toString(), request.name());
    }

    @PatchMapping("/file-folders/{id}/parent")
    public FileFolder moveFolder(@PathVariable UUID id, @RequestBody MoveFolder request) {
        return folders.move(id.toString(), folderId(request.parentId()));
    }

    @DeleteMapping("/file-folders/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEmptyFolder(@PathVariable UUID id) {
        folders.deleteEmpty(id.toString());
    }

    @GetMapping("/files")
    public FilePage list(@RequestParam(required = false) UUID folderId,
                         @RequestParam(required = false) String q,
                         @RequestParam(required = false) FilePurpose purpose,
                         @RequestParam(defaultValue = "1") int page,
                         @RequestParam(defaultValue = "20") int size) {
        return files.list(folderId(folderId), q, purpose, page, size);
    }

    @PostMapping(value = "/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public FileItem upload(@RequestPart MultipartFile file,
                           @RequestParam(required = false) UUID folderId,
                           @RequestParam(defaultValue = "GENERAL") FilePurpose purpose) {
        if (FilePurpose.isMedicineAttachment(purpose.name())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请在药品管理中上传附件");
        }
        try (var input = file.getInputStream()) {
            var uploaded = files.upload(file.getOriginalFilename(), folderId(folderId), purpose, file.getSize(), input);
            icons.get(uploaded);
            return FileItem.from(uploaded);
        } catch (IOException failure) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "上传内容暂时无法读取", failure);
        }
    }

    @GetMapping("/files/{id}")
    public FileItem detail(@PathVariable UUID id) {
        return FileItem.from(files.find(id.toString(), false));
    }

    @GetMapping("/files/{id}/icon")
    public ResponseEntity<byte[]> icon(@PathVariable UUID id) {
        byte[] png = icons.get(files.find(id.toString(), false));
        if (png == null) return ResponseEntity.notFound().cacheControl(CacheControl.noStore()).build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_PNG).body(png);
    }

    @PatchMapping("/files/{id}/name")
    public FileItem rename(@PathVariable UUID id, @Valid @RequestBody RenameFile request) {
        return FileItem.from(files.rename(id.toString(), request.name()));
    }

    @PatchMapping("/files/{id}/folder")
    public FileItem move(@PathVariable UUID id, @RequestBody MoveFile request) {
        return FileItem.from(files.move(id.toString(), folderId(request.folderId())));
    }

    @PatchMapping("/files/{id}/visibility")
    public FileItem visibility(@PathVariable UUID id, @Valid @RequestBody ChangeVisibility request) {
        return FileItem.from(files.setVisibility(id.toString(), request.visibility()));
    }

    @DeleteMapping("/files/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        files.delete(id.toString());
    }

    private static String folderId(UUID id) {
        return id == null ? null : id.toString();
    }

    public record CreateFolder(UUID parentId, @NotBlank @Size(max = 255) String name) {
    }

    public record MoveFolder(UUID parentId) {
    }

    public record RenameFile(@NotBlank @Size(max = 255) String name) {
    }

    public record MoveFile(UUID folderId) {
    }

    public record ChangeVisibility(@NotNull FileVisibility visibility) {
    }
}
