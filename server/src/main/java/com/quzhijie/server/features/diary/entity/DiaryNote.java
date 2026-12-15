package com.quzhijie.server.features.diary.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("diary_notes")
public class DiaryNote {
    @TableId(type = IdType.INPUT)
    private String id;
    private LocalDate entryDate;
    private LocalDateTime recordedAt;
    private String body;
    private String status;
    private Integer revision;
}
