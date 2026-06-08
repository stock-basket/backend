package com.hanyahunya.stockbasket.domain.chart.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "daily_candles",
        indexes = @Index(name = "idx_daily_code_date", columnList = "stock_code, trading_date"),
        uniqueConstraints = @UniqueConstraint(name = "uk_daily_code_date", columnNames = {"stock_code", "trading_date"}))
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class DailyCandle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "stock_code", nullable = false, length = 20)
    private String stockCode;

    @Column(name = "trading_date", nullable = false)
    private LocalDate tradingDate;

    @Column(nullable = false) private long open;
    @Column(nullable = false) private long high;
    @Column(nullable = false) private long low;
    @Column(nullable = false) private long close;
    @Column(nullable = false) private long volume;
}
