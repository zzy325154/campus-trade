package com.zzy.campustrade.controller;

import com.zzy.campustrade.common.ApiResult;
import com.zzy.campustrade.config.AuthInterceptor;
import com.zzy.campustrade.dto.CreateOrderRequest;
import com.zzy.campustrade.entity.TradeOrder;
import com.zzy.campustrade.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ApiResult<TradeOrder> create(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId,
                                        @Valid @RequestBody CreateOrderRequest req) {
        return ApiResult.ok(orderService.create(userId, req));
    }

    @PostMapping("/{id}/finish")
    public ApiResult<TradeOrder> finish(@PathVariable Long id,
                                        @RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId) {
        return ApiResult.ok(orderService.finish(id, userId));
    }

    @PostMapping("/{id}/cancel")
    public ApiResult<TradeOrder> cancel(@PathVariable Long id,
                                        @RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId,
                                        @RequestParam(required = false) String reason) {
        return ApiResult.ok(orderService.cancel(id, userId, reason));
    }

    @GetMapping("/bought")
    public ApiResult<List<TradeOrder>> bought(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId) {
        return ApiResult.ok(orderService.listByBuyer(userId));
    }

    @GetMapping("/sold")
    public ApiResult<List<TradeOrder>> sold(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId) {
        return ApiResult.ok(orderService.listBySeller(userId));
    }
}
