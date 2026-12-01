package com.zzy.campustrade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String passwordHash;
    private String nickname;
    private String avatar;
    private String school;
    private String campus;
    private String phone;
    private Integer realNameVerified;
    private Integer creditScore;
    private Integer status;
    /** 0 学生 1 管理员 */
    private Integer role;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
