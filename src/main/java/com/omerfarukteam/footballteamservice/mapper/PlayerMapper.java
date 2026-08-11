package com.omerfarukteam.footballteamservice.mapper;

import com.omerfarukteam.footballteamservice.dto.AddressDto;
import com.omerfarukteam.footballteamservice.dto.PlayerRequest;
import com.omerfarukteam.footballteamservice.dto.PlayerResponse;
import com.omerfarukteam.footballteamservice.entity.Player;
import com.omerfarukteam.footballteamservice.entity.vo.Address;
import org.mapstruct.InheritConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper
public interface PlayerMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "team", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "identity.firstName", source = "firstName")
    @Mapping(target = "identity.lastName", source = "lastName")
    @Mapping(target = "identity.nationalId", source = "nationalId")
    @Mapping(target = "identity.birthDate", source = "birthDate")
    @Mapping(target = "identity.nationality", source = "nationality")
    Player toEntity(PlayerRequest request);

    @Mapping(target = "firstName", source = "identity.firstName")
    @Mapping(target = "lastName", source = "identity.lastName")
    @Mapping(target = "nationality", source = "identity.nationality")
    @Mapping(target = "teamId", source = "team.id")
    @Mapping(target = "foreign", expression = "java(isForeign(player))")
    PlayerResponse toResponse(Player player);

    @InheritConfiguration(name = "toEntity")
    @Mapping(target = "addresses", ignore = true)
    void updateEntity(@MappingTarget Player player, PlayerRequest request);

    default Address toAddress(AddressDto dto) {
        return dto == null ? null : new Address(
                dto.type(), dto.street(), dto.city(),
                dto.district(), dto.country(), dto.postalCode());
    }

    AddressDto toDto(Address address);

    default boolean isForeign(Player player) {
        String nationality = player.getIdentity() != null ? player.getIdentity().getNationality() : null;
        String clubCountry = (player.getTeam() != null && player.getTeam().getClub() != null)
                ? player.getTeam().getClub().getCountry()
                : null;
        return nationality != null && clubCountry != null && !nationality.equalsIgnoreCase(clubCountry);
    }
}
