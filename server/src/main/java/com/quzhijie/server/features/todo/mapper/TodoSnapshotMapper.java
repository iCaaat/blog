package com.quzhijie.server.features.todo.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface TodoSnapshotMapper {
    record Row(
            String workspaceId,
            String serverId,
            String tokenHash,
            boolean enabled,
            int schemaVersion,
            long version,
            String dataJson,
            LocalDateTime updatedAt
    ) {}

    String COLUMNS = "workspace_id, server_id, token_hash, enabled, schema_version, version, data_json, updated_at";

    @Select("SELECT " + COLUMNS + " FROM todo_snapshots WHERE workspace_id = #{workspaceId}")
    Row find(String workspaceId);

    @Select("SELECT " + COLUMNS + " FROM todo_snapshots WHERE workspace_id = #{workspaceId} FOR UPDATE")
    Row lock(String workspaceId);

    @Insert("""
            INSERT INTO todo_snapshots (workspace_id, server_id, token_hash, enabled, schema_version, version, data_json, updated_at)
            VALUES (#{workspaceId}, #{serverId}, #{tokenHash}, #{enabled}, #{schemaVersion}, #{version}, #{dataJson}, #{updatedAt})
            """)
    void insert(String workspaceId, String serverId, String tokenHash, boolean enabled,
                int schemaVersion, long version, String dataJson, LocalDateTime updatedAt);

    @Update("""
            UPDATE todo_snapshots
            SET schema_version = #{schemaVersion}, version = #{nextVersion},
                data_json = #{dataJson}, updated_at = #{updatedAt}
            WHERE workspace_id = #{workspaceId} AND version = #{baseVersion}
            """)
    int updateSnapshot(String workspaceId, int schemaVersion, long baseVersion, long nextVersion,
                       String dataJson, LocalDateTime updatedAt);

    @Update("""
            UPDATE todo_snapshots
            SET token_hash = #{tokenHash}, enabled = #{enabled}
            WHERE workspace_id = #{workspaceId}
            """)
    int updateToken(String workspaceId, String tokenHash, boolean enabled);

    @Insert("""
            INSERT INTO todo_sync_history (workspace_id, version, updated_at, data_json)
            VALUES (#{workspaceId}, #{version}, #{updatedAt}, #{dataJson})
            """)
    void insertHistory(String workspaceId, long version, LocalDateTime updatedAt, String dataJson);

    @Select("SELECT COUNT(*) FROM todo_sync_history WHERE workspace_id = #{workspaceId}")
    int countHistory(String workspaceId);

    @Select("SELECT version FROM todo_sync_history WHERE workspace_id = #{workspaceId} ORDER BY version DESC")
    List<Long> selectHistoryVersions(String workspaceId);

    @Delete("DELETE FROM todo_sync_history WHERE workspace_id = #{workspaceId} AND version < #{minKeepVersion}")
    void deleteHistoryOlderThan(String workspaceId, long minKeepVersion);
}
