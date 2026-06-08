package com.hanyahunya.stockbasket.domain.chart.repository;

import com.hanyahunya.stockbasket.domain.chart.entity.PriceCandle;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PriceCandleRepository extends JpaRepository<PriceCandle, Long> {

    List<PriceCandle> findByStockCodeAndMinuteAtAfterOrderByMinuteAtAsc(String stockCode, LocalDateTime after);

    List<PriceCandle> findByStockCodeOrderByMinuteAtDesc(String stockCode, PageRequest pageRequest);

    Optional<PriceCandle> findTopByStockCodeOrderByMinuteAtDesc(String stockCode);

    boolean existsByStockCodeAndMinuteAtAfter(String stockCode, LocalDateTime after);
}
