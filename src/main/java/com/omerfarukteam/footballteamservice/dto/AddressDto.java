package com.omerfarukteam.footballteamservice.dto;

import com.omerfarukteam.footballteamservice.enums.AddressType;

public record AddressDto(
        AddressType type,
        String street,
        String city,
        String district,
        String country,
        String postalCode
) {
}
