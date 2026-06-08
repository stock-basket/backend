package com.hanyahunya.stockbasket.api;

import com.hanyahunya.stockbasket.domain.chart.dto.CandleResponse;
import com.hanyahunya.stockbasket.domain.chart.dto.PagedCandleResponse;
import com.hanyahunya.stockbasket.domain.chart.service.CandleService;
import com.hanyahunya.stockbasket.global.response.ApiResponse;
import com.hanyahunya.stockbasket.infra.chart.ChartSseRegistry;
import com.hanyahunya.stockbasket.infra.kiwoom.KiwoomWebSocketClient;
import com.hanyahunya.stockbasket.infra.kiwoom.PriceStore;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/chart")
@RequiredArgsConstructor
public class ChartController {

    private final KiwoomWebSocketClient kiwoomWebSocketClient;
    private final ChartSseRegistry sseRegistry;
    private final PriceStore priceStore;
    private final CandleService candleService;

    /**
     * 실시간 가격 tick SSE 스트림.
     * 해당 종목이 Kiwoom에서 수신 중이 아니면 구독을 새로 시작한다.
     * 접속 시점의 현재가를 첫 이벤트로 즉시 전송하고,
     * 이후 Kiwoom tick 마다 한 번씩 전송한다.
     */
    @GetMapping("/{stockCode}/stream")
    public SseEmitter stream(@PathVariable String stockCode) {
        SseEmitter emitter = new SseEmitter(Long.MAX_VALUE);

        kiwoomWebSocketClient.subscribeForChart(stockCode);
        sseRegistry.register(stockCode, emitter);

        // 접속 시점의 현재가를 즉시 전송 (이전 데이터 없으면 생략)
        priceStore.getCurrentPrice(stockCode).ifPresent(price -> {
            try {
                String json = "{\"stockCode\":\"%s\",\"price\":%d,\"time\":\"%s\"}"
                        .formatted(stockCode, price, Instant.now());
                emitter.send(SseEmitter.event().name("snapshot").data(json));
            } catch (Exception ignored) {
            }
        });

        return emitter;
    }

    /**
     * 분봉 — 당일 09:00 이후 저장된 1분봉 목록 (마중물, 페이지네이션 없음).
     * SSE tick 스트림과 조합해 실시간 차트 구성.
     */
    @GetMapping("/{stockCode}/candles/minutes")
    public ApiResponse<List<CandleResponse>> minuteCandles(@PathVariable String stockCode) {
        return ApiResponse.ok(candleService.getMinuteCandles(stockCode));
    }

    /**
     * 일봉 cursor 페이지네이션.
     * - 초기 로드: before 없이 호출 → 최신 20개 반환
     * - 추가 로드: before=nextCursor(응답값) 로 호출 → 그 이전 limit개 반환
     * hasMore=true 이면 더 오래된 데이터가 존재.
     */
    @GetMapping("/{stockCode}/candles/daily")
    public ApiResponse<PagedCandleResponse> dailyCandles(
            @PathVariable String stockCode,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate before,
            @RequestParam(defaultValue = "20") int limit) {
        return ApiResponse.ok(candleService.getDailyCandles(stockCode, before, Math.min(limit, 500)));
    }

    /**
     * 주봉 cursor 페이지네이션.
     * - 초기 로드: before 없이 호출 → 최신 20개 반환
     * - 추가 로드: before=nextCursor 로 호출 → 그 이전 limit개 반환
     */
    @GetMapping("/{stockCode}/candles/weekly")
    public ApiResponse<PagedCandleResponse> weeklyCandles(
            @PathVariable String stockCode,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate before,
            @RequestParam(defaultValue = "20") int limit) {
        return ApiResponse.ok(candleService.getWeeklyCandles(stockCode, before, Math.min(limit, 500)));
    }
}
