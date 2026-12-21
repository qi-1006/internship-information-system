package dev.campus.entity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("operation_log")
public class Event {
    @TableId(type = IdType.AUTO)
    public Long id;
    public Long actorId;
    public String action;
    public String targetType;
    public Long targetId;
    public String fromStatus;
    public String toStatus;
    public java.time.LocalDateTime createdAt;
}
