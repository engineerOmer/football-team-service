package com.omerfarukteam.footballteamservice.mapper;

import com.omerfarukteam.footballteamservice.dto.TeamResponse;
import com.omerfarukteam.footballteamservice.entity.Team;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface TeamMapper {

    @Mapping(target = "clubId", source = "team.club.id")
    @Mapping(target = "playerCount", source = "activePlayerCount")
    TeamResponse toResponse(Team team, int activePlayerCount);
}
