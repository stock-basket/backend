package com.hanyahunya.stockbasket.domain.shared.service;

import com.hanyahunya.stockbasket.domain.mail.service.MailService;
import com.hanyahunya.stockbasket.domain.shared.SharedErrorCode;
import com.hanyahunya.stockbasket.domain.shared.dto.InviteRequest;
import com.hanyahunya.stockbasket.domain.shared.dto.SharedBasketCreateRequest;
import com.hanyahunya.stockbasket.domain.shared.dto.SharedBasketDetailResponse;
import com.hanyahunya.stockbasket.domain.shared.dto.SharedBasketDetailResponse.UserInfo;
import com.hanyahunya.stockbasket.domain.shared.dto.SharedBasketSummaryResponse;
import com.hanyahunya.stockbasket.domain.shared.entity.SharedBasket;
import com.hanyahunya.stockbasket.domain.shared.entity.SharedBasketInvitation;
import com.hanyahunya.stockbasket.domain.shared.repository.SharedBasketInvitationRepository;
import com.hanyahunya.stockbasket.domain.shared.repository.SharedBasketRepository;
import com.hanyahunya.stockbasket.domain.stock.StockErrorCode;
import com.hanyahunya.stockbasket.domain.stock.dto.StockAddRequest;
import com.hanyahunya.stockbasket.domain.stock.dto.StockResponse;
import com.hanyahunya.stockbasket.domain.stock.entity.Stock;
import com.hanyahunya.stockbasket.domain.stock.repository.StockRepository;
import com.hanyahunya.stockbasket.domain.user.UserErrorCode;
import com.hanyahunya.stockbasket.domain.user.dto.UserSearchResponse;
import com.hanyahunya.stockbasket.domain.user.entity.User;
import com.hanyahunya.stockbasket.domain.user.repository.UserRepository;
import com.hanyahunya.stockbasket.global.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SharedBasketServiceImpl implements SharedBasketService {

    private static final int BASKET_STOCK_LIMIT = 30;
    private static final long INVITE_EXPIRE_HOURS = 48;

    @Value("${app.base-url}")
    private String baseUrl;

    private final SharedBasketRepository sharedBasketRepository;
    private final SharedBasketInvitationRepository invitationRepository;
    private final UserRepository userRepository;
    private final StockRepository stockRepository;
    private final MailService mailService;

    @Override
    @Transactional
    public SharedBasketSummaryResponse createBasket(UUID userId, SharedBasketCreateRequest request) {
        User owner = getUser(userId);
        SharedBasket basket = SharedBasket.builder()
                .name(request.name())
                .owner(owner)
                .build();
        sharedBasketRepository.save(basket);
        return toSummary(basket, userId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SharedBasketSummaryResponse> getMyBaskets(UUID userId) {
        return sharedBasketRepository.findAllParticipating(userId)
                .stream()
                .map(b -> toSummary(b, userId))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SharedBasketDetailResponse getBasketDetail(UUID userId, Long basketId) {
        SharedBasket basket = getBasketAndVerifyAccess(userId, basketId);
        return toDetail(basket, userId);
    }

    @Override
    @Transactional
    public void deleteBasket(UUID userId, Long basketId) {
        SharedBasket basket = sharedBasketRepository.findById(basketId)
                .orElseThrow(() -> new BusinessException(SharedErrorCode.BASKET_NOT_FOUND));
        if (!basket.getOwner().getId().equals(userId)) {
            throw new BusinessException(SharedErrorCode.NOT_BASKET_OWNER);
        }
        invitationRepository.deleteAllByBasket(basket);
        sharedBasketRepository.delete(basket);
    }

    @Override
    @Transactional
    public void inviteUser(UUID inviterId, Long basketId, InviteRequest request) {
        SharedBasket basket = getBasketAndVerifyAccess(inviterId, basketId);

        User invitee = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BusinessException(UserErrorCode.USER_NOT_FOUND));

        if (invitee.getId().equals(inviterId)) {
            throw new BusinessException(SharedErrorCode.CANNOT_INVITE_SELF);
        }

        boolean alreadyMember = basket.getOwner().getId().equals(invitee.getId())
                || basket.getMembers().stream().anyMatch(m -> m.getId().equals(invitee.getId()));
        if (alreadyMember) {
            throw new BusinessException(SharedErrorCode.ALREADY_MEMBER);
        }

        if (invitationRepository.existsByBasketIdAndInviteeEmailAndAcceptedFalseAndExpiresAtAfter(
                basketId, invitee.getEmail(), LocalDateTime.now())) {
            throw new BusinessException(SharedErrorCode.INVITE_ALREADY_SENT);
        }

        User inviter = getUser(inviterId);
        String token = UUID.randomUUID().toString().replace("-", "");

        SharedBasketInvitation invitation = SharedBasketInvitation.builder()
                .basket(basket)
                .inviter(inviter)
                .inviteeEmail(invitee.getEmail())
                .token(token)
                .expiresAt(LocalDateTime.now().plusHours(INVITE_EXPIRE_HOURS))
                .build();
        invitationRepository.save(invitation);

        String acceptUrl = baseUrl + "/api/shared-baskets/invitations/accept?token=" + token;

        mailService.sendTemplate(
                List.of(invitee.getEmail()),
                "[StockBasket] " + inviter.getNickname() + "님이 공용 바구니에 초대했습니다.",
                "shared-basket/invitation",
                Map.of(
                        "inviterNickname", inviter.getNickname(),
                        "basketName", basket.getName(),
                        "acceptUrl", acceptUrl,
                        "expireHours", INVITE_EXPIRE_HOURS
                )
        );
    }

    @Override
    @Transactional
    public SharedBasketSummaryResponse acceptInvite(String token) {
        SharedBasketInvitation invitation = invitationRepository.findByToken(token)
                .orElseThrow(() -> new BusinessException(SharedErrorCode.INVITE_NOT_FOUND));

        if (invitation.isAccepted()) {
            throw new BusinessException(SharedErrorCode.INVITE_ALREADY_ACCEPTED);
        }
        if (invitation.isExpired()) {
            throw new BusinessException(SharedErrorCode.INVITE_EXPIRED);
        }

        User invitee = userRepository.findByEmail(invitation.getInviteeEmail())
                .orElseThrow(() -> new BusinessException(UserErrorCode.USER_NOT_FOUND));

        SharedBasket basket = invitation.getBasket();
        basket.getMembers().add(invitee);
        invitation.accept();

        return toSummary(basket, invitee.getId());
    }

    @Override
    @Transactional
    public void leaveBasket(UUID userId, Long basketId) {
        SharedBasket basket = sharedBasketRepository.findById(basketId)
                .orElseThrow(() -> new BusinessException(SharedErrorCode.BASKET_NOT_FOUND));
        if (basket.getOwner().getId().equals(userId)) {
            throw new BusinessException(SharedErrorCode.OWNER_CANNOT_LEAVE);
        }
        boolean removed = basket.getMembers().removeIf(m -> m.getId().equals(userId));
        if (!removed) {
            throw new BusinessException(SharedErrorCode.NOT_BASKET_MEMBER);
        }
    }

    @Override
    @Transactional
    public void removeMember(UUID ownerId, Long basketId, UUID memberId) {
        SharedBasket basket = sharedBasketRepository.findById(basketId)
                .orElseThrow(() -> new BusinessException(SharedErrorCode.BASKET_NOT_FOUND));
        if (!basket.getOwner().getId().equals(ownerId)) {
            throw new BusinessException(SharedErrorCode.NOT_BASKET_OWNER);
        }
        boolean removed = basket.getMembers().removeIf(m -> m.getId().equals(memberId));
        if (!removed) {
            throw new BusinessException(SharedErrorCode.NOT_BASKET_MEMBER);
        }
    }

    @Override
    @Transactional
    public void addStock(UUID userId, Long basketId, StockAddRequest request) {
        SharedBasket basket = getBasketAndVerifyAccess(userId, basketId);
        Stock stock = stockRepository.findById(request.stockCode())
                .orElseThrow(() -> new BusinessException(StockErrorCode.STOCK_NOT_FOUND));
        if (basket.getStocks().containsKey(stock.getStockCode())) {
            throw new BusinessException(StockErrorCode.STOCK_ALREADY_IN_BASKET);
        }
        if (basket.getStocks().size() >= BASKET_STOCK_LIMIT) {
            throw new BusinessException(SharedErrorCode.BASKET_STOCK_LIMIT_EXCEEDED);
        }
        basket.getStocks().put(stock.getStockCode(), stock);
    }

    @Override
    @Transactional
    public void removeStock(UUID userId, Long basketId, String stockCode) {
        SharedBasket basket = getBasketAndVerifyAccess(userId, basketId);
        if (!basket.getStocks().containsKey(stockCode)) {
            throw new BusinessException(SharedErrorCode.STOCK_NOT_IN_BASKET);
        }
        basket.getStocks().remove(stockCode);
    }

    @Override
    @Transactional(readOnly = true)
    public UserSearchResponse findUserByEmail(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException(UserErrorCode.USER_NOT_FOUND));
        return new UserSearchResponse(user.getEmail(), user.getNickname());
    }

    // ── helpers ─────────────────────────────────────────────────────────────────

    private SharedBasket getBasketAndVerifyAccess(UUID userId, Long basketId) {
        SharedBasket basket = sharedBasketRepository.findById(basketId)
                .orElseThrow(() -> new BusinessException(SharedErrorCode.BASKET_NOT_FOUND));
        boolean isParticipant = basket.getOwner().getId().equals(userId)
                || basket.getMembers().stream().anyMatch(m -> m.getId().equals(userId));
        if (!isParticipant) {
            throw new BusinessException(SharedErrorCode.ACCESS_DENIED);
        }
        return basket;
    }

    private User getUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(UserErrorCode.USER_NOT_FOUND));
    }

    private SharedBasketSummaryResponse toSummary(SharedBasket basket, UUID currentUserId) {
        return new SharedBasketSummaryResponse(
                basket.getId(),
                basket.getName(),
                basket.getOwner().getNickname(),
                basket.getOwner().getId().equals(currentUserId),
                basket.getMembers().size(),
                basket.getStocks().size()
        );
    }

    private SharedBasketDetailResponse toDetail(SharedBasket basket, UUID currentUserId) {
        UserInfo ownerInfo = new UserInfo(
                basket.getOwner().getId(),
                basket.getOwner().getEmail(),
                basket.getOwner().getNickname()
        );
        List<UserInfo> memberInfos = basket.getMembers().stream()
                .map(m -> new UserInfo(m.getId(), m.getEmail(), m.getNickname()))
                .toList();
        List<StockResponse> stockResponses = basket.getStocks().values().stream()
                .map(s -> new StockResponse(s.getStockCode(), s.getName(), s.getMarket().name(), 0, 0, 0))
                .toList();
        return new SharedBasketDetailResponse(
                basket.getId(),
                basket.getName(),
                basket.getOwner().getId().equals(currentUserId),
                ownerInfo,
                memberInfos,
                stockResponses
        );
    }
}
