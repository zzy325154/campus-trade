package com.zzy.campustrade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zzy.campustrade.common.BusinessException;
import com.zzy.campustrade.dto.SendMessageRequest;
import com.zzy.campustrade.entity.Message;
import com.zzy.campustrade.entity.User;
import com.zzy.campustrade.mapper.MessageMapper;
import com.zzy.campustrade.mapper.UserMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class MessageService {

    private final MessageMapper messageMapper;
    private final UserMapper userMapper;
    private final CreditScoreService creditScoreService;

    public MessageService(MessageMapper messageMapper, UserMapper userMapper,
                          CreditScoreService creditScoreService) {
        this.messageMapper = messageMapper;
        this.userMapper = userMapper;
        this.creditScoreService = creditScoreService;
    }

    public static String conversationId(Long a, Long b) {
        return a < b ? a + ":" + b : b + ":" + a;
    }

    public Message send(Long fromUserId, SendMessageRequest req) {
        creditScoreService.assertCanMessage(fromUserId);
        if (fromUserId.equals(req.getToUserId())) {
            throw new BusinessException("不能给自己发消息");
        }
        User to = userMapper.selectById(req.getToUserId());
        if (to == null) {
            throw new BusinessException(404, "接收人不存在");
        }
        if (to.getStatus() != null && to.getStatus() == 0) {
            throw new BusinessException(403, "对方账号已被封禁");
        }
        Message m = new Message();
        m.setConversationId(conversationId(fromUserId, req.getToUserId()));
        m.setFromUserId(fromUserId);
        m.setToUserId(req.getToUserId());
        m.setProductId(req.getProductId());
        m.setContent(req.getContent());
        messageMapper.insert(m);
        return m;
    }

    public List<Map<String, Object>> conversations(Long userId) {
        return messageMapper.listConversations(userId);
    }

    public Page<Message> messages(Long userId, String conversationId, int page, int size) {
        String expected = conversationId(userId, otherSide(userId, conversationId));
        if (!expected.equals(conversationId)) {
            throw new BusinessException(403, "无权查看该会话");
        }
        return messageMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<Message>()
                        .eq(Message::getConversationId, conversationId)
                        .orderByDesc(Message::getCreatedAt));
    }

    private Long otherSide(Long userId, String conversationId) {
        String[] parts = conversationId.split(":");
        if (parts.length != 2) {
            throw new BusinessException("会话 id 格式错误");
        }
        try {
            long a = Long.parseLong(parts[0]);
            long b = Long.parseLong(parts[1]);
            if (a == userId) {
                return b;
            }
            if (b == userId) {
                return a;
            }
        } catch (NumberFormatException e) {
            throw new BusinessException("会话 id 格式错误");
        }
        throw new BusinessException(403, "无权查看该会话");
    }
}
