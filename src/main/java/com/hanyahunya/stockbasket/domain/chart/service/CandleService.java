package com.hanyahunya.stockbasket.domain.chart.service;

import com.hanyahunya.stockbasket.domain.chart.dto.CandleResponse;
import com.hanyahunya.stockbasket.domain.chart.dto.PagedCandleResponse;

import java.time.LocalDate;
import java.util.List;

public interface CandleService {

    /** 당일 분봉 전체 (마중물) */
    List<CandleResponse> getMinuteCandles(String stockCode);

    /**
     * 일봉 cursor 페이지네이션.
     * before=null → 최신 limit개 반환 (초기 마중물)
     * before=날짜 → 그 날짜 이전 limit개 반환 (추가 로드)
     */
    PagedCandleResponse getDailyCandles(String stockCode, LocalDate before, int limit);

    /**
     * 주봉 cursor 페이지네이션.
     * before=null → 최신 limit개 반환 (초기 마중물)
     * before=날짜 → 그 날짜 이전 limit개 반환 (추가 로드)
     */
    PagedCandleResponse getWeeklyCandles(String stockCode, LocalDate before, int limit);
}
