package com.quzhijie.server.features.health.dto;

import com.quzhijie.server.features.files.enums.FilePurpose;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class MedicineCatalog {
    private MedicineCatalog() {}

    public enum AttachmentKind {
        IMAGE(FilePurpose.HEALTH_MEDICINE_IMAGE),
        LEAFLET(FilePurpose.HEALTH_MEDICINE_LEAFLET);

        private final FilePurpose purpose;

        AttachmentKind(FilePurpose purpose) {
            this.purpose = purpose;
        }

        public FilePurpose purpose() {
            return purpose;
        }

        public static AttachmentKind fromPath(String value) {
            return switch (value) {
                case "image" -> IMAGE;
                case "leaflet" -> LEAFLET;
                default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "附件类型不存在");
            };
        }
    }

    public record Draft(@NotBlank @Size(max = 200) String name,
                        @Size(max = 160) String specification,
                        @Size(max = 200) String manufacturer,
                        @Size(max = 120) String defaultDosage,
                        @Size(max = 120) String defaultFrequency,
                        @Size(max = 2000) String notes,
                        @NotNull Boolean active,
                        @NotNull @Min(0) @Max(Integer.MAX_VALUE - 1) Integer revision) {}

    public record Entry(String id, String name, String specification, String manufacturer,
                        String defaultDosage, String defaultFrequency, String notes, boolean active,
                        String imageFileId, String leafletFileId, int revision) {
        public String attachmentId(AttachmentKind kind) {
            return kind == AttachmentKind.IMAGE ? imageFileId : leafletFileId;
        }
    }

    public record Attachment(String id, String name, String contentType, long sizeBytes) {}

    public record Item(String id, String name, String specification, String manufacturer,
                       String defaultDosage, String defaultFrequency, String notes, boolean active,
                       Attachment image, Attachment leaflet, int revision) {}

    public record Choice(String id, String name, String specification, String manufacturer,
                         String defaultDosage, String defaultFrequency, String notes,
                         Attachment image, Attachment leaflet) {}
}
