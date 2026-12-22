package com.quzhijie.server.features.passcodes.mapper;

import com.quzhijie.server.features.passcodes.dto.AccessPasscode;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface AccessPasscodeMapper {
    @Select("SELECT id, label, validity_hours, created_at FROM access_passcodes WHERE scope = #{scope} ORDER BY created_at DESC, id")
    List<AccessPasscode.Summary> list(String scope);

    @Select("SELECT id, passcode_hash AS hash, validity_hours, session_version FROM access_passcodes WHERE scope = #{scope}")
    List<AccessPasscode.Secret> secrets(String scope);

    @Insert("INSERT INTO access_passcodes (id, scope, label, passcode_hash, validity_hours) VALUES (#{id}, #{scope}, #{label}, #{hash}, #{hours})")
    void insert(String id, String scope, String label, String hash, int hours);

    @Select("SELECT session_version FROM access_passcodes WHERE scope = #{scope} AND id = #{id}")
    Integer version(String scope, String id);

    @Update("""
            UPDATE access_passcodes
            SET validity_hours = #{hours}, session_version = session_version + 1
            WHERE scope = #{scope} AND id = #{id} AND validity_hours <> #{hours}
            """)
    int updateValidity(String scope, String id, int hours);

    @Delete("DELETE FROM access_passcodes WHERE scope = #{scope} AND id = #{id}")
    int delete(String scope, String id);
}
