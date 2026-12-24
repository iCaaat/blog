package com.quzhijie.server.features.files.controller;

import com.quzhijie.server.features.blog.service.ArticleImageService;
import com.quzhijie.server.features.diary.service.DiaryService;
import com.quzhijie.server.features.files.service.StoredFileService;
import com.quzhijie.server.features.health.dto.MedicineCatalog;
import com.quzhijie.server.features.health.service.MedicineCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRange;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class FileContentController {
    private final StoredFileService files;
    private final ArticleImageService articleImages;
    private final DiaryService diaries;
    private final MedicineCatalogService medicines;

    // The HEALTH passcode is checked in both SecurityConfig and the MVC interceptor.
    @GetMapping("/api/health/medicines/{id}/attachments/{kind}")
    public ResponseEntity<Resource> medicineAttachment(@PathVariable UUID id, @PathVariable String kind,
            @RequestHeader(name = HttpHeaders.RANGE, required = false) String range) {
        var attachment = MedicineCatalog.AttachmentKind.fromPath(kind);
        return get(medicines.attachmentContent(id.toString(), attachment),
                attachment == MedicineCatalog.AttachmentKind.IMAGE ? "preview" : "download", range);
    }

    @RequestMapping(path = "/api/health/medicines/{id}/attachments/{kind}", method = RequestMethod.HEAD)
    public ResponseEntity<Void> medicineAttachmentHead(@PathVariable UUID id, @PathVariable String kind) {
        var attachment = MedicineCatalog.AttachmentKind.fromPath(kind);
        return head(medicines.attachmentContent(id.toString(), attachment),
                attachment == MedicineCatalog.AttachmentKind.IMAGE ? "preview" : "download");
    }

    @GetMapping("/api/diary/{date}/images/{id}")
    public ResponseEntity<Resource> diaryImage(@PathVariable LocalDate date, @PathVariable UUID id,
                                               @RequestHeader(name = HttpHeaders.RANGE, required = false) String range) {
        return get(diaries.publishedImage(date, id.toString()), "preview", range);
    }

    @RequestMapping(path = "/api/diary/{date}/images/{id}", method = RequestMethod.HEAD)
    public ResponseEntity<Void> diaryImageHead(@PathVariable LocalDate date, @PathVariable UUID id) {
        return head(diaries.publishedImage(date, id.toString()), "preview");
    }

    @GetMapping("/api/admin/files/{id}/{operation:download|preview}")
    public ResponseEntity<Resource> privateFile(@PathVariable UUID id, @PathVariable String operation,
                                                @RequestHeader(name = HttpHeaders.RANGE, required = false) String range) {
        return get(files.content(id.toString(), false, operation.equals("preview")), operation, range);
    }

    @GetMapping("/api/files/{id}/{operation:download|preview}")
    public ResponseEntity<Resource> publicFile(@PathVariable UUID id, @PathVariable String operation,
                                               @RequestHeader(name = HttpHeaders.RANGE, required = false) String range) {
        return get(files.content(id.toString(), true, operation.equals("preview")), operation, range);
    }

    @RequestMapping(path = "/api/admin/files/{id}/{operation:download|preview}", method = RequestMethod.HEAD)
    public ResponseEntity<Void> privateHead(@PathVariable UUID id, @PathVariable String operation) {
        return head(files.content(id.toString(), false, operation.equals("preview")), operation);
    }

    @RequestMapping(path = "/api/files/{id}/{operation:download|preview}", method = RequestMethod.HEAD)
    public ResponseEntity<Void> publicHead(@PathVariable UUID id, @PathVariable String operation) {
        return head(files.content(id.toString(), true, operation.equals("preview")), operation);
    }

    @GetMapping("/api/posts/{slug}/images/{id}")
    public ResponseEntity<Resource> articleImage(@PathVariable String slug, @PathVariable UUID id,
                                                 @RequestHeader(name = HttpHeaders.RANGE, required = false) String range) {
        return get(articleImages.publishedImage(slug, id.toString()), "preview", range);
    }

    @RequestMapping(path = "/api/posts/{slug}/images/{id}", method = RequestMethod.HEAD)
    public ResponseEntity<Void> articleImageHead(@PathVariable String slug, @PathVariable UUID id) {
        return head(articleImages.publishedImage(slug, id.toString()), "preview");
    }

    private ResponseEntity<Resource> get(StoredFileService.FileContent content, String operation, String range) {
        if (range != null) {
            long size = content.file().getSizeBytes();
            try {
                var ranges = HttpRange.parseRanges(range);
                if (ranges.size() != 1 || ranges.get(0).getRangeStart(size) >= size) {
                    return unsatisfiable(size);
                }
            } catch (IllegalArgumentException invalid) {
                return unsatisfiable(size);
            }
        }
        // Spring MVC converts the Resource to a streamed ResourceRegion for Range requests.
        return response(content, operation).body(content.resource());
    }

    private ResponseEntity<Resource> unsatisfiable(long size) {
        return ResponseEntity.status(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE)
                .cacheControl(CacheControl.noStore()).header(HttpHeaders.CONTENT_RANGE, "bytes */" + size).build();
    }

    private ResponseEntity<Void> head(StoredFileService.FileContent content, String operation) {
        return response(content, operation).contentLength(content.file().getSizeBytes()).build();
    }

    private ResponseEntity.BodyBuilder response(StoredFileService.FileContent content, String operation) {
        boolean inline = operation.equals("preview");
        var disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(content.file().getOriginalName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("Content-Security-Policy", "sandbox")
                .contentType(inline ? MediaType.parseMediaType(content.file().getContentType())
                        : MediaType.APPLICATION_OCTET_STREAM);
    }
}
