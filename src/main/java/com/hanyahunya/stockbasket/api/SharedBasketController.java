package com.hanyahunya.stockbasket.api;

import com.hanyahunya.stockbasket.domain.shared.dto.InviteRequest;
import com.hanyahunya.stockbasket.domain.shared.dto.SharedBasketCreateRequest;
import com.hanyahunya.stockbasket.domain.shared.dto.SharedBasketDetailResponse;
import com.hanyahunya.stockbasket.domain.shared.dto.SharedBasketSummaryResponse;
import com.hanyahunya.stockbasket.domain.shared.service.SharedBasketService;
import com.hanyahunya.stockbasket.domain.stock.dto.StockAddRequest;
import com.hanyahunya.stockbasket.domain.user.dto.UserSearchResponse;
import com.hanyahunya.stockbasket.global.response.ApiResponse;
import com.hanyahunya.stockbasket.global.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 공용 바구니 관련 엔드포인트.
 *
 * <p>모든 요청: Authorization: Bearer {access_token} 필요.
 */
@RestController
@RequestMapping("/api/shared-baskets")
@RequiredArgsConstructor
public class SharedBasketController {

    private final SharedBasketService sharedBasketService;

    /**
     * 이메일로 초대할 유저 검색 (초대 전 확인용).
     *
     * <pre>GET /api/shared-baskets/users/search?email={email}</pre>
     * <ul>
     *   <li>실패: 404 — 존재하지 않는 이메일</li>
     * </ul>
     */
    @GetMapping("/users/search")
    public ResponseEntity<ApiResponse<UserSearchResponse>> searchUser(
            @RequestParam String email
    ) {
        return ResponseEntity.ok(ApiResponse.ok(sharedBasketService.findUserByEmail(email)));
    }

    /**
     * 공용 바구니 생성.
     *
     * <pre>POST /api/shared-baskets</pre>
     */
    @PostMapping
    public ResponseEntity<ApiResponse<SharedBasketSummaryResponse>> createBasket(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody @Valid SharedBasketCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(sharedBasketService.createBasket(principal.getUserId(), request)));
    }

    /**
     * 내가 참여 중인 공용 바구니 목록 (소유 + 멤버).
     *
     * <pre>GET /api/shared-baskets</pre>
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<SharedBasketSummaryResponse>>> getMyBaskets(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(ApiResponse.ok(sharedBasketService.getMyBaskets(principal.getUserId())));
    }

    /**
     * 공용 바구니 상세 조회 (멤버 목록 + 종목 목록).
     *
     * <pre>GET /api/shared-baskets/{basketId}</pre>
     * <ul>
     *   <li>실패: 404 — 바구니 없음</li>
     *   <li>실패: 403 — 접근 권한 없음</li>
     * </ul>
     */
    @GetMapping("/{basketId}")
    public ResponseEntity<ApiResponse<SharedBasketDetailResponse>> getBasketDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long basketId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(sharedBasketService.getBasketDetail(principal.getUserId(), basketId)));
    }

    /**
     * 공용 바구니 삭제 (소유자 전용).
     *
     * <pre>DELETE /api/shared-baskets/{basketId}</pre>
     * <ul>
     *   <li>실패: 403 — 소유자가 아님</li>
     * </ul>
     */
    @DeleteMapping("/{basketId}")
    public ResponseEntity<ApiResponse<Void>> deleteBasket(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long basketId
    ) {
        sharedBasketService.deleteBasket(principal.getUserId(), basketId);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    /**
     * 공용 바구니에 유저 초대 (이메일 발송).
     *
     * <pre>POST /api/shared-baskets/{basketId}/invite</pre>
     * <ul>
     *   <li>실패: 404 — 가입되지 않은 이메일</li>
     *   <li>실패: 409 — 이미 멤버 또는 초대 발송된 경우</li>
     *   <li>실패: 400 — 자기 자신 초대</li>
     * </ul>
     */
    @PostMapping("/{basketId}/invite")
    public ResponseEntity<ApiResponse<Void>> inviteUser(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long basketId,
            @RequestBody @Valid InviteRequest request
    ) {
        sharedBasketService.inviteUser(principal.getUserId(), basketId, request);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    /**
     * 초대 수락 (이메일 버튼 클릭 → 인증 불필요).
     *
     * <pre>GET /api/shared-baskets/invitations/accept?token={token}</pre>
     * <ul>
     *   <li>실패: 404 — 유효하지 않은 토큰</li>
     *   <li>실패: 409 — 이미 수락된 초대</li>
     *   <li>실패: 400 — 만료된 초대 (48시간 초과)</li>
     * </ul>
     */
    @GetMapping("/invitations/accept")
    public ResponseEntity<ApiResponse<SharedBasketSummaryResponse>> acceptInvite(
            @RequestParam String token
    ) {
        return ResponseEntity.ok(ApiResponse.ok(sharedBasketService.acceptInvite(token)));
    }

    /**
     * 공용 바구니 나가기 (소유자 제외).
     *
     * <pre>DELETE /api/shared-baskets/{basketId}/leave</pre>
     * <ul>
     *   <li>실패: 400 — 소유자는 나갈 수 없음 (삭제 이용)</li>
     * </ul>
     */
    @DeleteMapping("/{basketId}/leave")
    public ResponseEntity<ApiResponse<Void>> leaveBasket(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long basketId
    ) {
        sharedBasketService.leaveBasket(principal.getUserId(), basketId);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    /**
     * 멤버 강제 퇴장 (소유자 전용).
     *
     * <pre>DELETE /api/shared-baskets/{basketId}/members/{memberId}</pre>
     */
    @DeleteMapping("/{basketId}/members/{memberId}")
    public ResponseEntity<ApiResponse<Void>> removeMember(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long basketId,
            @PathVariable UUID memberId
    ) {
        sharedBasketService.removeMember(principal.getUserId(), basketId, memberId);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    /**
     * 공용 바구니에 종목 추가 (멤버 전원 가능).
     *
     * <pre>POST /api/shared-baskets/{basketId}/stocks</pre>
     */
    @PostMapping("/{basketId}/stocks")
    public ResponseEntity<ApiResponse<Void>> addStock(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long basketId,
            @RequestBody @Valid StockAddRequest request
    ) {
        sharedBasketService.addStock(principal.getUserId(), basketId, request);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    /**
     * 공용 바구니에서 종목 제거 (멤버 전원 가능).
     *
     * <pre>DELETE /api/shared-baskets/{basketId}/stocks/{stockCode}</pre>
     */
    @DeleteMapping("/{basketId}/stocks/{stockCode}")
    public ResponseEntity<ApiResponse<Void>> removeStock(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long basketId,
            @PathVariable String stockCode
    ) {
        sharedBasketService.removeStock(principal.getUserId(), basketId, stockCode);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }
}
