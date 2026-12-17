package com.quzhijie.server.features.diary.mapper;

import com.quzhijie.server.features.diary.dto.DiaryPasscode;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface DiaryPasscodeMapper {
    @Select("SELECT id, label, created_at FROM diary_passcodes ORDER BY created_at DESC, id")
    List<DiaryPasscode.Summary> list();

    @Select("SELECT id, passcode_hash AS hash FROM diary_passcodes")
    List<DiaryPasscode.Secret> secrets();

    @Insert("INSERT INTO diary_passcodes (id, label, passcode_hash) VALUES (#{id}, #{label}, #{hash})")
    void insert(String id, String label, String hash);

    @Select("SELECT COUNT(*) FROM diary_passcodes WHERE id = #{id}")
    int exists(String id);

    @Delete("DELETE FROM diary_passcodes WHERE id = #{id}")
    int delete(String id);
}
