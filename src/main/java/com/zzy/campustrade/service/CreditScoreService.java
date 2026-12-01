package com.zzy.campustrade.service;

import com.zzy.campustrade.common.BusinessException;
import com.zzy.campustrade.entity.CreditLog;
import com.zzy.campustrade.entity.User;
import com.zzy.campustrade.mapper.CreditLogMapper;
import com.zzy.campustrade.mapper.CreditMapper;
import com.zzy.campustrade.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 信用评分：完成率、评价得分、举报核实、账号活跃度四项指标，
 * AHP 主观权重与熵值法客观权重组合后加权求和，输出百分制。
 */
@Service
public class CreditScoreService {

    public static final int MIN_SCORE = 0;
    public static final int MAX_SCORE = 150;
    /** 低于该分数限制发布与发言 */
    public static final int RESTRICT_THRESHOLD = 60;

    private static final double RANDOM_INDEX = 0.90;
    private static final double[][] AHP_MATRIX = {
            {1, 2, 3, 4},
            {1.0 / 2, 1, 2, 3},
            {1.0 / 3, 1.0 / 2, 1, 2},
            {1.0 / 4, 1.0 / 3, 1.0 / 2, 1}
    };
    private static final long WEIGHT_CACHE_MS = 5 * 60 * 1000L;

    private final CreditMapper creditMapper;
    private final UserMapper userMapper;
    private final CreditLogMapper creditLogMapper;

    private volatile double[] cachedWeights;
    private volatile long cacheTime;

    public CreditScoreService(CreditMapper creditMapper, UserMapper userMapper,
                              CreditLogMapper creditLogMapper) {
        this.creditMapper = creditMapper;
        this.userMapper = userMapper;
        this.creditLogMapper = creditLogMapper;
    }

    /** AHP 主观权重：对比较矩阵按几何平均法求特征向量并归一化。 */
    public double[] ahpWeights() {
        int n = AHP_MATRIX.length;
        double[] gm = new double[n];
        double sum = 0;
        for (int i = 0; i < n; i++) {
            double p = 1;
            for (int j = 0; j < n; j++) {
                p *= AHP_MATRIX[i][j];
            }
            gm[i] = Math.pow(p, 1.0 / n);
            sum += gm[i];
        }
        for (int i = 0; i < n; i++) {
            gm[i] /= sum;
        }
        return gm;
    }

    /** 一致性比率，小于 0.1 视为可接受。 */
    public double consistencyRatio() {
        double[] w = ahpWeights();
        int n = w.length;
        double lambdaMax = 0;
        for (int i = 0; i < n; i++) {
            double aw = 0;
            for (int j = 0; j < n; j++) {
                aw += AHP_MATRIX[i][j] * w[j];
            }
            lambdaMax += aw / w[i];
        }
        lambdaMax /= n;
        double ci = (lambdaMax - n) / (n - 1);
        return ci / RANDOM_INDEX;
    }

    /** 熵值法客观权重：指标离散程度越大，权重越高；存在常数列时返回 null。 */
    public double[] entropyWeights(List<double[]> sample) {
        int n = sample.size();
        int m = sample.get(0).length;
        double[] weights = new double[m];
        double total = 0;
        for (int j = 0; j < m; j++) {
            double min = Double.MAX_VALUE;
            double max = -Double.MAX_VALUE;
            double colSum = 0;
            for (double[] row : sample) {
                min = Math.min(min, row[j]);
                max = Math.max(max, row[j]);
                colSum += row[j];
            }
            if (max - min < 1e-9) {
                return null;
            }
            double entropy = 1.0;
            if (colSum > 0) {
                double e = 0;
                for (double[] row : sample) {
                    double p = row[j] / colSum;
                    if (p > 0) {
                        e += p * Math.log(p);
                    }
                }
                entropy = -e / Math.log(n);
            }
            weights[j] = 1 - entropy;
            total += weights[j];
        }
        if (total <= 0) {
            return null;
        }
        for (int j = 0; j < m; j++) {
            weights[j] /= total;
        }
        return weights;
    }

