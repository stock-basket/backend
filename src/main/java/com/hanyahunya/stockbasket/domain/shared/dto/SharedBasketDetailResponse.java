package com.hanyahunya.stockbasket.domain.shared.dto;

import com.hanyahunya.stockbasket.domain.stock.dto.StockResponse;

import java.util.List;
import java.util.UUID;

public record SharedBasketDetailResponse(
        Long id,
        String name,
        boolean isOwner,
        UserInfo owner,
        List<UserInfo> members,
        List<StockResponse> stocks
) {
    public record UserInfo(UUID id, String email, String nickname) {}
}
