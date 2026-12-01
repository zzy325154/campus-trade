package com.zzy.campustrade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zzy.campustrade.entity.CreditLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CreditLogMapper extends BaseMapper<CreditLog> {

    /** 信用分原子增减，并夹在 0-150 之间。 */
    @Update("UPDATE t_user SET credit_score = LEAST(150, GREATEST(0, credit_score + #{delta})) "
            + "WHERE id = #{userId}")
    int applyDelta(@Param("userId") Long userId, @Param("delta") int delta);
}
