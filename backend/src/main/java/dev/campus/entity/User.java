package dev.campus.entity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("sys_user")
public class User {
    @TableId(type = IdType.AUTO)
    public Long id;
    public String username;
    @com.fasterxml.jackson.annotation.JsonIgnore
    public String passwordHash;
    public String realName;
    public String phone;
    public String avatar;
    public String role;
    public String status;
    public java.time.LocalDateTime createdAt;
    public java.time.LocalDateTime updatedAt;
    @TableLogic
    public Integer isDeleted;
}