    /** 组合权重：主观为主、客观为辅，样本不足或无区分度时只用 AHP。 */
    public double[] combinedWeights() {
        long now = System.currentTimeMillis();
        double[] cached = cachedWeights;
        if (cached != null && now - cacheTime < WEIGHT_CACHE_MS) {
            return cached;
        }
        double[] ahp = ahpWeights();
        List<Long> ids = creditMapper.sampleUserIds();
        double[] result = ahp;
        if (ids.size() >= 50) {
            List<double[]> sample = new ArrayList<>();
            for (Long id : ids.subList(0, Math.min(ids.size(), 50))) {
                sample.add(indicators(id));
            }
            double[] entropy = entropyWeights(sample);
            if (entropy != null) {
                double[] mixed = new double[ahp.length];
                double sum = 0;
                for (int i = 0; i < ahp.length; i++) {
                    mixed[i] = 0.7 * ahp[i] + 0.3 * entropy[i];
                    sum += mixed[i];
                }
                for (int i = 0; i < mixed.length; i++) {
                    mixed[i] /= sum;
                }
                result = mixed;
            }
        }
        cachedWeights = result;
        cacheTime = now;
        return result;
    }

    /** 四项指标，均归一化到 [0,1]。 */
    public double[] indicators(Long userId) {
        Map<String, Object> stats = creditMapper.orderStats(userId);
        double finished = number(stats == null ? null : stats.get("finished")).doubleValue();
        double canceled = number(stats == null ? null : stats.get("canceled")).doubleValue();
        double completion = (finished + 2) / (finished + canceled + 3);

        Double avg = creditMapper.avgRating(userId);
        double review = avg == null ? 0.85 : Math.min(avg / 5.0, 1.0);

        int reports = creditMapper.verifiedReportCount(userId);
        double report = Math.max(0, 1 - reports * 0.2);

        int recent = creditMapper.recentOrderCount(userId);
        double activity = Math.min(Math.sqrt(recent / 10.0), 1.0);

        return new double[]{completion, review, report, activity};
    }

    public int computeScore(Long userId) {
        double[] x = indicators(userId);
        double[] w = combinedWeights();
        double sum = 0;
        for (int i = 0; i < x.length; i++) {
            sum += x[i] * w[i];
        }
        int score = (int) Math.round(50 + 70 * sum);
        return Math.max(MIN_SCORE, Math.min(MAX_SCORE, score));
    }

    /** 事件发生后重算并落库，变动写入流水。 */
    @Transactional
    public int recompute(Long userId) {
        return recompute(userId, "指标重算");
    }

    @Transactional
    public int recompute(Long userId, String reason) {
        User u = userMapper.selectById(userId);
        if (u == null) {
            return 0;
        }
        int old = u.getCreditScore() == null ? 0 : u.getCreditScore();
        int now = computeScore(userId);
        if (now != old) {
            u.setCreditScore(now);
            userMapper.updateById(u);

            CreditLog log = new CreditLog();
            log.setUserId(userId);
            log.setDelta(now - old);
            log.setReason(reason);
            log.setBalance(now);
            creditLogMapper.insert(log);
        }
        return now;
    }

    /** 信用分变动流水，按时间倒序。 */
    public com.baomidou.mybatisplus.extension.plugins.pagination.Page<CreditLog> logs(
            Long userId, int page, int size) {
        return creditLogMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size),
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<CreditLog>()
                        .eq(CreditLog::getUserId, userId)
                        .orderByDesc(CreditLog::getCreatedAt));
    }

    public String level(int score) {
        if (score >= 90) {
            return "优秀";
        }
        if (score >= 80) {
            return "良好";
        }
        if (score >= 70) {
            return "中等";
        }
        if (score >= 60) {
            return "较差";
        }
        return "差";
    }

    public int currentScore(Long userId) {
        User u = userMapper.selectById(userId);
        return u == null || u.getCreditScore() == null ? 0 : u.getCreditScore();
    }

    public void assertCanPublish(Long userId) {
        if (currentScore(userId) < RESTRICT_THRESHOLD) {
            throw new BusinessException(403, "信用分低于 60，暂时无法发布商品");
        }
    }

    public void assertCanMessage(Long userId) {
        if (currentScore(userId) < RESTRICT_THRESHOLD) {
            throw new BusinessException(403, "信用分低于 60，暂时无法发送消息");
        }
    }

    private Number number(Object v) {
        return v instanceof Number n ? n : 0;
    }
}
