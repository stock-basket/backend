package com.hanyahunya.stockbasket.domain.chart.dto;

import java.util.List;

/**
 * 커서 기반 페이지네이션 응답.
 * 초기 요청(before 없음): 최신 N개
 * 추가 요청: before=nextCursor 로 그 이전 데이터
 */
public record PagedCandleResponse(
        List<CandleResponse> candles,
        boolean hasMore,
        String nextCursor   // 반환된 캔들 중 가장 오래된 날짜 — 다음 요청의 before 값
) {}
