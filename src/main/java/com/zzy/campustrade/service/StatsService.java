package com.zzy.campustrade.service;

import com.zzy.campustrade.mapper.StatsMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class StatsService {

    private final StatsMapper statsMapper;

    public StatsService(StatsMapper statsMapper) {
        this.statsMapper = statsMapper;
    }

    public Map<String, Object> overview() {
        return statsMapper.overview();
    }

    public List<Map<String, Object>> orderTrend() {
        return statsMapper.orderTrend();
    }

    public List<Map<String, Object>> topCategories() {
        return statsMapper.topCategories();
    }

    public List<Map<String, Object>> activeSellers() {
        return statsMapper.activeSellers();
    }
}
