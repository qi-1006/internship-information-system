package dev.campus.entity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("enterprise_profile")
public class Company {
    @TableId(type = IdType.AUTO)
    public Long id;
    public Long userId;
    public String companyName;
    public String industry;
    public String address;
    public String contactName;
    public String contactPhone;
    public String logo;
    public String introduction;
    public java.time.LocalDateTime createdAt;
    public java.time.LocalDateTime updatedAt;
}
