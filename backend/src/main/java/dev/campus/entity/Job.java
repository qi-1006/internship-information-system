package dev.campus.entity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("internship_job")
public class Job {
    @TableField(exist=false)
    public String companyName;
    @TableId(type = IdType.AUTO)
    public Long id;
    public Long enterpriseId;
    public Long categoryId;
    public String title;
    public String city;
    public java.math.BigDecimal salaryMin;
    public java.math.BigDecimal salaryMax;
    public String education;
    public String major;
    public String workType;
    public String coverUrl;
    public String description;
    public String requirements;
    public String benefits;
    public java.time.LocalDate deadline;
    public String status;
    public String auditComment;
    public java.time.LocalDateTime publishedAt;
    public Long viewCount;
    public Integer version;
    public java.time.LocalDateTime createdAt;
    public java.time.LocalDateTime updatedAt;
    @TableLogic
    public Integer isDeleted;
}
