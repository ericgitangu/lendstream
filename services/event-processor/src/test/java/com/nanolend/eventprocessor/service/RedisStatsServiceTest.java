package com.nanolend.eventprocessor.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisStatsServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private RedisStatsService redisStatsService;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        redisStatsService = new RedisStatsService(redisTemplate);
    }

    @Test
    void shouldIncrementTotalLoans() {
        redisStatsService.incrementTotalLoans();
        verify(valueOperations).increment("stats:total_loans");
    }

    @Test
    void shouldIncrementApprovedLoans() {
        redisStatsService.incrementApprovedLoans();
        verify(valueOperations).increment("stats:approved_loans");
    }

    @Test
    void shouldIncrementRejectedLoans() {
        redisStatsService.incrementRejectedLoans();
        verify(valueOperations).increment("stats:rejected_loans");
    }

    @Test
    void shouldIncrementRepaidLoans() {
        redisStatsService.incrementRepaidLoans();
        verify(valueOperations).increment("stats:repaid_loans");
    }

    @Test
    void shouldIncrementDefaultedLoans() {
        redisStatsService.incrementDefaultedLoans();
        verify(valueOperations).increment("stats:defaulted_loans");
    }

    @Test
    void shouldUpdateScoreStats() {
        redisStatsService.updateScoreStats(720);
        verify(valueOperations).increment("stats:score_sum", 720);
        verify(valueOperations).increment("stats:score_count");
    }

    @Test
    void shouldCalculateApprovalRate() {
        when(valueOperations.get("stats:total_loans")).thenReturn("100");
        when(valueOperations.get("stats:approved_loans")).thenReturn("75");

        double rate = redisStatsService.getApprovalRate();

        assertThat(rate).isEqualTo(0.75);
    }

    @Test
    void shouldReturnZeroApprovalRateWhenNoLoans() {
        when(valueOperations.get("stats:total_loans")).thenReturn(null);
        when(valueOperations.get("stats:approved_loans")).thenReturn(null);

        double rate = redisStatsService.getApprovalRate();

        assertThat(rate).isEqualTo(0.0);
    }

    @Test
    void shouldCalculateAverageScore() {
        when(valueOperations.get("stats:score_sum")).thenReturn("3600");
        when(valueOperations.get("stats:score_count")).thenReturn("5");

        double avg = redisStatsService.getAverageScore();

        assertThat(avg).isEqualTo(720.0);
    }

    @Test
    void shouldReturnZeroAverageScoreWhenNoScores() {
        when(valueOperations.get("stats:score_sum")).thenReturn(null);
        when(valueOperations.get("stats:score_count")).thenReturn(null);

        double avg = redisStatsService.getAverageScore();

        assertThat(avg).isEqualTo(0.0);
    }

    @Test
    void shouldReturnAllStats() {
        when(valueOperations.get("stats:total_loans")).thenReturn("100");
        when(valueOperations.get("stats:approved_loans")).thenReturn("75");
        when(valueOperations.get("stats:rejected_loans")).thenReturn("20");
        when(valueOperations.get("stats:repaid_loans")).thenReturn("50");
        when(valueOperations.get("stats:defaulted_loans")).thenReturn("5");
        when(valueOperations.get("stats:score_sum")).thenReturn("72000");
        when(valueOperations.get("stats:score_count")).thenReturn("100");

        Map<String, Object> stats = redisStatsService.getStats();

        assertThat(stats).containsEntry("total_loans", 100L);
        assertThat(stats).containsEntry("approved_loans", 75L);
        assertThat(stats).containsEntry("rejected_loans", 20L);
        assertThat(stats).containsEntry("repaid_loans", 50L);
        assertThat(stats).containsEntry("defaulted_loans", 5L);
        assertThat(stats).containsEntry("approval_rate", 0.75);
        assertThat(stats).containsEntry("average_score", 720.0);
    }
}
