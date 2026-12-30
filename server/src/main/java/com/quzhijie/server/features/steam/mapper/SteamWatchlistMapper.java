package com.quzhijie.server.features.steam.mapper;

import com.quzhijie.server.features.steam.dto.SteamDtos;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface SteamWatchlistMapper {
    @Select("""
            SELECT app_id, name, header_image, region, currency, is_free, initial_cents, final_cents,
                   discount_percent, price_formatted, lowest_cents, history_low_cents, history_low_currency,
                   target_cents, note, release_date, price_updated_at, created_at
            FROM steam_watchlist
            ORDER BY created_at DESC, app_id ASC
            """)
    List<SteamDtos.WatchlistRow> findAll();

    @Select("""
            SELECT app_id, name, header_image, region, currency, is_free, initial_cents, final_cents,
                   discount_percent, price_formatted, lowest_cents, history_low_cents, history_low_currency,
                   target_cents, note, release_date, price_updated_at, created_at
            FROM steam_watchlist WHERE app_id = #{appId}
            """)
    SteamDtos.WatchlistRow findByAppId(long appId);

    @Insert("""
            INSERT INTO steam_watchlist (app_id, name, header_image, region, currency, is_free, initial_cents,
                final_cents, discount_percent, price_formatted, lowest_cents, history_low_cents,
                history_low_currency, target_cents, note, release_date, price_updated_at, created_at)
            VALUES (#{appId}, #{name}, #{headerImage}, #{region}, #{currency}, #{isFree}, #{initialCents},
                #{finalCents}, #{discountPercent}, #{priceFormatted}, #{lowestCents}, #{historyLowCents},
                #{historyLowCurrency}, #{targetCents}, #{note}, #{releaseDate}, #{priceUpdatedAt}, #{createdAt})
            """)
    void insert(SteamDtos.WatchlistRow row);

    @Update("""
            UPDATE steam_watchlist
            SET name = #{name},
                header_image = #{headerImage},
                region = #{region},
                currency = #{currency},
                is_free = #{isFree},
                initial_cents = #{initialCents},
                final_cents = #{finalCents},
                discount_percent = #{discountPercent},
                price_formatted = #{priceFormatted},
                lowest_cents = #{lowestCents},
                history_low_cents = #{historyLowCents},
                history_low_currency = #{historyLowCurrency},
                target_cents = #{targetCents},
                note = #{note},
                release_date = #{releaseDate},
                price_updated_at = #{priceUpdatedAt}
            WHERE app_id = #{appId}
            """)
    int update(SteamDtos.WatchlistRow row);

    @Delete("DELETE FROM steam_watchlist WHERE app_id = #{appId}")
    int deleteByAppId(long appId);
}
