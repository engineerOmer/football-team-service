package com.omerfarukteam.footballteamservice.entity.vo;

import com.omerfarukteam.footballteamservice.enums.AddressType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Embeddable
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class Address {

    @Enumerated(EnumType.STRING)
    @Column(name = "address_type", length = 20)
    private AddressType type;

    @Column(name = "street", length = 200)
    private String street;

    @Column(name = "city", length = 60)
    private String city;

    @Column(name = "district", length = 60)
    private String district;

    @Column(name = "country", length = 2)
    private String country;

    @Column(name = "postal_code", length = 10)
    private String postalCode;
}
