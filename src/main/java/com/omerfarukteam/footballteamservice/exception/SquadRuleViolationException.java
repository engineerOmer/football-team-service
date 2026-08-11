package com.omerfarukteam.footballteamservice.exception;

public class SquadRuleViolationException extends RuntimeException {
    public SquadRuleViolationException(String message) {
        super(message);
    }
}
