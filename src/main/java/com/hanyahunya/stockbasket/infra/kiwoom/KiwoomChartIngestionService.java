package com.hanyahunya.stockbasket.infra.kiwoom;

import com.hanyahunya.stockbasket.domain.chart.entity.DailyCandle;
import com.hanyahunya.stockbasket.domain.chart.entity.PriceCandle;
import com.hanyahunya.stockbasket.domain.chart.entity.WeeklyCandle;
import com.hanyahunya.stockbasket.domain.chart.repository.DailyCandleRepository;
import com.hanyahunya.stockbasket.domain.chart.repository.PriceCandleRepository;
import com.hanyahunya.stockbasket.domain.chart.repository.WeeklyCandleRepository;
import com.hanyahunya.stockbasket.infra.kiwoom.KiwoomChartClient.CandleDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class KiwoomChartIngestionService {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter MINUTE_DT_FMT = DateTimeFormatter.ofPattern("yyyyMMdd HH:mm");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final KiwoomChartClient chartClient;
    private final PriceCandleRepository minuteRepo;
    private final DailyCandleRepository dailyRepo;
    private final WeeklyCandleRepository weeklyRepo;

    /** 종목 최초 등록 시 — 각 타입 데이터가 이미 있으면 건너뜀 */
    @Async("chartIngestionExecutor")
    public void fetchAndStoreHistory(String stockCode) {
        log.info("[ChartIngestion] 히스토리 로드 시작: {}", stockCode);

        LocalDateTime todayStart = LocalDate.now(KST).atStartOfDay();
        if (minuteRepo.existsByStockCodeAndMinuteAtAfter(stockCode, todayStart.minusMinutes(1))) {
            log.debug("[ChartIngestion] 분봉 이미 존재 — 건너뜀: {}", stockCode);
        } else {
            saveMinutes(stockCode);
        }

        if (dailyRepo.existsByStockCode(stockCode)) {
            log.debug("[ChartIngestion] 일봉 이미 존재 — 건너뜀: {}", stockCode);
        } else {
            saveDaily(stockCode);
        }

        if (weeklyRepo.existsByStockCode(stockCode)) {
            log.debug("[ChartIngestion] 주봉 이미 존재 — 건너뜀: {}", stockCode);
        } else {
            saveWeekly(stockCode);
        }

        log.info("[ChartIngestion] 히스토리 로드 완료: {}", stockCode);
    }

    /** 장 전 갱신 — skip 없이 fetch 후 없는 행만 INSERT (중복은 무시). 5AM 스케줄러 전용 */
    @Async("chartIngestionExecutor")
    public void refreshHistory(String stockCode) {
        refreshHistorySync(stockCode);
    }

    /** 동기 갱신 — 서버 기동 시 WebSocket 연결 전 순차 완료용 */
    public void refreshHistorySync(String stockCode) {
        log.info("[ChartIngestion] 갭 보정 시작: {}", stockCode);
        saveMinutes(stockCode);
        saveDaily(stockCode);
        saveWeekly(stockCode);
        log.info("[ChartIngestion] 갭 보정 완료: {}", stockCode);
    }

    private void saveMinutes(String stockCode) {
        LocalDateTime latestInDb = minuteRepo.findTopByStockCodeOrderByMinuteAtDesc(stockCode)
                .map(PriceCandle::getMinuteAt)
                .orElse(null);

        List<CandleDto> candles = chartClient.fetchMinuteCandles(stockCode);
        int saved = 0;
        for (CandleDto dto : candles) {
            try {
                LocalDateTime minuteAt = LocalDateTime.parse(dto.time(), MINUTE_DT_FMT);
                if (latestInDb != null && !minuteAt.isAfter(latestInDb)) continue;
                minuteRepo.save(PriceCandle.builder()
                        .stockCode(stockCode)
                        .minuteAt(minuteAt)
                        .open(dto.open()).high(dto.high()).low(dto.low()).close(dto.close())
                        .volume(dto.volume())
                        .build());
                saved++;
            } catch (DataIntegrityViolationException ignored) {
            } catch (Exception e) {
                log.debug("[ChartIngestion] 분봉 저장 실패: {}", e.getMessage());
            }
        }
        log.info("[ChartIngestion] {} 분봉 {}건 저장 (DB 최신: {})", stockCode, saved, latestInDb);
    }

    private void saveDaily(String stockCode) {
        LocalDate latestInDb = dailyRepo.findTopByStockCodeOrderByTradingDateDesc(stockCode)
                .map(DailyCandle::getTradingDate)
                .orElse(null);

        List<CandleDto> candles = chartClient.fetchDailyCandles(stockCode);
        int saved = 0;
        for (CandleDto dto : candles) {
            try {
                LocalDate tradingDate = LocalDate.parse(dto.time(), DATE_FMT);
                if (latestInDb != null && !tradingDate.isAfter(latestInDb)) continue;
                dailyRepo.save(DailyCandle.builder()
                        .stockCode(stockCode)
                        .tradingDate(tradingDate)
                        .open(dto.open()).high(dto.high()).low(dto.low()).close(dto.close())
                        .volume(dto.volume())
                        .build());
                saved++;
            } catch (DataIntegrityViolationException ignored) {
            } catch (Exception e) {
                log.debug("[ChartIngestion] 일봉 저장 실패: {}", e.getMessage());
            }
        }
        log.info("[ChartIngestion] {} 일봉 {}건 저장 (DB 최신: {})", stockCode, saved, latestInDb);
    }

    private void saveWeekly(String stockCode) {
        LocalDate latestInDb = weeklyRepo.findTopByStockCodeOrderByWeekStartDesc(stockCode)
                .map(WeeklyCandle::getWeekStart)
                .orElse(null);

        List<CandleDto> candles = chartClient.fetchWeeklyCandles(stockCode);
        int saved = 0;
        for (CandleDto dto : candles) {
            try {
                LocalDate date = LocalDate.parse(dto.time(), DATE_FMT);
                LocalDate weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                if (latestInDb != null && !weekStart.isAfter(latestInDb)) continue;
                weeklyRepo.save(WeeklyCandle.builder()
                        .stockCode(stockCode)
                        .weekStart(weekStart)
                        .open(dto.open()).high(dto.high()).low(dto.low()).close(dto.close())
                        .volume(dto.volume())
                        .build());
                saved++;
            } catch (DataIntegrityViolationException ignored) {
            } catch (Exception e) {
                log.debug("[ChartIngestion] 주봉 저장 실패: {}", e.getMessage());
            }
        }
        log.info("[ChartIngestion] {} 주봉 {}건 저장 (DB 최신: {})", stockCode, saved, latestInDb);
    }
}
