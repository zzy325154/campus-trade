package com.zzy.campustrade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zzy.campustrade.entity.Message;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface MessageMapper extends BaseMapper<Message> {

    @Select("SELECT conversation_id AS conversationId, MAX(created_at) AS lastTime, COUNT(*) AS messageCount "
            + "FROM t_message WHERE from_user_id = #{userId} OR to_user_id = #{userId} "
            + "GROUP BY conversation_id ORDER BY lastTime DESC")
    List<Map<String, Object>> listConversations(@Param("userId") Long userId);
}
