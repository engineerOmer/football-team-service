package com.omerfarukteam.footballteamservice.exception;

public class InactiveEntityException extends RuntimeException {
    public InactiveEntityException(String message) {
        super(message);
    }
}
