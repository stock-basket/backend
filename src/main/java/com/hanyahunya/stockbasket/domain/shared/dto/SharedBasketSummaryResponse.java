package com.hanyahunya.stockbasket.domain.shared.dto;

public record SharedBasketSummaryResponse(
        Long id,
        String name,
        String ownerNickname,
        boolean isOwner,
        int memberCount,
        int stockCount
) {}
