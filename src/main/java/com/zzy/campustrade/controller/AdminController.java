package com.zzy.campustrade.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zzy.campustrade.common.ApiResult;
import com.zzy.campustrade.config.AuthInterceptor;
import com.zzy.campustrade.entity.Product;
import com.zzy.campustrade.entity.Report;
import com.zzy.campustrade.entity.SysLog;
import com.zzy.campustrade.entity.User;
import com.zzy.campustrade.service.AdminService;
import com.zzy.campustrade.service.StatsService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final StatsService statsService;

    public AdminController(AdminService adminService, StatsService statsService) {
        this.adminService = adminService;
        this.statsService = statsService;
    }

    @GetMapping("/users")
    public ApiResult<Page<User>> users(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long adminId,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return ApiResult.ok(adminService.listUsers(adminId, keyword, page, size));
    }

    @PutMapping("/users/{id}/status")
    public ApiResult<Void> userStatus(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long adminId,
                                      @PathVariable Long id, @RequestParam int status) {
        adminService.setUserStatus(adminId, id, status);
        return ApiResult.ok();
    }

    @GetMapping("/products")
    public ApiResult<Page<Product>> products(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long adminId,
                                             @RequestParam(required = false) Integer status,
                                             @RequestParam(required = false) String keyword,
                                             @RequestParam(defaultValue = "1") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        return ApiResult.ok(adminService.listProducts(adminId, status, keyword, page, size));
    }

    @PutMapping("/products/{id}/status")
    public ApiResult<Void> productStatus(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long adminId,
                                         @PathVariable Long id, @RequestParam int status) {
        adminService.auditProduct(adminId, id, status);
        return ApiResult.ok();
    }

    @GetMapping("/reports")
    public ApiResult<Page<Report>> reports(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long adminId,
                                           @RequestParam(required = false) Integer status,
                                           @RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return ApiResult.ok(adminService.listReports(adminId, status, page, size));
    }

    @PutMapping("/reports/{id}/handle")
    public ApiResult<Report> handleReport(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long adminId,
                                          @PathVariable Long id, @RequestParam int result) {
        return ApiResult.ok(adminService.handleReport(adminId, id, result));
    }

    @GetMapping("/logs")
    public ApiResult<Page<SysLog>> logs(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long adminId,
                                        @RequestParam(required = false) String action,
                                        @RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        return ApiResult.ok(adminService.listLogs(adminId, action, page, size));
    }

    @GetMapping("/stats/overview")
    public ApiResult<Map<String, Object>> overview(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long adminId) {
        adminService.requireAdmin(adminId);
        return ApiResult.ok(statsService.overview());
    }

    @GetMapping("/stats/trend")
    public ApiResult<List<Map<String, Object>>> trend(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long adminId) {
        adminService.requireAdmin(adminId);
        return ApiResult.ok(statsService.orderTrend());
    }

    @GetMapping("/stats/categories")
    public ApiResult<List<Map<String, Object>>> categories(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long adminId) {
        adminService.requireAdmin(adminId);
        return ApiResult.ok(statsService.topCategories());
    }

    @GetMapping("/stats/active-sellers")
    public ApiResult<List<Map<String, Object>>> activeSellers(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long adminId) {
        adminService.requireAdmin(adminId);
        return ApiResult.ok(statsService.activeSellers());
    }
}
