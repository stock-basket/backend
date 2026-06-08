package com.hanyahunya.stockbasket.domain.shared.service;

import com.hanyahunya.stockbasket.domain.shared.dto.InviteRequest;
import com.hanyahunya.stockbasket.domain.shared.dto.SharedBasketCreateRequest;
import com.hanyahunya.stockbasket.domain.shared.dto.SharedBasketDetailResponse;
import com.hanyahunya.stockbasket.domain.shared.dto.SharedBasketSummaryResponse;
import com.hanyahunya.stockbasket.domain.stock.dto.StockAddRequest;
import com.hanyahunya.stockbasket.domain.user.dto.UserSearchResponse;

import java.util.List;
import java.util.UUID;

public interface SharedBasketService {

    SharedBasketSummaryResponse createBasket(UUID userId, SharedBasketCreateRequest request);

    List<SharedBasketSummaryResponse> getMyBaskets(UUID userId);

    SharedBasketDetailResponse getBasketDetail(UUID userId, Long basketId);

    void deleteBasket(UUID userId, Long basketId);

    void inviteUser(UUID inviterId, Long basketId, InviteRequest request);

    SharedBasketSummaryResponse acceptInvite(String token);

    void leaveBasket(UUID userId, Long basketId);

    void removeMember(UUID ownerId, Long basketId, UUID memberId);

    void addStock(UUID userId, Long basketId, StockAddRequest request);

    void removeStock(UUID userId, Long basketId, String stockCode);

    UserSearchResponse findUserByEmail(String email);
}
