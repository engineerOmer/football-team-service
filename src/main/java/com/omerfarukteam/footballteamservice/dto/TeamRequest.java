package com.omerfarukteam.footballteamservice.dto;

import com.omerfarukteam.footballteamservice.enums.TeamCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record TeamRequest(
        @NotBlank String name,
        @NotNull TeamCategory category,
        @NotNull Long clubId
) {
}
