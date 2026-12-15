package com.quzhijie.server.features.resources.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.quzhijie.server.features.files.entity.StoredFile;
import com.quzhijie.server.features.files.enums.FilePurpose;
import com.quzhijie.server.features.files.enums.FileVisibility;
import com.quzhijie.server.features.files.service.FileIconService;
import com.quzhijie.server.features.files.service.StoredFileService;
import com.quzhijie.server.features.resources.dto.AdminToolResourceItem;
import com.quzhijie.server.features.resources.dto.ToolResourceItem;
import com.quzhijie.server.features.resources.dto.ToolResourceWrite;
import com.quzhijie.server.features.resources.dto.PublishResources;
import com.quzhijie.server.features.resources.mapper.ToolResourceTagMapper;
import com.quzhijie.server.features.resources.entity.ToolResource;
import com.quzhijie.server.features.resources.entity.ToolResource.Type;
import com.quzhijie.server.features.resources.entity.ToolResourceIcon;
import com.quzhijie.server.features.resources.mapper.ToolResourceIconMapper;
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
import java.util.Set;
import java.util.UUID;
import java.util.TreeSet;
import java.util.HashMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ToolResourceService {
    private final ToolResourceMapper resources;
    private final StoredFileService files;
    private final ToolResourceIconMapper icons;
    private final FileIconService fileIcons;
    private final ToolResourceTagMapper tags;

    @Transactional(readOnly = true)
    public List<ToolResourceItem> publicList() {
        var entries = list(true);
        var installers = installers(entries);
        var customIcons = customIconIds(entries);
        var tagNames = tagsByResource(entries.stream().map(ToolResource::getId).toList());
        return entries.stream().map(entry -> {
            var file = installer(entry, installers);
            String download = publiclyAvailable(file) ? file.getId() : null;
            boolean hasIcon = customIcons.contains(entry.getId())
                    || (download != null && FileIconService.supports(file.getOriginalName()));
            return ToolResourceItem.from(entry, download, hasIcon ? "/api/resources/" + entry.getId() + "/icon" : null,
                    tagNames.getOrDefault(entry.getId(), List.of()));
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<AdminToolResourceItem> adminList() {
        var entries = list(false);
        var installers = installers(entries);
        var customIcons = customIconIds(entries);
        var tagNames = tagsByResource(entries.stream().map(ToolResource::getId).toList());
        return entries.stream().map(entry ->
                AdminToolResourceItem.from(entry, installer(entry, installers), customIcons.contains(entry.getId()),
                        tagNames.getOrDefault(entry.getId(), List.of()))).toList();
    }

    @Transactional
    public AdminToolResourceItem create(ToolResourceWrite request) {
        var entry = new ToolResource();
        entry.setId(UUID.randomUUID().toString());
        StoredFile installer = apply(entry, request);
        resources.insert(entry);
        return AdminToolResourceItem.from(entry, installer, saveIcon(entry.getId(), request.iconData()),
                saveTags(entry.getId(), request.tags()));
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
                .set(ToolResource::getVersion, entry.getVersion())
                .set(ToolResource::getWebsiteUrl, entry.getWebsiteUrl())
                .set(ToolResource::getDownloadUrl, entry.getDownloadUrl())
                .set(ToolResource::getInstallerFileId, entry.getInstallerFileId()));
        return AdminToolResourceItem.from(entry, installer, saveIcon(id, request.iconData()), saveTags(id, request.tags()));
    }

    @Transactional
    public AdminToolResourceItem setVisible(String id, boolean visible) {
        ToolResource entry = lock(id);
        resources.update(Wrappers.<ToolResource>lambdaUpdate()
                .eq(ToolResource::getId, id).set(ToolResource::isVisible, visible));
        entry.setVisible(visible);
        return AdminToolResourceItem.from(entry, installer(entry, installers(List.of(entry))), hasCustomIcon(id), tagNames(id));
    }

    private Map<String, List<String>> tagsByResource(List<String> ids) {
        if (ids.isEmpty()) return Map.of();
        return tags.forResources(ids).stream().collect(Collectors.groupingBy(ToolResourceTagMapper.Tag::resourceId,
                Collectors.mapping(ToolResourceTagMapper.Tag::name, Collectors.toList())));
    }

    private List<String> tagNames(String id) {
        return tagsByResource(List.of(id)).getOrDefault(id, List.of());
    }

    private List<String> saveTags(String id, List<String> requested) {
        // Older clients omit tags when editing a resource.
        if (requested == null) return tagNames(id);
        var distinct = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        requested.forEach(name -> distinct.add(name.strip()));
        var names = List.copyOf(distinct);
        tags.clear(id);
        if (!names.isEmpty()) tags.add(id, names);
        return names;
    }

    @Transactional
    public PublishResources.Result publish(PublishResources request) {
        var expected = new HashMap<String, String>();
        for (var target : request.items()) {
            expected.put(target.id().toString(), Objects.toString(target.installerFileId(), null));
        }
        var entries = resources.selectList(Wrappers.<ToolResource>lambdaQuery()
                .in(ToolResource::getId, expected.keySet()).orderByAsc(ToolResource::getId).last("FOR UPDATE"));
        if (entries.size() != expected.size() || entries.stream().anyMatch(entry ->
                !Objects.equals(expected.get(entry.getId()), entry.getInstallerFileId()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "条目或关联安装包已变更，请刷新列表后重试");
        }
        var fileIds = entries.stream().filter(entry -> entry.getType() == Type.SOFTWARE)
                .map(ToolResource::getInstallerFileId).filter(Objects::nonNull).collect(Collectors.toSet());
        int published = files.publishInstallers(fileIds);
        int shown = resources.update(Wrappers.<ToolResource>lambdaUpdate()
                .in(ToolResource::getId, expected.keySet()).eq(ToolResource::isVisible, false)
                .set(ToolResource::isVisible, true));
        return new PublishResources.Result(shown, published);
    }

    public byte[] publicIcon(String id) {
        ToolResource entry = resources.selectById(id);
        if (entry == null || !entry.isVisible()) return null;
        return resolveIcon(entry);
    }

    public int setAllVisible(boolean visible) {
        return resources.update(Wrappers.<ToolResource>lambdaUpdate()
                .eq(ToolResource::isVisible, !visible).set(ToolResource::isVisible, visible));
    }

    public byte[] adminIcon(String id) {
        ToolResource entry = resources.selectById(id);
        return entry == null ? null : resolveIcon(entry);
    }

    public void delete(String id) {
        resources.deleteById(id);
    }

    private byte[] resolveIcon(ToolResource entry) {
        var custom = icons.selectById(entry.getId());
        if (custom != null) return custom.getPng();
        var file = installer(entry, installers(List.of(entry)));
        return publiclyAvailable(file) ? fileIcons.get(file) : null;
    }

    private boolean saveIcon(String id, String encoded) {
        // Omit the field to preserve the icon. An empty value restores the automatic icon.
        if (encoded == null) return hasCustomIcon(id);
        if (encoded.isEmpty()) {
            icons.deleteById(id);
            return false;
        }
        icons.save(id, ToolIconImage.normalize(encoded));
        return true;
    }

    private boolean hasCustomIcon(String id) {
        return icons.exists(Wrappers.<ToolResourceIcon>lambdaQuery().eq(ToolResourceIcon::getResourceId, id));
    }

    private Set<String> customIconIds(List<ToolResource> entries) {
        if (entries.isEmpty()) return Set.of();
        return icons.selectList(Wrappers.<ToolResourceIcon>lambdaQuery().select(ToolResourceIcon::getResourceId)
                        .in(ToolResourceIcon::getResourceId, entries.stream().map(ToolResource::getId).toList()))
                .stream().map(ToolResourceIcon::getResourceId).collect(Collectors.toSet());
    }

    private static boolean publiclyAvailable(StoredFile file) {
        return file != null && FileVisibility.PUBLIC.name().equals(file.getVisibility());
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
        entry.setVersion(StringUtils.hasText(request.version()) ? request.version().strip() : null);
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
