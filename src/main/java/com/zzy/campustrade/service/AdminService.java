package com.zzy.campustrade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zzy.campustrade.common.BusinessException;
import com.zzy.campustrade.entity.Product;
import com.zzy.campustrade.entity.Report;
import com.zzy.campustrade.entity.SysLog;
import com.zzy.campustrade.entity.User;
import com.zzy.campustrade.mapper.ProductMapper;
import com.zzy.campustrade.mapper.SysLogMapper;
import com.zzy.campustrade.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class AdminService {

    private final UserMapper userMapper;
    private final ProductMapper productMapper;
    private final SysLogMapper sysLogMapper;
    private final ReportService reportService;

    public AdminService(UserMapper userMapper, ProductMapper productMapper,
                        SysLogMapper sysLogMapper, ReportService reportService) {
        this.userMapper = userMapper;
        this.productMapper = productMapper;
        this.sysLogMapper = sysLogMapper;
        this.reportService = reportService;
    }

    public void requireAdmin(Long userId) {
        User u = userMapper.selectById(userId);
        if (u == null || u.getRole() == null || u.getRole() != 1) {
            throw new BusinessException(403, "需要管理员权限");
        }
    }

    public Page<User> listUsers(Long adminId, String keyword, int page, int size) {
        requireAdmin(adminId);
        LambdaQueryWrapper<User> q = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            q.like(User::getUsername, keyword).or().like(User::getNickname, keyword);
        }
        q.orderByDesc(User::getCreatedAt);
        Page<User> result = userMapper.selectPage(new Page<>(page, size), q);
        result.getRecords().forEach(u -> u.setPasswordHash(null));
        return result;
    }

    public void setUserStatus(Long adminId, Long targetId, int status) {
        requireAdmin(adminId);
        if (status != 0 && status != 1) {
            throw new BusinessException("状态只能是 0 封禁或 1 正常");
        }
        User u = userMapper.selectById(targetId);
        if (u == null) {
            throw new BusinessException(404, "用户不存在");
        }
        u.setStatus(status);
        userMapper.updateById(u);
        log(adminId, "USER_STATUS", "用户 " + targetId + " 状态改为 " + status);
    }

    public Page<Product> listProducts(Long adminId, Integer status, String keyword, int page, int size) {
        requireAdmin(adminId);
        LambdaQueryWrapper<Product> q = new LambdaQueryWrapper<>();
        if (status != null) {
            q.eq(Product::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            q.like(Product::getTitle, keyword);
        }
        q.orderByDesc(Product::getCreatedAt);
        return productMapper.selectPage(new Page<>(page, size), q);
    }

    public void auditProduct(Long adminId, Long productId, int status) {
        requireAdmin(adminId);
        if (status != 0 && status != 3) {
            throw new BusinessException("审核状态只能是 0 上架或 3 下架");
        }
        Product p = productMapper.selectById(productId);
        if (p == null) {
            throw new BusinessException(404, "商品不存在");
        }
        p.setStatus(status);
        productMapper.updateById(p);
        log(adminId, "PRODUCT_AUDIT", "商品 " + productId + " 状态改为 " + status);
    }

    public Report handleReport(Long adminId, Long reportId, int result) {
        requireAdmin(adminId);
        Report r = reportService.handle(reportId, result);
        log(adminId, "REPORT_HANDLE", "举报 " + reportId + " 处理结果 " + result);
        return r;
    }

    public Page<Report> listReports(Long adminId, Integer status, int page, int size) {
        requireAdmin(adminId);
        return reportService.page(status, page, size);
    }

    public Page<SysLog> listLogs(Long adminId, String action, int page, int size) {
        requireAdmin(adminId);
        LambdaQueryWrapper<SysLog> q = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(action)) {
            q.eq(SysLog::getAction, action);
        }
        q.orderByDesc(SysLog::getCreatedAt);
        return sysLogMapper.selectPage(new Page<>(page, size), q);
    }

    public void log(Long userId, String action, String detail) {
        SysLog l = new SysLog();
        l.setUserId(userId);
        l.setAction(action);
        l.setDetail(detail);
        sysLogMapper.insert(l);
    }
}
