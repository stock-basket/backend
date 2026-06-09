package com.hanyahunya.stockbasket.domain.chart.repository;

import com.hanyahunya.stockbasket.domain.chart.entity.DailyCandle;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DailyCandleRepository extends JpaRepository<DailyCandle, Long> {

    /** 당일 이후 (CandleServiceImpl 기존 쿼리용) */
    List<DailyCandle> findByStockCodeAndTradingDateAfterOrderByTradingDateAsc(String stockCode, LocalDate after);

    /** 초기 로드: 최신 N개 DESC */
    List<DailyCandle> findByStockCodeOrderByTradingDateDesc(String stockCode, Pageable pageable);

    /** cursor 페이지네이션: before 이전 N개 DESC */
    List<DailyCandle> findByStockCodeAndTradingDateBeforeOrderByTradingDateDesc(
            String stockCode, LocalDate before, Pageable pageable);

    /** 기간 내 확정 일봉 ASC (주봉 live 합성용 — 이번 주 월요일~어제) */
    List<DailyCandle> findByStockCodeAndTradingDateBetweenOrderByTradingDateAsc(
            String stockCode, LocalDate from, LocalDate to);

    Optional<DailyCandle> findTopByStockCodeOrderByTradingDateDesc(String stockCode);

    boolean existsByStockCode(String stockCode);

    boolean existsByStockCodeAndTradingDate(String stockCode, LocalDate tradingDate);
}
