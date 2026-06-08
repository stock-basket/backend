package com.hanyahunya.stockbasket.domain.chart.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "weekly_candles",
        indexes = @Index(name = "idx_weekly_code_week", columnList = "stock_code, week_start"),
        uniqueConstraints = @UniqueConstraint(name = "uk_weekly_code_week", columnNames = {"stock_code", "week_start"}))
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class WeeklyCandle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "stock_code", nullable = false, length = 20)
    private String stockCode;

    /** 해당 주의 월요일 날짜 */
    @Column(name = "week_start", nullable = false)
    private LocalDate weekStart;

    @Column(nullable = false) private long open;
    @Column(nullable = false) private long high;
    @Column(nullable = false) private long low;
    @Column(nullable = false) private long close;
    @Column(nullable = false) private long volume;
}
