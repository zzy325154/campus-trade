package com.zzy.campustrade.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateReportRequest {

    /** 1 商品 2 用户 */
    @NotNull(message = "举报对象类型不能为空")
    private Integer targetType;

    @NotNull(message = "举报对象不能为空")
    private Long targetId;

    @NotBlank(message = "举报理由不能为空")
    @Size(max = 255, message = "举报理由不能超过 255 字")
    private String reason;
}
