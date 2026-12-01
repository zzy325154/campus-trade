package com.zzy.campustrade.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zzy.campustrade.common.ApiResult;
import com.zzy.campustrade.config.AuthInterceptor;
import com.zzy.campustrade.dto.SendMessageRequest;
import com.zzy.campustrade.entity.Message;
import com.zzy.campustrade.service.MessageService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @PostMapping("/messages")
    public ApiResult<Message> send(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId,
                                   @Valid @RequestBody SendMessageRequest req) {
        return ApiResult.ok(messageService.send(userId, req));
    }

    @GetMapping("/conversations")
    public ApiResult<List<Map<String, Object>>> conversations(
            @RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId) {
        return ApiResult.ok(messageService.conversations(userId));
    }

    @GetMapping("/conversations/{conversationId}/messages")
    public ApiResult<Page<Message>> messages(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId,
                                             @PathVariable String conversationId,
                                             @RequestParam(defaultValue = "1") int page,
                                             @RequestParam(defaultValue = "30") int size) {
        return ApiResult.ok(messageService.messages(userId, conversationId, page, size));
    }
}
