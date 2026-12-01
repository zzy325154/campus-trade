package com.zzy.campustrade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zzy.campustrade.common.BusinessException;
import com.zzy.campustrade.config.JwtUtil;
import com.zzy.campustrade.dto.LoginRequest;
import com.zzy.campustrade.dto.RegisterRequest;
import com.zzy.campustrade.entity.User;
import com.zzy.campustrade.mapper.UserMapper;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class UserService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final CreditScoreService creditScoreService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public UserService(UserMapper userMapper, JwtUtil jwtUtil, CreditScoreService creditScoreService) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
        this.creditScoreService = creditScoreService;
    }

    @Transactional
    public Map<String, Object> register(RegisterRequest req) {
        Long exists = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, req.getUsername()));
        if (exists != null && exists > 0) {
            throw new BusinessException(409, "用户名已被占用");
        }
        User u = new User();
        u.setUsername(req.getUsername());
        u.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        u.setNickname(req.getNickname());
        u.setCampus(req.getCampus());
        u.setSchool(req.getSchool());
        u.setCreditScore(100);
        u.setStatus(1);
        u.setRealNameVerified(0);
        u.setRole(0);
        userMapper.insert(u);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("userId", u.getId());
        res.put("nickname", u.getNickname());
        res.put("role", u.getRole());
        res.put("token", jwtUtil.generate(u.getId()));
        return res;
    }

    public Map<String, Object> login(LoginRequest req) {
        User u = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, req.getUsername()));
        if (u == null || !passwordEncoder.matches(req.getPassword(), u.getPasswordHash())) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        if (u.getStatus() != null && u.getStatus() == 0) {
            throw new BusinessException(403, "账号已被封禁");
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("userId", u.getId());
        res.put("nickname", u.getNickname());
        res.put("creditScore", u.getCreditScore());
        res.put("role", u.getRole() == null ? 0 : u.getRole());
        res.put("token", jwtUtil.generate(u.getId()));
        return res;
    }

    public Map<String, Object> brief(Long id) {
        User u = userMapper.selectById(id);
        if (u == null) {
            throw new BusinessException(404, "用户不存在");
        }
        int score = u.getCreditScore() == null ? 0 : u.getCreditScore();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("nickname", u.getNickname());
        m.put("campus", u.getCampus());
        m.put("creditScore", score);
        m.put("level", creditScoreService.level(score));
        return m;
    }

    public User getById(Long id) {
        User u = userMapper.selectById(id);
        if (u == null) {
            throw new BusinessException(404, "用户不存在");
        }
        return u;
    }
}
