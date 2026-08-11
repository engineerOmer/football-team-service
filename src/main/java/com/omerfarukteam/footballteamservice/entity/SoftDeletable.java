package com.omerfarukteam.footballteamservice.entity;

public interface SoftDeletable {
    Long getId();

    boolean isActive();

    void deactivate();

    void reactivate();
}
