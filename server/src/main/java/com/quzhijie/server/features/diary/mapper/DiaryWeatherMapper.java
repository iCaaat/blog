package com.quzhijie.server.features.diary.mapper;

import com.quzhijie.server.features.diary.dto.DiaryWeather;
import org.apache.ibatis.annotations.*;

import java.time.LocalDate;

@Mapper
public interface DiaryWeatherMapper {
    @Select("""
            SELECT city, latitude, longitude, description, weather_code, low_temp, high_temp, source, version
            FROM diary_weather WHERE entry_date = #{date}
            """)
    DiaryWeather find(LocalDate date);

    @Insert("""
            INSERT INTO diary_weather
                (entry_date, city, latitude, longitude, description, weather_code, low_temp, high_temp, source, version)
            VALUES (#{date}, #{w.city}, #{w.latitude}, #{w.longitude}, #{w.description}, #{w.weatherCode},
                    #{w.lowTemp}, #{w.highTemp}, #{w.source}, #{version})
            """)
    int insert(LocalDate date, DiaryWeather w, String version);

    @Update("""
            UPDATE diary_weather SET city = #{w.city}, latitude = #{w.latitude}, longitude = #{w.longitude},
                description = #{w.description}, weather_code = #{w.weatherCode}, low_temp = #{w.lowTemp},
                high_temp = #{w.highTemp}, source = #{w.source}, version = #{version}
            WHERE entry_date = #{date} AND version = #{w.version}
            """)
    int update(LocalDate date, DiaryWeather w, String version);

    @Delete("DELETE FROM diary_weather WHERE entry_date = #{date} AND version = #{version}")
    int delete(LocalDate date, String version);
}
