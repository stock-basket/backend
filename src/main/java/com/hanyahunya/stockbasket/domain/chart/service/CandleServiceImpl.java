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

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CandleServiceImpl implements CandleService {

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
        // limit+1개 조회 → limit+1번째가 있으면 hasMore=true
        int fetch = limit + 1;
        List<DailyCandle> rows = before == null
                ? dailyRepo.findByStockCodeOrderByTradingDateDesc(stockCode, PageRequest.of(0, fetch))
                : dailyRepo.findByStockCodeAndTradingDateBeforeOrderByTradingDateDesc(
                        stockCode, before, PageRequest.of(0, fetch));

        boolean hasMore = rows.size() == fetch;
        if (hasMore) rows = rows.subList(0, limit);

        // DESC로 가져왔으므로 ASC 정렬 후 반환 (차트는 시간 순)
        List<CandleResponse> candles = rows.reversed().stream()
                .map(c -> new CandleResponse(
                        c.getTradingDate().format(DATE_FMT),
                        c.getOpen(), c.getHigh(), c.getLow(), c.getClose(), c.getVolume()))
                .toList();

        // nextCursor = 반환된 것 중 가장 오래된 날짜 (= 첫 번째)
        String nextCursor = candles.isEmpty() ? null : candles.getFirst().time();
        return new PagedCandleResponse(candles, hasMore, nextCursor);
    }

    @Override
    public PagedCandleResponse getWeeklyCandles(String stockCode, LocalDate before, int limit) {
        int fetch = limit + 1;
        List<WeeklyCandle> rows = before == null
                ? weeklyRepo.findByStockCodeOrderByWeekStartDesc(stockCode, PageRequest.of(0, fetch))
                : weeklyRepo.findByStockCodeAndWeekStartBeforeOrderByWeekStartDesc(
                        stockCode, before, PageRequest.of(0, fetch));

        boolean hasMore = rows.size() == fetch;
        if (hasMore) rows = rows.subList(0, limit);

        List<CandleResponse> candles = rows.reversed().stream()
                .map(c -> new CandleResponse(
                        c.getWeekStart().format(DATE_FMT),
                        c.getOpen(), c.getHigh(), c.getLow(), c.getClose(), c.getVolume()))
                .toList();

        String nextCursor = candles.isEmpty() ? null : candles.getFirst().time();
        return new PagedCandleResponse(candles, hasMore, nextCursor);
    }
}
