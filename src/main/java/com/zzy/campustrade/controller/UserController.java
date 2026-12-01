package com.zzy.campustrade.controller;

import com.zzy.campustrade.common.ApiResult;
import com.zzy.campustrade.service.UserService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /** 公开的卖家/用户简要信息，用于展示昵称与信用等级 */
    @GetMapping("/{id}/brief")
    public ApiResult<Map<String, Object>> brief(@PathVariable Long id) {
        return ApiResult.ok(userService.brief(id));
    }
}
