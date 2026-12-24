package com.quzhijie.server.features.ai;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface AiSettingsMapper {
    @Select("""
            SELECT enabled, base_url, model_name, api_type, encrypted_key, revision
            FROM ai_settings WHERE id = 1
            """)
    AiSettings.Stored find();

    @Insert("""
            INSERT INTO ai_settings (id, enabled, base_url, model_name, api_type, encrypted_key, revision)
            VALUES (1, #{enabled}, #{baseUrl}, #{modelName}, #{apiType}, #{encryptedKey}, #{revision})
            """)
    void insert(AiSettings.Stored settings);

    @Update("""
            UPDATE ai_settings SET enabled = #{enabled}, base_url = #{baseUrl}, model_name = #{modelName},
                api_type = #{apiType}, encrypted_key = #{encryptedKey}, revision = revision + 1
            WHERE id = 1 AND revision = #{revision}
            """)
    int update(AiSettings.Stored settings);
}
