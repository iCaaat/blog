package com.quzhijie.server.features.diary.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.quzhijie.server.features.diary.entity.DiaryEntry;
import com.quzhijie.server.features.diary.dto.DiaryResponse;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Mapper;
import java.time.LocalDate;
import java.util.List;

@Mapper
public interface DiaryMapper extends BaseMapper<DiaryEntry> {
    @Insert("""
            INSERT INTO diary_entries (entry_date, title, body, status, revision)
            VALUES (#{date}, '', '', 'draft', 1)
            ON DUPLICATE KEY UPDATE entry_date = #{date}
            """)
    void ensureDay(LocalDate date);

    @Select("SELECT entry_date FROM diary_entries WHERE entry_date = #{date} FOR UPDATE")
    LocalDate lockDay(LocalDate date);

    @Select("""
            SELECT d.entry_date AS date,
                   CASE WHEN d.status = 'published' OR d.body = '' THEN d.title ELSE '' END AS title
            FROM diary_entries d
            WHERE d.status = 'published' OR EXISTS (
                SELECT 1 FROM diary_notes n WHERE n.entry_date = d.entry_date AND n.status = 'published'
            )
            ORDER BY d.entry_date DESC
            """)
    List<DiaryResponse.PublicSummary> publicIndex();

    @Select("""
            SELECT d.entry_date AS date, d.title, CASE
                WHEN d.status = 'published' OR n.has_public = 1 THEN CASE
                    WHEN (d.body <> '' AND d.status = 'draft') OR n.has_draft = 1 THEN 'mixed'
                    ELSE 'published' END
                ELSE 'draft' END AS status
            FROM diary_entries d LEFT JOIN (
                SELECT entry_date, MAX(CASE WHEN status = 'published' THEN 1 ELSE 0 END) AS has_public,
                       MAX(CASE WHEN status = 'draft' THEN 1 ELSE 0 END) AS has_draft
                FROM diary_notes GROUP BY entry_date
            ) n ON n.entry_date = d.entry_date
            ORDER BY d.entry_date DESC
            """)
    List<DiaryResponse.Summary> adminIndex();
}
