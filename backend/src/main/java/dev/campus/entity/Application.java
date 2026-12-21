package dev.campus.entity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("job_application")
public class Application {
    @TableId(type = IdType.AUTO)
    public Long id;
    public Long jobId;
    public Long studentId;
    public String contactPhone;
    public String selfIntroduction;
    public String status;
    public String enterpriseRemark;
    public Integer version;
    public java.time.LocalDateTime submittedAt;
    public java.time.LocalDateTime createdAt;
    public java.time.LocalDateTime updatedAt;
}
