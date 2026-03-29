package com.nanolend.eventprocessor.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class RedisStatsService {

    private static final String KEY_TOTAL_LOANS = "stats:total_loans";
    private static final String KEY_APPROVED_LOANS = "stats:approved_loans";
    private static final String KEY_REJECTED_LOANS = "stats:rejected_loans";
    private static final String KEY_REPAID_LOANS = "stats:repaid_loans";
    private static final String KEY_DEFAULTED_LOANS = "stats:defaulted_loans";
    private static final String KEY_SCORE_SUM = "stats:score_sum";
    private static final String KEY_SCORE_COUNT = "stats:score_count";

    private final StringRedisTemplate redisTemplate;

    public void incrementTotalLoans() {
        redisTemplate.opsForValue().increment(KEY_TOTAL_LOANS);
        log.debug("Incremented total_loans counter");
    }

    public void incrementApprovedLoans() {
        redisTemplate.opsForValue().increment(KEY_APPROVED_LOANS);
        log.debug("Incremented approved_loans counter");
    }

    public void incrementRejectedLoans() {
        redisTemplate.opsForValue().increment(KEY_REJECTED_LOANS);
        log.debug("Incremented rejected_loans counter");
    }

    public void incrementRepaidLoans() {
        redisTemplate.opsForValue().increment(KEY_REPAID_LOANS);
        log.debug("Incremented repaid_loans counter");
    }

    public void incrementDefaultedLoans() {
        redisTemplate.opsForValue().increment(KEY_DEFAULTED_LOANS);
        log.debug("Incremented defaulted_loans counter");
    }

    public void updateScoreStats(int score) {
        redisTemplate.opsForValue().increment(KEY_SCORE_SUM, score);
        redisTemplate.opsForValue().increment(KEY_SCORE_COUNT);
        log.debug("Updated score stats with score={}", score);
    }

    public double getApprovalRate() {
        long total = getLongValue(KEY_TOTAL_LOANS);
        long approved = getLongValue(KEY_APPROVED_LOANS);
        if (total == 0) {
            return 0.0;
        }
        return (double) approved / total;
    }

    public double getAverageScore() {
        long sum = getLongValue(KEY_SCORE_SUM);
        long count = getLongValue(KEY_SCORE_COUNT);
        if (count == 0) {
            return 0.0;
        }
        return (double) sum / count;
    }

    public Map<String, Object> getStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("total_loans", getLongValue(KEY_TOTAL_LOANS));
        stats.put("approved_loans", getLongValue(KEY_APPROVED_LOANS));
        stats.put("rejected_loans", getLongValue(KEY_REJECTED_LOANS));
        stats.put("repaid_loans", getLongValue(KEY_REPAID_LOANS));
        stats.put("defaulted_loans", getLongValue(KEY_DEFAULTED_LOANS));
        stats.put("approval_rate", getApprovalRate());
        stats.put("average_score", getAverageScore());
        return stats;
    }

    private long getLongValue(String key) {
        String value = redisTemplate.opsForValue().get(key);
        if (value == null) {
            return 0L;
        }
        return Long.parseLong(value);
    }
}
