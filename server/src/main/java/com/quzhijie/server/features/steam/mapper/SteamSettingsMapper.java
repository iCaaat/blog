package com.quzhijie.server.features.steam.mapper;

import com.quzhijie.server.features.steam.dto.SteamDtos;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface SteamSettingsMapper {
    @Select("""
            SELECT enabled, steam_id, vanity_input, encrypted_api_key, encrypted_itad_api_key,
                   default_region, proxy_url, account_cache_json, account_cached_at, revision
            FROM steam_settings WHERE id = 1
            """)
    SteamDtos.StoredSettings find();

    @Insert("""
            INSERT INTO steam_settings (id, enabled, steam_id, vanity_input, encrypted_api_key,
                encrypted_itad_api_key, default_region, proxy_url, account_cache_json, account_cached_at, revision)
            VALUES (1, #{enabled}, #{steamId}, #{vanityInput}, #{encryptedApiKey},
                #{encryptedItadApiKey}, #{defaultRegion}, #{proxyUrl}, #{accountCacheJson}, #{accountCachedAt}, #{revision})
            """)
    void insert(SteamDtos.StoredSettings settings);

    @Update("""
            UPDATE steam_settings
            SET enabled = #{enabled},
                steam_id = #{steamId},
                vanity_input = #{vanityInput},
                encrypted_api_key = #{encryptedApiKey},
                encrypted_itad_api_key = #{encryptedItadApiKey},
                default_region = #{defaultRegion},
                proxy_url = #{proxyUrl},
                account_cache_json = #{accountCacheJson},
                account_cached_at = #{accountCachedAt},
                revision = revision + 1
            WHERE id = 1 AND revision = #{revision}
            """)
    int update(SteamDtos.StoredSettings settings);

    @Update("""
            UPDATE steam_settings
            SET account_cache_json = #{accountCacheJson},
                account_cached_at = #{accountCachedAt}
            WHERE id = 1
            """)
    int updateAccountCache(@Param("accountCacheJson") String accountCacheJson,
                           @Param("accountCachedAt") LocalDateTime accountCachedAt);
}
