package dev.campus.entity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("job_favorite")
public class Favorite {
    @TableId(type = IdType.AUTO)
    public Long id;
    public Long studentId;
    public Long jobId;
    public java.time.LocalDateTime createdAt;
}
