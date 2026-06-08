package com.hanyahunya.stockbasket.domain.shared.repository;

import com.hanyahunya.stockbasket.domain.shared.entity.SharedBasket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface SharedBasketRepository extends JpaRepository<SharedBasket, Long> {

    @Query("SELECT DISTINCT sb FROM SharedBasket sb LEFT JOIN sb.members m WHERE sb.owner.id = :userId OR m.id = :userId")
    List<SharedBasket> findAllParticipating(@Param("userId") UUID userId);
}
