package com.zzy.campustrade.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface CreditMapper {

    @Select("SELECT "
            + "COALESCE(SUM(CASE WHEN status = 1 THEN 1 ELSE 0 END), 0) AS finished, "
            + "COALESCE(SUM(CASE WHEN status = 2 THEN 1 ELSE 0 END), 0) AS canceled "
            + "FROM t_order WHERE buyer_id = #{userId} OR seller_id = #{userId}")
    Map<String, Object> orderStats(@Param("userId") Long userId);

    @Select("SELECT AVG(rating) FROM t_review WHERE reviewee_id = #{userId}")
    Double avgRating(@Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM t_report WHERE target_type = 2 AND target_id = #{userId} AND status = 1")
    int verifiedReportCount(@Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM t_order WHERE (buyer_id = #{userId} OR seller_id = #{userId}) "
            + "AND created_at >= DATE_SUB(NOW(), INTERVAL 30 DAY)")
    int recentOrderCount(@Param("userId") Long userId);

    @Select("SELECT id FROM t_user ORDER BY id LIMIT 200")
    List<Long> sampleUserIds();
}
