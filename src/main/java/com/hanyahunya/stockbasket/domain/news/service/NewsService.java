package com.hanyahunya.stockbasket.domain.news.service;

import com.hanyahunya.stockbasket.domain.news.dto.NewsDetailResponse;
import com.hanyahunya.stockbasket.domain.news.dto.NewsResponse;
import com.hanyahunya.stockbasket.domain.news.dto.NewsSummaryResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.UUID;

public interface NewsService {

    Page<NewsResponse> getNewsByUser(UUID userId, Pageable pageable);

    Page<NewsResponse> getNewsByUserAndSentiment(UUID userId, String sentimentType, Pageable pageable);

    NewsDetailResponse getNewsDetail(Long newsId);

    Page<NewsResponse> getUrgentNews(UUID userId, Pageable pageable);

    Page<NewsResponse> getNewsByStock(String stockCode, Pageable pageable);

    Page<NewsResponse> getNewsByStockAndDateRange(String stockCode, LocalDate from, LocalDate to, Pageable pageable);

    NewsSummaryResponse getTodayNewsSummary(UUID userId);

    NewsSummaryResponse getTodayNewsSummaryByStock(String stockCode);
}
