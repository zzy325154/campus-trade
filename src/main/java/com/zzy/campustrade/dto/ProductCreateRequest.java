package com.zzy.campustrade.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductCreateRequest {

    @NotBlank(message = "标题不能为空")
    private String title;

    private String description;

    @NotNull(message = "价格不能为空")
    @DecimalMin(value = "0.01", message = "价格必须大于 0")
    private BigDecimal price;

    private BigDecimal originalPrice;
    private Integer categoryId;
    private Integer conditionLevel;
    private String campus;
    private String tradeLocation;
    private Integer stock;

    /** 已上传图片地址，顺序即展示顺序 */
    private java.util.List<String> images;
}
