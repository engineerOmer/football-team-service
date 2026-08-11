package com.omerfarukteam.footballteamservice.mapper;

import com.omerfarukteam.footballteamservice.dto.ClubRequest;
import com.omerfarukteam.footballteamservice.dto.ClubResponse;
import com.omerfarukteam.footballteamservice.entity.Club;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface ClubMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "teams", ignore = true)
    @Mapping(target = "active", ignore = true)
    Club toEntity(ClubRequest request);

    ClubResponse toResponse(Club club);
}
