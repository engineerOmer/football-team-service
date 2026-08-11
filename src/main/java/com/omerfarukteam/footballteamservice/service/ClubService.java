package com.omerfarukteam.footballteamservice.service;

import com.omerfarukteam.footballteamservice.dto.ClubRequest;
import com.omerfarukteam.footballteamservice.dto.ClubResponse;
import com.omerfarukteam.footballteamservice.dto.PageResponse;
import com.omerfarukteam.footballteamservice.entity.Club;
import com.omerfarukteam.footballteamservice.entity.Player;
import com.omerfarukteam.footballteamservice.entity.Team;
import com.omerfarukteam.footballteamservice.event.PlayerDeactivatedEvent;
import com.omerfarukteam.footballteamservice.exception.InactiveEntityException;
import com.omerfarukteam.footballteamservice.exception.ResourceNotFoundException;
import com.omerfarukteam.footballteamservice.mapper.ClubMapper;
import com.omerfarukteam.footballteamservice.messaging.OutboxWriter;
import com.omerfarukteam.footballteamservice.metrics.FootballMetrics;
import com.omerfarukteam.footballteamservice.repository.ClubRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class ClubService {

    private final ClubRepository clubRepository;
    private final ClubMapper clubMapper;
    private final OutboxWriter outboxWriter;
    private final FootballMetrics metrics;

    @Transactional(readOnly = true)
    public PageResponse<ClubResponse> findAll(Pageable pageable) {
        return PageResponse.of(clubRepository.findByActiveTrue(pageable), clubMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ClubResponse getById(Long id) {
        return clubMapper.toResponse(getEntity(id));
    }

    public ClubResponse create(ClubRequest request) {
        return clubMapper.toResponse(clubRepository.save(clubMapper.toEntity(request)));
    }

    public void delete(Long id) {
        Club club = getEntity(id);
        if (!club.isActive()) {
            throw new InactiveEntityException("Kulüp #" + id + " zaten pasif.");
        }

        long now = System.currentTimeMillis();
        List<Long> deactivatedPlayerIds = new ArrayList<>();
        for (Team team : club.getTeams()) {
            for (Player player : team.getPlayers()) {
                if (player.isActive()) {
                    player.deactivate();
                    deactivatedPlayerIds.add(player.getId());
                }
            }
            team.deactivate();
        }
        club.deactivate();
        clubRepository.save(club);

        deactivatedPlayerIds.forEach(playerId ->
                outboxWriter.recordPlayerDeactivated(new PlayerDeactivatedEvent(playerId, null, now)));
        metrics.playerDeactivated(deactivatedPlayerIds.size());
    }

    public ClubResponse reactivate(Long id) {
        Club club = getEntity(id);
        if (club.isActive()) {
            throw new InactiveEntityException("Kulüp #" + id + " zaten aktif.");
        }
        club.reactivate();
        return clubMapper.toResponse(clubRepository.save(club));
    }

    public Club getEntity(Long id) {
        return clubRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Kulüp bulunamadı: " + id));
    }
}
