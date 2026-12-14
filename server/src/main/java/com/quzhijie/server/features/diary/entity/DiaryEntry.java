package com.quzhijie.server.features.diary.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;

@Data
@TableName("diary_entries")
public class DiaryEntry {
    @TableId(type = IdType.INPUT)
    private LocalDate entryDate;
    private String title;
    private String body;
    private String status;
    private Integer revision;
}
