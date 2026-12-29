package com.quzhijie.server.features.todo.service;

import com.quzhijie.server.features.todo.dto.TodoSnapshot;
import com.quzhijie.server.features.todo.mapper.TodoSnapshotMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class TodoService {
    public static final String DEFAULT_WORKSPACE = "default";
    public static final int SCHEMA_VERSION = 1;
    private static final int HISTORY_LIMIT = 50;
    private static final int MAX_TASKS = 10_000;
    private static final int MAX_GROUPS = 1_000;
    private static final int MAX_BYTES = 4_000_000;
    private static final int MAX_TEXT = 64_000;
    private static final Pattern HEX_COLOR = Pattern.compile("^#[0-9a-fA-F]{6}$");
    private static final Pattern USER_ID = Pattern.compile("^[A-Za-z0-9._-]{1,64}$");
    private static final Set<String> REPEATS = Set.of("", "daily", "weekly", "monthly", "yearly", "workday", "holiday");
    private static final Set<String> LIST_STYLES = Set.of("", "decimal", "parenthesized", "lower-alpha", "upper-alpha");
    private static final Set<String> PLACEMENTS = Set.of("top", "bottom");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TodoSnapshotMapper mapper;
    private final ObjectMapper objectMapper;

    public TodoSnapshot.Response read() {
        var row = mapper.find(DEFAULT_WORKSPACE);
        if (row == null) {
            return new TodoSnapshot.Response(DEFAULT_WORKSPACE, SCHEMA_VERSION, 0L, null, emptyData());
        }
        TodoSnapshot.TodoData data = row.dataJson() == null ? emptyData() : parseData(row.dataJson());
        Instant updatedAt = row.updatedAt() == null ? null : row.updatedAt().toInstant(ZoneOffset.UTC);
        return new TodoSnapshot.Response(row.workspaceId(), row.schemaVersion(), row.version(), updatedAt, data);
    }

    @Transactional
    public TodoSnapshot.Response save(TodoSnapshot.SaveRequest request) {
        if (request.schemaVersion() != SCHEMA_VERSION) {
            throw badRequest("不支持的待办数据结构版本");
        }
        TodoSnapshot.TodoData normalized = validateAndNormalize(request.data());
        String json = serializeAndCheckSize(normalized);

        long baseVersion = request.baseVersion();
        long nextVersion = baseVersion + 1;
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        LocalDateTime utcNow = LocalDateTime.ofInstant(now, ZoneOffset.UTC);

        var current = mapper.lock(DEFAULT_WORKSPACE);
        if (current == null) {
            if (baseVersion != 0) throw conflict();
            try {
                mapper.insert(DEFAULT_WORKSPACE, UUID.randomUUID().toString(), null, true,
                        SCHEMA_VERSION, nextVersion, json, utcNow);
            } catch (DuplicateKeyException duplicate) {
                throw conflict();
            }
        } else {
            if (current.version() != baseVersion) throw conflict();
            archiveIfPresent(current);
            if (mapper.updateSnapshot(DEFAULT_WORKSPACE, SCHEMA_VERSION, baseVersion, nextVersion, json, utcNow) != 1) {
                throw conflict();
            }
        }
        return new TodoSnapshot.Response(DEFAULT_WORKSPACE, SCHEMA_VERSION, nextVersion, now, normalized);
    }

    @Transactional(readOnly = true)
    public TodoSnapshot.SyncStatus syncStatus() {
        var row = mapper.find(DEFAULT_WORKSPACE);
        if (row == null) {
            return new TodoSnapshot.SyncStatus(DEFAULT_WORKSPACE, null, false, false, 0L, null, 0);
        }
        Instant updatedAt = row.updatedAt() == null ? null : row.updatedAt().toInstant(ZoneOffset.UTC);
        int historyCount = mapper.countHistory(DEFAULT_WORKSPACE);
        return new TodoSnapshot.SyncStatus(
                row.workspaceId(),
                row.serverId(),
                row.tokenHash() != null && !row.tokenHash().isBlank(),
                row.enabled(),
                row.version(),
                updatedAt,
                historyCount
        );
    }

    @Transactional
    public TodoSnapshot.RotatedToken rotateSyncToken() {
        byte[] secret = new byte[32];
        RANDOM.nextBytes(secret);
        String plainToken = Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
        String tokenHash = sha256Hex(plainToken);

        var current = mapper.lock(DEFAULT_WORKSPACE);
        if (current == null) {
            String serverId = UUID.randomUUID().toString();
            mapper.insert(DEFAULT_WORKSPACE, serverId, tokenHash, true, SCHEMA_VERSION, 0L, null, null);
            return new TodoSnapshot.RotatedToken(DEFAULT_WORKSPACE, serverId, plainToken, 0L);
        }
        mapper.updateToken(DEFAULT_WORKSPACE, tokenHash, true);
        return new TodoSnapshot.RotatedToken(current.workspaceId(), current.serverId(), plainToken, current.version());
    }

    @Transactional
    public void revokeSyncToken() {
        var current = mapper.lock(DEFAULT_WORKSPACE);
        if (current != null) {
            mapper.updateToken(DEFAULT_WORKSPACE, null, false);
        }
    }

    @Transactional(readOnly = true)
    public TodoSnapshot.ProtocolResponse protocolRead(String userId, String bearerToken) {
        validateUserId(userId);
        var row = authenticate(userId, bearerToken, false);
        return toProtocolResponse(row);
    }

    @Transactional
    public TodoSnapshot.ProtocolResponse protocolWrite(String userId, String bearerToken,
                                                       TodoSnapshot.ProtocolWriteRequest request) {
        validateUserId(userId);
        var row = authenticate(userId, bearerToken, true);
        if (request.schemaVersion() != SCHEMA_VERSION) {
            throw badRequest("不支持的协议版本");
        }
        if (!row.serverId().equals(request.serverId()) || request.baseRevision() != row.version()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Revision or server identity changed");
        }
        TodoSnapshot.TodoData normalized = validateAndNormalize(request.data());
        String json = serializeAndCheckSize(normalized);

        long nextVersion = row.version() + 1;
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        LocalDateTime utcNow = LocalDateTime.ofInstant(now, ZoneOffset.UTC);

        archiveIfPresent(row);
        if (mapper.updateSnapshot(row.workspaceId(), SCHEMA_VERSION, row.version(), nextVersion, json, utcNow) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Revision or server identity changed");
        }

        var response = new TodoSnapshot.ProtocolResponse(SCHEMA_VERSION, row.serverId(), row.workspaceId(), nextVersion, now, normalized);
        try {
            if (objectMapper.writeValueAsString(response).getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
                throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "同步响应超过 4 MB 限制");
            }
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            throw badRequest("待办数据无法序列化");
        }
        return response;
    }

    private TodoSnapshotMapper.Row authenticate(String userId, String bearerToken, boolean lock) {
        var row = lock ? mapper.lock(userId) : mapper.find(userId);
        byte[] actual = sha256Bytes(bearerToken == null ? "" : bearerToken);
        byte[] expected = row != null && row.tokenHash() != null && row.tokenHash().length() == 64
                ? HexFormat.of().parseHex(row.tokenHash())
                : new byte[32];
        boolean match = MessageDigest.isEqual(expected, actual);
        if (row == null || !row.enabled() || row.tokenHash() == null || !match) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication failed");
        }
        return row;
    }

    private TodoSnapshot.ProtocolResponse toProtocolResponse(TodoSnapshotMapper.Row row) {
        Instant updatedAt = row.updatedAt() == null ? null : row.updatedAt().toInstant(ZoneOffset.UTC);
        TodoSnapshot.TodoData data = row.dataJson() == null ? null : parseData(row.dataJson());
        return new TodoSnapshot.ProtocolResponse(SCHEMA_VERSION, row.serverId(), row.workspaceId(), row.version(), updatedAt, data);
    }

    private void archiveIfPresent(TodoSnapshotMapper.Row previous) {
        if (previous.dataJson() == null || previous.updatedAt() == null) return;
        mapper.insertHistory(previous.workspaceId(), previous.version(), previous.updatedAt(), previous.dataJson());
        List<Long> versions = mapper.selectHistoryVersions(previous.workspaceId());
        if (versions.size() > HISTORY_LIMIT) {
            long minKeep = versions.get(HISTORY_LIMIT - 1);
            mapper.deleteHistoryOlderThan(previous.workspaceId(), minKeep);
        }
    }

    private TodoSnapshot.TodoData parseData(String json) {
        try {
            return objectMapper.readValue(json, TodoSnapshot.TodoData.class);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "待办数据解析失败");
        }
    }

    private String serializeAndCheckSize(TodoSnapshot.TodoData normalized) {
        String json;
        try {
            json = objectMapper.writeValueAsString(normalized);
        } catch (Exception ex) {
            throw badRequest("待办数据无法序列化");
        }
        if (json.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "待办数据超过 4 MB 限制");
        }
        return json;
    }

    private static void validateUserId(String userId) {
        if (userId == null || !USER_ID.matcher(userId).matches()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found");
        }
    }

    private static String sha256Hex(String value) {
        return HexFormat.of().formatHex(sha256Bytes(value));
    }

    private static byte[] sha256Bytes(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private TodoSnapshot.TodoData validateAndNormalize(TodoSnapshot.TodoData data) {
        if (data == null || data.tasks() == null || data.groups() == null || data.taskPlacement() == null) {
            throw badRequest("待办数据结构无效");
        }
        if (data.groups().size() > MAX_GROUPS) {
            throw badRequest("分组数量超出限制");
        }

        Set<String> groupIds = new HashSet<>();
        List<TodoSnapshot.TaskGroup> groups = new ArrayList<>(data.groups().size());
        for (var group : data.groups()) {
            if (group == null || !validText(group.id(), 512) || group.id().isEmpty() || !groupIds.add(group.id())
                    || !validText(group.name(), MAX_TEXT)
                    || group.color() == null || !HEX_COLOR.matcher(group.color()).matches()) {
                throw badRequest("分组格式无效");
            }
            groups.add(new TodoSnapshot.TaskGroup(group.id(), group.name(), group.color(), Boolean.TRUE.equals(group.collapsed())));
        }

        Set<String> taskIds = new HashSet<>();
        int[] count = {0};
        List<TodoSnapshot.TaskItem> tasks = normalizeTasks(data.tasks(), 1, groupIds, taskIds, count);

        var placement = data.taskPlacement();
        if (!PLACEMENTS.contains(placement.level1())
                || !PLACEMENTS.contains(placement.level2())
                || !PLACEMENTS.contains(placement.level3())) {
            throw badRequest("新增位置设置无效");
        }
        return new TodoSnapshot.TodoData(tasks, groups,
                new TodoSnapshot.TaskPlacement(placement.level1(), placement.level2(), placement.level3()));
    }

    private List<TodoSnapshot.TaskItem> normalizeTasks(List<TodoSnapshot.TaskItem> items, int depth,
                                                       Set<String> groupIds, Set<String> taskIds, int[] count) {
        if (items == null) throw badRequest("子任务列表无效");
        if (depth > 3 && !items.isEmpty()) throw badRequest("任务最多支持三级");
        List<TodoSnapshot.TaskItem> result = new ArrayList<>(items.size());
        for (var task : items) {
            if (++count[0] > MAX_TASKS || depth > 3 || task == null
                    || !validText(task.id(), 1024) || task.id().isEmpty() || !taskIds.add(task.id())
                    || !validText(task.text(), MAX_TEXT)
                    || task.done() == null || task.collapsed() == null || task.children() == null) {
                throw badRequest("任务格式、层级或 ID 无效");
            }
            String groupId = task.groupId() == null ? "" : task.groupId();
            if (groupId.length() > 512 || (!groupId.isEmpty() && !groupIds.contains(groupId))) {
                throw badRequest("任务引用了不存在的分组");
            }
            validateOptionalText(task.reminder(), 1024, "提醒格式无效");
            validateOptionalIsoDate(task.reminderAt(), "提醒日期无效");
            validateOptionalText(task.repeatSeries(), 1024, "重复系列格式无效");
            validateOptionalIsoDate(task.repeatAnchor(), "重复锚点日期无效");
            if (task.repeat() != null && !REPEATS.contains(task.repeat())) {
                throw badRequest("重复方式不受支持");
            }
            if (task.childListStyle() != null && !LIST_STYLES.contains(task.childListStyle())) {
                throw badRequest("列表样式不受支持");
            }
            if (task.repeatIndex() != null && task.repeatIndex() < 0) {
                throw badRequest("重复序号无效");
            }
            List<TodoSnapshot.TaskItem> children = normalizeTasks(task.children(), depth + 1, groupIds, taskIds, count);
            result.add(new TodoSnapshot.TaskItem(
                    task.id(), task.text(), task.done(), task.collapsed(), groupId, children,
                    task.reminder(), task.reminderAt(), task.repeat(), task.childListStyle(),
                    task.repeatSeries(), task.repeatAnchor(), task.repeatIndex(), task.repeatArchived()
            ));
        }
        return result;
    }

    private static boolean validText(String value, int max) {
        return value != null && value.length() <= max;
    }

    private static void validateOptionalText(String value, int max, String message) {
        if (value != null && value.length() > max) throw badRequest(message);
    }

    private static void validateOptionalIsoDate(String value, String message) {
        if (value == null || value.isEmpty()) return;
        if (value.length() > 1024) throw badRequest(message);
        try {
            OffsetDateTime.parse(value);
        } catch (Exception ex) {
            try {
                Instant.parse(value);
            } catch (Exception fallback) {
                throw badRequest(message);
            }
        }
    }

    private static TodoSnapshot.TodoData emptyData() {
        return new TodoSnapshot.TodoData(List.of(), List.of(),
                new TodoSnapshot.TaskPlacement("bottom", "bottom", "bottom"));
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "云端已有更新版本，请刷新后处理冲突");
    }
}
