package com.omerfarukteam.footballteamservice.service;

import com.omerfarukteam.footballteamservice.config.SquadRuleProperties;
import com.omerfarukteam.footballteamservice.entity.Player;
import com.omerfarukteam.footballteamservice.entity.Team;
import com.omerfarukteam.footballteamservice.enums.Position;
import com.omerfarukteam.footballteamservice.exception.SquadRuleViolationException;
import com.omerfarukteam.footballteamservice.metrics.FootballMetrics;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class SquadRuleValidator {

    private final FootballMetrics metrics;
    private final SquadRuleProperties properties;

    public void validate(Team team, Player candidate) {
        SquadRuleProperties.Limits limits = properties.limitsFor(team.getCategory());
        if (limits == null) {
            return;
        }

        List<Player> squad = team.getPlayers().stream()
                .filter(Player::isActive)
                .toList();
        String clubCountry = team.getClub().getCountry();

        if (squad.size() >= limits.maxPlayers()) {
            metrics.ruleViolation(FootballMetrics.RULE_MAX_PLAYERS);
            throw new SquadRuleViolationException(
                    "Bir takımda en fazla " + limits.maxPlayers() + " oyuncu tanımlanabilir.");
        }

        if (candidate.getPosition() == Position.GOALKEEPER) {
            long goalkeepers = squad.stream()
                    .filter(p -> p.getPosition() == Position.GOALKEEPER)
                    .count();
            if (goalkeepers >= limits.maxGoalkeepers()) {
                metrics.ruleViolation(FootballMetrics.RULE_MAX_GOALKEEPERS);
                throw new SquadRuleViolationException(
                        "Bir takımda en fazla " + limits.maxGoalkeepers() + " kaleci tanımlanabilir.");
            }
        }

        if (isForeign(candidate, clubCountry)) {
            long foreigners = squad.stream()
                    .filter(p -> isForeign(p, clubCountry))
                    .count();
            if (foreigners >= limits.maxForeign()) {
                metrics.ruleViolation(FootballMetrics.RULE_MAX_FOREIGN);
                throw new SquadRuleViolationException(
                        "Bir takımda en fazla " + limits.maxForeign() + " yabancı oyuncu olabilir.");
            }
        }
    }

    public void validateUpdate(Team team, Player current, Position newPosition, String newNationality) {
        SquadRuleProperties.Limits limits = properties.limitsFor(team.getCategory());
        if (limits == null) {
            return;
        }

        List<Player> others = team.getPlayers().stream()
                .filter(Player::isActive)
                .filter(p -> !isSame(p, current))
                .toList();
        String clubCountry = team.getClub().getCountry();

        boolean becomesGoalkeeper =
                newPosition == Position.GOALKEEPER && current.getPosition() != Position.GOALKEEPER;
        if (becomesGoalkeeper) {
            long goalkeepers = others.stream()
                    .filter(p -> p.getPosition() == Position.GOALKEEPER)
                    .count();
            if (goalkeepers >= limits.maxGoalkeepers()) {
                metrics.ruleViolation(FootballMetrics.RULE_MAX_GOALKEEPERS);
                throw new SquadRuleViolationException(
                        "Bir takımda en fazla " + limits.maxGoalkeepers() + " kaleci tanımlanabilir.");
            }
        }

        boolean wasForeign = isForeign(current, clubCountry);
        boolean willBeForeign = isForeign(newNationality, clubCountry);
        if (willBeForeign && !wasForeign) {
            long foreigners = others.stream()
                    .filter(p -> isForeign(p, clubCountry))
                    .count();
            if (foreigners >= limits.maxForeign()) {
                metrics.ruleViolation(FootballMetrics.RULE_MAX_FOREIGN);
                throw new SquadRuleViolationException(
                        "Bir takımda en fazla " + limits.maxForeign() + " yabancı oyuncu olabilir.");
            }
        }
    }

    private boolean isSame(Player a, Player b) {
        return a == b || (a.getId() != null && a.getId().equals(b.getId()));
    }

    public boolean isForeign(Player player, String clubCountry) {
        String nationality = player.getIdentity() != null ? player.getIdentity().getNationality() : null;
        return isForeign(nationality, clubCountry);
    }

    public boolean isForeign(String nationality, String clubCountry) {
        return nationality != null && clubCountry != null && !nationality.equalsIgnoreCase(clubCountry);
    }
}
