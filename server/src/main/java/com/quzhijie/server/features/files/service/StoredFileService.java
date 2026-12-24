package com.quzhijie.server.features.files.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.quzhijie.server.features.files.dto.FilePage;
import com.quzhijie.server.features.files.entity.StoredFile;
import com.quzhijie.server.features.files.enums.FilePurpose;
import com.quzhijie.server.features.files.enums.FileVisibility;
import com.quzhijie.server.features.files.mapper.StoredFileMapper;
import com.quzhijie.server.features.files.storage.FileStorage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.util.unit.DataSize;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.NoSuchFileException;
import java.util.UUID;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class StoredFileService {
    private static final String UPLOADING = "UPLOADING";
    private static final String ACTIVE = "ACTIVE";
    private static final String DELETING = "DELETING";

    private final StoredFileMapper files;
    private final FileFolderService folders;
    private final FileStorage storage;
    private final FileStorage diaryStorage;
    private final FileStorage healthStorage;
    private final long maxFileSize;
    private final long maxImageSize;

    public StoredFileService(StoredFileMapper files, FileFolderService folders, FileStorage storage,
                             @Qualifier("diaryFileStorage") FileStorage diaryStorage,
                             @Qualifier("healthFileStorage") FileStorage healthStorage,
                             @Value("${app.storage.max-file-size}") String maxFileSize,
                             @Value("${app.storage.max-image-size}") String maxImageSize) {
        this.files = files;
        this.folders = folders;
        this.storage = storage;
        this.diaryStorage = diaryStorage;
        this.healthStorage = healthStorage;
        this.maxFileSize = DataSize.parse(maxFileSize).toBytes();
        this.maxImageSize = DataSize.parse(maxImageSize).toBytes();
        if (this.maxFileSize < 1 || this.maxImageSize < 1) {
            throw new IllegalArgumentException("文件和图片上传上限须大于零");
        }
    }

    public FilePage list(String folderId, String search, FilePurpose purpose, int page, int size) {
        if (page < 1 || size < 1 || size > 100 || (search != null && search.length() > 255)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "搜索关键词或分页参数无效");
        }
        folders.requireFolder(folderId);
        var query = Wrappers.<StoredFile>lambdaQuery()
                .eq(StoredFile::getState, ACTIVE)
                .isNull(folderId == null, StoredFile::getFolderId)
                .eq(folderId != null, StoredFile::getFolderId, folderId)
                .eq(purpose != null, StoredFile::getPurpose, purpose == null ? null : purpose.name())
                .notIn(purpose == null, StoredFile::getPurpose, List.of(FilePurpose.DIARY_IMAGE.name(),
                        FilePurpose.HEALTH_MEDICINE_IMAGE.name(), FilePurpose.HEALTH_MEDICINE_LEAFLET.name()))
                .orderByDesc(StoredFile::getCreatedAt, StoredFile::getId);
        if (StringUtils.hasText(search)) {
            String literal = search.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_");
            query.apply("original_name LIKE {0} ESCAPE '!'", "%" + literal + "%");
        }
        return FilePage.from(files.selectPage(new Page<>(page, size), query));
    }

    // The staging row must commit before writing the blob. Active files are immutable on disk.
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public StoredFile upload(String originalName, String folderId, FilePurpose purpose, long declaredSize,
                             InputStream input) {
        boolean imageRequired = purpose == FilePurpose.ARTICLE_IMAGE || purpose == FilePurpose.DIARY_IMAGE
                || purpose == FilePurpose.HEALTH_MEDICINE_IMAGE;
        boolean medicineLeaflet = purpose == FilePurpose.HEALTH_MEDICINE_LEAFLET;
        if ((purpose == FilePurpose.DIARY_IMAGE || FilePurpose.isMedicineAttachment(purpose.name())) && folderId != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "该文件使用独立存储目录");
        }
        long limit = imageRequired ? Math.min(maxFileSize, maxImageSize) : maxFileSize;
        if (declaredSize <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "文件不能为空");
        }
        if (declaredSize > limit) throw tooLarge();
        folders.requireFolder(folderId);

        var file = new StoredFile();
        file.setId(UUID.randomUUID().toString());
        file.setStorageKey(UUID.randomUUID().toString());
        file.setOriginalName(FileName.requireValid(originalName));
        file.setFolderId(folderId);
        file.setPurpose(purpose.name());
        file.setVisibility(FileVisibility.PRIVATE.name());
        file.setState(UPLOADING);
        file.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        files.insert(file);

        try {
            FileStorage target = storageFor(file);
            var stored = target.store(file.getStorageKey(), input, limit);
            if (stored.size() == 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "文件不能为空");
            }
            String imageType = stored.size() <= maxImageSize ? ImageType.detect(target.open(file.getStorageKey())) : null;
            if (imageRequired && imageType == null) {
                throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "请选择有效的 PNG、JPEG 或 GIF 图片");
            }
            String contentType = imageType == null ? file.getContentType() : imageType;
            if (medicineLeaflet && imageType == null) {
                try (var content = target.open(file.getStorageKey()).getInputStream()) {
                    if (!java.util.Arrays.equals(content.readNBytes(5), "%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII))) {
                        throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "说明书仅支持有效图片或 PDF");
                    }
                }
                contentType = MediaType.APPLICATION_PDF_VALUE;
            }
            int updated = files.update(Wrappers.<StoredFile>lambdaUpdate()
                    .eq(StoredFile::getId, file.getId()).eq(StoredFile::getState, UPLOADING)
                    .set(StoredFile::getSizeBytes, stored.size()).set(StoredFile::getSha256, stored.sha256())
                    .set(StoredFile::getContentType, contentType)
                    .set(StoredFile::getState, ACTIVE));
            if (updated != 1) throw new IllegalStateException("文件上传状态发生变化");
        } catch (FileStorage.SizeLimitExceededException failure) {
            discardUpload(file);
            throw tooLarge();
        } catch (IOException failure) {
            discardUpload(file);
            throw storageError(failure);
        } catch (RuntimeException failure) {
            discardUpload(file);
            throw failure;
        }
        return find(file.getId(), false);
    }

    public StoredFile find(String id, boolean publicOnly) {
        StoredFile file = files.selectOne(Wrappers.<StoredFile>lambdaQuery()
                .eq(StoredFile::getId, id).eq(StoredFile::getState, ACTIVE)
                .eq(publicOnly, StoredFile::getVisibility, FileVisibility.PUBLIC.name()));
        if (file == null) throw notFound();
        return file;
    }

    public Map<String, StoredFile> findActive(Collection<String> ids) {
        if (ids.isEmpty()) return Map.of();
        return files.selectList(Wrappers.<StoredFile>lambdaQuery()
                        .in(StoredFile::getId, ids).eq(StoredFile::getState, ACTIVE))
                .stream().collect(Collectors.toMap(StoredFile::getId, Function.identity()));
    }

    @Transactional
    public int publishInstallers(Collection<String> ids) {
        if (ids.isEmpty()) return 0;
        var available = files.selectList(Wrappers.<StoredFile>lambdaQuery()
                .select(StoredFile::getId)
                .in(StoredFile::getId, ids).eq(StoredFile::getState, ACTIVE)
                .in(StoredFile::getPurpose, FilePurpose.GENERAL.name(), FilePurpose.SOFTWARE.name())
                .orderByAsc(StoredFile::getId).last("FOR UPDATE"));
        if (available.size() != ids.size()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "关联安装包已不可用，请刷新列表后重试");
        }
        return files.update(Wrappers.<StoredFile>lambdaUpdate()
                .in(StoredFile::getId, ids).eq(StoredFile::getVisibility, FileVisibility.PRIVATE.name())
                .set(StoredFile::getVisibility, FileVisibility.PUBLIC.name()));
    }

    public StoredFile rename(String id, String name) {
        requireOrdinaryManagement(find(id, false));
        files.update(activeUpdate(id).set(StoredFile::getOriginalName, FileName.requireValid(name)));
        return find(id, false);
    }

    public StoredFile move(String id, String folderId) {
        var file = find(id, false);
        requireOrdinaryManagement(file);
        if (FilePurpose.DIARY_IMAGE.name().equals(file.getPurpose()) && folderId != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "日记图片使用独立存储目录");
        }
        folders.requireFolder(folderId);
        files.update(activeUpdate(id).set(StoredFile::getFolderId, folderId));
        return find(id, false);
    }

    public StoredFile setVisibility(String id, FileVisibility visibility) {
        var file = find(id, false);
        requireOrdinaryManagement(file);
        if (visibility == FileVisibility.PUBLIC && FilePurpose.DIARY_IMAGE.name().equals(file.getPurpose())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "日记图片的公开状态由日记发布管理");
        }
        files.update(activeUpdate(id).set(StoredFile::getVisibility, visibility.name()));
        return find(id, false);
    }

    public FileContent content(String id, boolean publicOnly, boolean preview) {
        return content(id, publicOnly, preview, null);
    }

    public FileContent content(String id, boolean publicOnly, boolean preview, FilePurpose requiredPurpose) {
        StoredFile file = find(id, publicOnly);
        if (requiredPurpose != null && !requiredPurpose.name().equals(file.getPurpose())) throw notFound();
        if (preview && !file.getContentType().startsWith("image/")) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "该文件不支持图片预览");
        }
        try {
            return new FileContent(file, storageFor(file).open(file.getStorageKey()));
        } catch (NoSuchFileException missing) {
            throw notFound();
        } catch (IOException failure) {
            throw storageError(failure);
        }
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void delete(String id) {
        StoredFile file = files.selectById(id);
        if (file == null) return;
        requireOrdinaryManagement(file);
        deleteFile(file);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void deleteMedicineAttachment(String id) {
        StoredFile file = files.selectById(id);
        if (file == null) return;
        if (!FilePurpose.isMedicineAttachment(file.getPurpose())) throw notFound();
        deleteFile(file);
    }

    private void deleteFile(StoredFile file) {
        if (UPLOADING.equals(file.getState())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "文件尚在上传");
        }
        files.update(activeUpdate(file.getId()).set(StoredFile::getState, DELETING));
        removeContents(file);
    }

    private void discardUpload(StoredFile file) {
        try {
            // A failed DB response may still have committed. Only remove a staged object.
            int staged = files.update(Wrappers.<StoredFile>lambdaUpdate()
                    .eq(StoredFile::getId, file.getId()).eq(StoredFile::getState, UPLOADING)
                    .set(StoredFile::getState, DELETING));
            if (staged == 1) removeContents(file);
        } catch (RuntimeException cleanupFailure) {
            log.warn("文件 {} 的上传清理未完成", file.getId(), cleanupFailure);
        }
    }

    private void removeContents(StoredFile file) {
        try {
            storageFor(file).delete(file.getStorageKey());
        } catch (IOException failure) {
            throw storageError(failure);
        }
        files.delete(Wrappers.<StoredFile>lambdaQuery()
                .eq(StoredFile::getId, file.getId()).eq(StoredFile::getState, DELETING));
    }

    private LambdaUpdateWrapper<StoredFile> activeUpdate(String id) {
        return Wrappers.<StoredFile>lambdaUpdate().eq(StoredFile::getId, id).eq(StoredFile::getState, ACTIVE);
    }

    private FileStorage storageFor(StoredFile file) {
        if (FilePurpose.isMedicineAttachment(file.getPurpose())) return healthStorage;
        return FilePurpose.DIARY_IMAGE.name().equals(file.getPurpose()) ? diaryStorage : storage;
    }

    private void requireOrdinaryManagement(StoredFile file) {
        if (FilePurpose.isMedicineAttachment(file.getPurpose())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "请在药品管理中维护该附件");
        }
    }

    private ResponseStatusException tooLarge() {
        return new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "文件超过上传大小限制");
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "文件不存在");
    }

    private ResponseStatusException storageError(IOException failure) {
        log.warn("文件存储操作失败", failure);
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "文件存储暂时不可用", failure);
    }

    public record FileContent(StoredFile file, Resource resource) {
    }
}
