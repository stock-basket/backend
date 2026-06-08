package com.hanyahunya.stockbasket.domain.chart.repository;

import com.hanyahunya.stockbasket.domain.chart.entity.WeeklyCandle;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface WeeklyCandleRepository extends JpaRepository<WeeklyCandle, Long> {

    /** 당일 이후 (기존 쿼리용) */
    List<WeeklyCandle> findByStockCodeAndWeekStartAfterOrderByWeekStartAsc(String stockCode, LocalDate after);

    /** 초기 로드: 최신 N개 DESC */
    List<WeeklyCandle> findByStockCodeOrderByWeekStartDesc(String stockCode, Pageable pageable);

    /** cursor 페이지네이션: before 이전 N개 DESC */
    List<WeeklyCandle> findByStockCodeAndWeekStartBeforeOrderByWeekStartDesc(
            String stockCode, LocalDate before, Pageable pageable);

    Optional<WeeklyCandle> findTopByStockCodeOrderByWeekStartDesc(String stockCode);

    boolean existsByStockCode(String stockCode);

    boolean existsByStockCodeAndWeekStart(String stockCode, LocalDate weekStart);
}
