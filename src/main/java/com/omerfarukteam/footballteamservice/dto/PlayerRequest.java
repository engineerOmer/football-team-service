package com.omerfarukteam.footballteamservice.dto;

import com.omerfarukteam.footballteamservice.enums.Position;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record PlayerRequest(
        @NotBlank String firstName,
        @NotBlank String lastName,
        String nationalId,
        LocalDate birthDate,
        @NotBlank @Size(min = 2, max = 2) String nationality,
        @NotNull Position position,
        Integer shirtNumber,
        List<@Valid AddressDto> addresses
) {
}
