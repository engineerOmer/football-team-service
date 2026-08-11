package com.omerfarukteam.footballteamservice.entity;

import com.omerfarukteam.footballteamservice.entity.vo.Address;
import com.omerfarukteam.footballteamservice.entity.vo.Identity;
import com.omerfarukteam.footballteamservice.enums.Position;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "player")
@Getter
@Setter
@NoArgsConstructor
public class Player implements SoftDeletable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Embedded
    private Identity identity;

    @ElementCollection
    @CollectionTable(
            name = "player_address",
            joinColumns = @JoinColumn(name = "player_id")
    )
    private Set<Address> addresses = new LinkedHashSet<>();

    public void replaceAddresses(Collection<Address> newAddresses) {
        this.addresses.clear();
        this.addresses.addAll(newAddresses);
    }

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Position position;

    @Column(name = "shirt_number")
    private Integer shirtNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @Column(nullable = false)
    private boolean active = true;

    public void deactivate() {
        this.active = false;
    }

    public void reactivate() {
        this.active = true;
    }
}
