package com.hanyahunya.stockbasket.infra.kiwoom;

import com.hanyahunya.stockbasket.domain.stock.repository.StockRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class KiwoomChartRefreshScheduler {

    private final StockRepository stockRepository;
    private final KiwoomChartIngestionService ingestionService;

    /** 평일 05:00 — 서버 다운 기간 중 생긴 차트 공백을 장 시작 전에 보정 */
    @Scheduled(cron = "0 0 5 * * MON-FRI", zone = "Asia/Seoul")
    public void refreshAll() {
        List<String> stockCodes = stockRepository.findAllRegisteredStockCodes();
        log.info("[ChartRefresh] 갭 보정 시작 — 대상 종목 {}개", stockCodes.size());
        stockCodes.forEach(ingestionService::refreshHistory);
    }
}
