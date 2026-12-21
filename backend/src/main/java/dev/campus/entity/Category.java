package dev.campus.entity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("job_category")
public class Category {
    @TableId(type = IdType.AUTO)
    public Long id;
    public String name;
    public Integer sortOrder;
    public String status;
    public java.time.LocalDateTime createdAt;
    public java.time.LocalDateTime updatedAt;
    @TableLogic
    public Integer isDeleted;
}
