package com.zzy.campustrade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_report")
public class Report {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reporterId;
    /** 1 商品 2 用户 */
    private Integer targetType;
    private Long targetId;
    private String reason;
    /** 0 待处理 1 成立 2 驳回 */
    private Integer status;
    private LocalDateTime createdAt;

    /** 列表展示用的对象名称，不落库 */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String targetLabel;
}
