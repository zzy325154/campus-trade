package com.zzy.campustrade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_order")
public class TradeOrder {

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_FINISHED = 1;
    public static final int STATUS_CANCELED = 2;

    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long buyerId;
    private Long sellerId;
    private Long productId;
    private BigDecimal amount;
    private Integer status;
    private String idempotentToken;
    @Version
    private Integer version;

    /** 订单列表展示用，不落库 */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String productTitle;
    private LocalDateTime createdAt;
    private LocalDateTime finishedAt;
    private LocalDateTime canceledAt;
    private String cancelReason;
}
