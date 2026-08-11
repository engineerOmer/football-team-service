package com.omerfarukteam.footballteamservice.config;

import com.omerfarukteam.footballteamservice.enums.TeamCategory;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

@ConfigurationProperties(prefix = "app.squad")
public record SquadRuleProperties(Map<TeamCategory, Limits> rules) {

    public SquadRuleProperties {
        rules = (rules != null) ? rules : Map.of();
    }

    public Limits limitsFor(TeamCategory category) {
        return (category != null) ? rules.get(category) : null;
    }

    public record Limits(int maxPlayers, int maxForeign, int maxGoalkeepers) {
    }
}
