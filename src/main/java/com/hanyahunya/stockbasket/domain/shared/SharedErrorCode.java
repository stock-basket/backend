package com.hanyahunya.stockbasket.domain.shared;

import com.hanyahunya.stockbasket.global.exception.ErrorCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum SharedErrorCode implements ErrorCode {
    BASKET_NOT_FOUND("SHARED_404", HttpStatus.NOT_FOUND, "공용 바구니를 찾을 수 없습니다."),
    ACCESS_DENIED("SHARED_403", HttpStatus.FORBIDDEN, "바구니에 접근할 권한이 없습니다."),
    NOT_BASKET_OWNER("SHARED_403_OWNER", HttpStatus.FORBIDDEN, "바구니 소유자만 수행할 수 있습니다."),
    NOT_BASKET_MEMBER("SHARED_404_MEMBER", HttpStatus.NOT_FOUND, "해당 멤버를 찾을 수 없습니다."),
    OWNER_CANNOT_LEAVE("SHARED_400_LEAVE", HttpStatus.BAD_REQUEST, "소유자는 바구니를 나갈 수 없습니다. 삭제를 이용해 주세요."),
    ALREADY_MEMBER("SHARED_409_MEMBER", HttpStatus.CONFLICT, "이미 바구니의 멤버입니다."),
    CANNOT_INVITE_SELF("SHARED_400_SELF", HttpStatus.BAD_REQUEST, "자기 자신을 초대할 수 없습니다."),
    INVITE_ALREADY_SENT("SHARED_409_INVITE", HttpStatus.CONFLICT, "이미 초대 메일이 발송된 사용자입니다."),
    INVITE_NOT_FOUND("SHARED_404_INVITE", HttpStatus.NOT_FOUND, "초대 정보를 찾을 수 없습니다."),
    INVITE_ALREADY_ACCEPTED("SHARED_409_ACCEPTED", HttpStatus.CONFLICT, "이미 수락된 초대입니다."),
    INVITE_EXPIRED("SHARED_400_EXPIRED", HttpStatus.BAD_REQUEST, "만료된 초대입니다."),
    BASKET_STOCK_LIMIT_EXCEEDED("SHARED_400_LIMIT", HttpStatus.BAD_REQUEST, "공용 바구니 종목 한도를 초과했습니다."),
    STOCK_NOT_IN_BASKET("SHARED_404_STOCK", HttpStatus.NOT_FOUND, "바구니에 담겨있지 않은 종목입니다.");

    private final String code;
    private final HttpStatus status;
    private final String message;
}
