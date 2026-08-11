package com.omerfarukteam.footballteamservice.service;

import com.omerfarukteam.footballteamservice.entity.SoftDeletable;
import com.omerfarukteam.footballteamservice.exception.InactiveEntityException;
import org.springframework.stereotype.Component;

@Component
public class ActiveStateGuard {

    public void requireActive(SoftDeletable entity, String label) {
        if (!entity.isActive()) {
            throw new InactiveEntityException(
                    label + " #" + entity.getId() + " pasif durumda; bu işlem yapılamaz.");
        }
    }

    public void requireMasterActive(SoftDeletable master, String label) {
        if (!master.isActive()) {
            throw new InactiveEntityException("Üst kayıt " + label + " #" + master.getId()
                    + " pasif durumda; altındaki kayıtlar eklenemez veya değiştirilemez.");
        }
    }
}
