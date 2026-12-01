package com.zzy.campustrade.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface StatsMapper {

    @Select("SELECT "
            + "(SELECT COUNT(*) FROM t_user) AS userCount, "
            + "(SELECT COUNT(*) FROM t_product WHERE status = 0) AS onSaleCount, "
            + "(SELECT COUNT(*) FROM t_order) AS orderCount, "
            + "(SELECT COUNT(*) FROM t_order WHERE status = 1) AS finishedCount, "
            + "(SELECT COUNT(*) FROM t_report WHERE status = 0) AS pendingReportCount")
    Map<String, Object> overview();

    @Select("SELECT DATE(created_at) AS day, COUNT(*) AS count FROM t_order "
            + "WHERE created_at >= DATE_SUB(CURDATE(), INTERVAL 30 DAY) "
            + "GROUP BY DATE(created_at) ORDER BY day")
    List<Map<String, Object>> orderTrend();

    @Select("SELECT c.name AS category, COUNT(*) AS count FROM t_product p "
            + "JOIN t_category c ON p.category_id = c.id "
            + "WHERE p.status IN (0, 1) GROUP BY c.name ORDER BY count DESC LIMIT 10")
    List<Map<String, Object>> topCategories();

    @Select("SELECT u.nickname AS nickname, COUNT(*) AS count FROM t_order o "
            + "JOIN t_user u ON u.id = o.seller_id WHERE o.status = 1 "
            + "GROUP BY u.id, u.nickname ORDER BY count DESC LIMIT 10")
    List<Map<String, Object>> activeSellers();
}
