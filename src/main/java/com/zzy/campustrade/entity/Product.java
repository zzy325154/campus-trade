package com.zzy.campustrade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_product")
public class Product {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long sellerId;
    private Integer categoryId;
    private String title;
    private String description;
    private BigDecimal price;
    private BigDecimal originalPrice;
    private Integer conditionLevel;
    private String campus;
    private String tradeLocation;
    private Integer stock;
    /** 0 在售 1 已预订 2 已售 3 下架 */
    private Integer status;
    @Version
    private Integer version;
    private Integer viewCount;
    private Integer favoriteCount;

    /** 列表页使用的首图，不落库 */
    @TableField(exist = false)
    private String cover;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
