package com.hanyahunya.stockbasket.domain.shared.repository;

import com.hanyahunya.stockbasket.domain.shared.entity.SharedBasket;
import com.hanyahunya.stockbasket.domain.shared.entity.SharedBasketInvitation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;

public interface SharedBasketInvitationRepository extends JpaRepository<SharedBasketInvitation, Long> {

    Optional<SharedBasketInvitation> findByToken(String token);

    boolean existsByBasketIdAndInviteeEmailAndAcceptedFalseAndExpiresAtAfter(
            Long basketId, String inviteeEmail, LocalDateTime now);

    void deleteAllByBasket(SharedBasket basket);
}
