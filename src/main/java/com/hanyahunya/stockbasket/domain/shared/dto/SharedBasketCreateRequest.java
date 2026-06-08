package com.hanyahunya.stockbasket.domain.shared.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SharedBasketCreateRequest(
        @NotBlank @Size(max = 30) String name
) {}
