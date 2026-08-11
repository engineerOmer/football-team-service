package com.omerfarukteam.footballteamservice.dto;

import com.omerfarukteam.footballteamservice.enums.TransferType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TransferRequest(
        @NotNull Long toTeamId,
        @NotNull TransferType type,

        LocalDate transferDate,
        BigDecimal fee,
        @Size(min = 3, max = 3) String currency
) {
}
