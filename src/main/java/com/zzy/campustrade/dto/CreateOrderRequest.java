package com.zzy.campustrade.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateOrderRequest {

    @NotNull(message = "商品 id 不能为空")
    private Long productId;

    /** 客户端生成的幂等令牌，同一次下单重试必须复用同一个值。 */
    @NotBlank(message = "幂等令牌不能为空")
    private String idempotentToken;
}
