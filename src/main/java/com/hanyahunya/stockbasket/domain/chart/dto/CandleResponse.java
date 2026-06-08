package com.hanyahunya.stockbasket.domain.chart.dto;

public record CandleResponse(
        String time,
        long open,
        long high,
        long low,
        long close,
        long volume
) {}
