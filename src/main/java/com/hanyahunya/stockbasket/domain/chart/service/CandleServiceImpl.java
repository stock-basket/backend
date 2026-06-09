package com.hanyahunya.stockbasket.domain.chart.service;

import com.hanyahunya.stockbasket.domain.chart.dto.CandleResponse;
import com.hanyahunya.stockbasket.domain.chart.dto.PagedCandleResponse;
import com.hanyahunya.stockbasket.domain.chart.entity.DailyCandle;
import com.hanyahunya.stockbasket.domain.chart.entity.PriceCandle;
import com.hanyahunya.stockbasket.domain.chart.entity.WeeklyCandle;
import com.hanyahunya.stockbasket.domain.chart.repository.DailyCandleRepository;
import com.hanyahunya.stockbasket.domain.chart.repository.PriceCandleRepository;
import com.hanyahunya.stockbasket.domain.chart.repository.WeeklyCandleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CandleServiceImpl implements CandleService {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter MINUTE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final PriceCandleRepository minuteRepo;
    private final DailyCandleRepository dailyRepo;
    private final WeeklyCandleRepository weeklyRepo;

    @Override
    public List<CandleResponse> getMinuteCandles(String stockCode) {
        List<PriceCandle> rows = minuteRepo.findByStockCodeOrderByMinuteAtDesc(
                stockCode, PageRequest.of(0, 900));
        return rows.reversed().stream()
                .map(c -> new CandleResponse(
                        c.getMinuteAt().format(MINUTE_FMT),
                        c.getOpen(), c.getHigh(), c.getLow(), c.getClose(), c.getVolume()))
                .toList();
    }

    @Override
    public PagedCandleResponse getDailyCandles(String stockCode, LocalDate before, int limit) {
        LocalDate today = LocalDate.now(KST);

        // 초기 로드(before=null)에서만 오늘 분봉으로 live 일봉을 합성한다.
        // 장중에는 DB의 오늘 일봉이 갱신되지 않아 stale하므로, DB 조회에서 오늘은 제외하고
        // 분봉 집계로 만든 live 캔들을 맨 뒤에 붙인다.
        CandleResponse liveToday = (before == null) ? buildTodayDailyCandle(stockCode, today) : null;

        LocalDate cursor = (before == null) ? today : before;
        int historyLimit = (liveToday != null) ? limit - 1 : limit;
        int fetch = historyLimit + 1; // +1로 hasMore 판별

        List<DailyCandle> rows = dailyRepo.findByStockCodeAndTradingDateBeforeOrderByTradingDateDesc(
                stockCode, cursor, PageRequest.of(0, fetch));

        boolean hasMore = rows.size() == fetch;
        if (hasMore) rows = rows.subList(0, historyLimit);

        // DESC로 가져왔으므로 ASC 정렬 후 반환 (차트는 시간 순)
        List<CandleResponse> candles = new ArrayList<>(rows.reversed().stream()
                .map(c -> new CandleResponse(
                        c.getTradingDate().format(DATE_FMT),
                        c.getOpen(), c.getHigh(), c.getLow(), c.getClose(), c.getVolume()))
                .toList());
        if (liveToday != null) candles.add(liveToday);

        // nextCursor = 반환된 것 중 가장 오래된 날짜 (= 첫 번째)
        String nextCursor = candles.isEmpty() ? null : candles.getFirst().time();
        return new PagedCandleResponse(candles, hasMore, nextCursor);
    }

    @Override
    public PagedCandleResponse getWeeklyCandles(String stockCode, LocalDate before, int limit) {
        LocalDate today = LocalDate.now(KST);
        LocalDate currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        // 초기 로드에서만 이번 주 live 주봉을 합성한다. (이번 주 확정 일봉 + 오늘 live 일봉)
        CandleResponse liveWeek = (before == null)
                ? buildCurrentWeekCandle(stockCode, today, currentWeekStart) : null;

        LocalDate cursor = (before == null) ? currentWeekStart : before;
        int historyLimit = (liveWeek != null) ? limit - 1 : limit;
        int fetch = historyLimit + 1;

        List<WeeklyCandle> rows = weeklyRepo.findByStockCodeAndWeekStartBeforeOrderByWeekStartDesc(
                stockCode, cursor, PageRequest.of(0, fetch));

        boolean hasMore = rows.size() == fetch;
        if (hasMore) rows = rows.subList(0, historyLimit);

        List<CandleResponse> candles = new ArrayList<>(rows.reversed().stream()
                .map(c -> new CandleResponse(
                        c.getWeekStart().format(DATE_FMT),
                        c.getOpen(), c.getHigh(), c.getLow(), c.getClose(), c.getVolume()))
                .toList());
        if (liveWeek != null) candles.add(liveWeek);

        String nextCursor = candles.isEmpty() ? null : candles.getFirst().time();
        return new PagedCandleResponse(candles, hasMore, nextCursor);
    }

    /**
     * 오늘 분봉을 집계해 당일 일봉을 합성한다.
     * 분봉이 하나도 없으면(장 시작 전 등) null.
     */
    private CandleResponse buildTodayDailyCandle(String stockCode, LocalDate today) {
        List<PriceCandle> minutes = minuteRepo.findByStockCodeAndMinuteAtAfterOrderByMinuteAtAsc(
                stockCode, today.atStartOfDay());
        if (minutes.isEmpty()) return null;

        long open = minutes.getFirst().getOpen();
        long high = Long.MIN_VALUE;
        long low = Long.MAX_VALUE;
        long close = 0;
        long volume = 0;
        for (PriceCandle m : minutes) {
            high = Math.max(high, m.getHigh());
            low = Math.min(low, m.getLow());
            close = m.getClose();
            volume += m.getVolume();
        }
        return new CandleResponse(today.format(DATE_FMT), open, high, low, close, volume);
    }

    /**
     * 이번 주 live 주봉을 합성한다.
     * 이번 주 월요일~어제까지의 확정 일봉 + 오늘 분봉으로 만든 live 일봉을 결합.
     * 이번 주 데이터가 전혀 없으면 null.
     */
    private CandleResponse buildCurrentWeekCandle(String stockCode, LocalDate today, LocalDate weekStart) {
        List<DailyCandle> weekDailies = today.isAfter(weekStart)
                ? dailyRepo.findByStockCodeAndTradingDateBetweenOrderByTradingDateAsc(
                        stockCode, weekStart, today.minusDays(1))
                : List.of();
        CandleResponse todayDaily = buildTodayDailyCandle(stockCode, today);

        if (weekDailies.isEmpty() && todayDaily == null) return null;

        long open;
        long high = Long.MIN_VALUE;
        long low = Long.MAX_VALUE;
        long close = 0;
        long volume = 0;

        if (!weekDailies.isEmpty()) {
            open = weekDailies.getFirst().getOpen();
            for (DailyCandle d : weekDailies) {
                high = Math.max(high, d.getHigh());
                low = Math.min(low, d.getLow());
                close = d.getClose();
                volume += d.getVolume();
            }
        } else {
            open = todayDaily.open();
        }

        if (todayDaily != null) {
            high = Math.max(high, todayDaily.high());
            low = Math.min(low, todayDaily.low());
            close = todayDaily.close();
            volume += todayDaily.volume();
        }

        return new CandleResponse(weekStart.format(DATE_FMT), open, high, low, close, volume);
    }
}
