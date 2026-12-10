package com.quzhijie.server.features.resources.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.quzhijie.server.features.files.entity.StoredFile;
import com.quzhijie.server.features.files.enums.FilePurpose;
import com.quzhijie.server.features.files.enums.FileVisibility;
import com.quzhijie.server.features.files.service.StoredFileService;
import com.quzhijie.server.features.resources.dto.AdminToolResourceItem;
import com.quzhijie.server.features.resources.dto.ToolResourceItem;
import com.quzhijie.server.features.resources.dto.ToolResourceWrite;
import com.quzhijie.server.features.resources.entity.ToolResource;
import com.quzhijie.server.features.resources.entity.ToolResource.Type;
import com.quzhijie.server.features.resources.mapper.ToolResourceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ToolResourceService {
    private final ToolResourceMapper resources;
    private final StoredFileService files;

    @Transactional(readOnly = true)
    public List<ToolResourceItem> publicList() {
        var entries = list(true);
        var installers = installers(entries);
        return entries.stream().map(entry -> {
            var file = installer(entry, installers);
            String download = file != null && FileVisibility.PUBLIC.name().equals(file.getVisibility())
                    ? file.getId() : null;
            return ToolResourceItem.from(entry, download);
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<AdminToolResourceItem> adminList() {
        var entries = list(false);
        var installers = installers(entries);
        return entries.stream().map(entry ->
                AdminToolResourceItem.from(entry, installer(entry, installers))).toList();
    }

    @Transactional
    public AdminToolResourceItem create(ToolResourceWrite request) {
        var entry = new ToolResource();
        entry.setId(UUID.randomUUID().toString());
        StoredFile installer = apply(entry, request);
        resources.insert(entry);
        return AdminToolResourceItem.from(entry, installer);
    }

    @Transactional
    public AdminToolResourceItem update(String id, ToolResourceWrite request) {
        ToolResource entry = lock(id);
        StoredFile installer = apply(entry, request);
        resources.update(Wrappers.<ToolResource>lambdaUpdate()
                .eq(ToolResource::getId, id)
                .set(ToolResource::getName, entry.getName())
                .set(ToolResource::getType, entry.getType())
                .set(ToolResource::getCategory, entry.getCategory())
                .set(ToolResource::getDescription, entry.getDescription())
                .set(ToolResource::getPlatforms, entry.getPlatforms())
                .set(ToolResource::getWebsiteUrl, entry.getWebsiteUrl())
                .set(ToolResource::getDownloadUrl, entry.getDownloadUrl())
                .set(ToolResource::getInstallerFileId, entry.getInstallerFileId()));
        return AdminToolResourceItem.from(entry, installer);
    }

    @Transactional
    public AdminToolResourceItem setVisible(String id, boolean visible) {
        ToolResource entry = lock(id);
        resources.update(Wrappers.<ToolResource>lambdaUpdate()
                .eq(ToolResource::getId, id).set(ToolResource::isVisible, visible));
        entry.setVisible(visible);
        return AdminToolResourceItem.from(entry, installer(entry, installers(List.of(entry))));
    }

    private List<ToolResource> list(boolean publicOnly) {
        return resources.selectList(Wrappers.<ToolResource>lambdaQuery()
                .eq(publicOnly, ToolResource::isVisible, true)
                .orderByAsc(ToolResource::getCategory, ToolResource::getName, ToolResource::getId));
    }

    private Map<String, StoredFile> installers(List<ToolResource> entries) {
        return files.findActive(entries.stream().map(ToolResource::getInstallerFileId)
                .filter(Objects::nonNull).distinct().toList());
    }

    private StoredFile installer(ToolResource entry, Map<String, StoredFile> installers) {
        String id = entry.getInstallerFileId();
        if (id == null || entry.getType() != Type.SOFTWARE) return null;
        StoredFile file = installers.get(id);
        return isInstaller(file) ? file : null;
    }

    private static boolean isInstaller(StoredFile file) {
        return file != null && (FilePurpose.GENERAL.name().equals(file.getPurpose())
                || FilePurpose.SOFTWARE.name().equals(file.getPurpose()));
    }

    private ToolResource lock(String id) {
        ToolResource entry = resources.selectOne(Wrappers.<ToolResource>lambdaQuery()
                .eq(ToolResource::getId, id).last("FOR UPDATE"));
        if (entry == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "收藏条目不存在");
        return entry;
    }

    private StoredFile apply(ToolResource entry, ToolResourceWrite request) {
        String website = url(request.websiteUrl());
        String download = url(request.downloadUrl());
        String fileId = request.installerFileId() == null ? null : request.installerFileId().toString();

        if (request.type() == Type.WEB && (website == null || fileId != null || download != null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "网页条目须填写访问地址，安装包和官方下载仅用于软件");
        }

        StoredFile installer = fileId == null ? null : files.findActive(List.of(fileId)).get(fileId);
        if (fileId != null && !isInstaller(installer)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该文件已不可用或不适合作为安装包");
        }

        entry.setName(request.name().strip());
        entry.setType(request.type());
        entry.setCategory(request.category().strip());
        entry.setDescription(request.description().strip());
        entry.setPlatforms(request.platforms() == null ? "" : request.platforms().strip());
        entry.setWebsiteUrl(website);
        entry.setDownloadUrl(download);
        entry.setInstallerFileId(fileId);
        return installer;
    }

    private static String url(String value) {
        if (!StringUtils.hasText(value)) return null;
        String url = value.strip();
        try {
            URI uri = URI.create(url);
            if (uri.getHost() != null && uri.getUserInfo() == null
                    && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))) {
                return url;
            }
        } catch (IllegalArgumentException ignored) {
            // Use the same validation error for malformed and unsupported URLs.
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "链接须为有效的 HTTP 或 HTTPS 地址");
    }
}
