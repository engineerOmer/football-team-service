package com.omerfarukteam.footballteamservice.controller;

import com.omerfarukteam.footballteamservice.dto.PlayerResponse;
import com.omerfarukteam.footballteamservice.dto.PlayerRequest;
import com.omerfarukteam.footballteamservice.dto.PlayerSpellResponse;
import com.omerfarukteam.footballteamservice.dto.TransferRequest;
import com.omerfarukteam.footballteamservice.enums.Position;
import com.omerfarukteam.footballteamservice.search.PlayerDocument;
import com.omerfarukteam.footballteamservice.search.PlayerIndexService;
import com.omerfarukteam.footballteamservice.dto.MatchAppearanceResponse;
import com.omerfarukteam.footballteamservice.dto.PageResponse;
import com.omerfarukteam.footballteamservice.dto.PlayerStatsResponse;
import com.omerfarukteam.footballteamservice.service.PlayerService;
import com.omerfarukteam.footballteamservice.service.PlayerStatsService;
import com.omerfarukteam.footballteamservice.service.TransferService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/players")
@RequiredArgsConstructor
public class PlayerController {

    private final PlayerService playerService;
    private final PlayerIndexService playerIndexService;
    private final TransferService transferService;
    private final PlayerStatsService playerStatsService;

    @GetMapping("/{id}")
    public PlayerResponse get(@PathVariable Long id) {
        return playerService.getById(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        playerService.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}")
    public PlayerResponse update(@PathVariable Long id,
                                 @Valid @RequestBody PlayerRequest request) {
        return playerService.update(id, request);
    }

    @PostMapping("/{id}/reactivate")
    public PlayerResponse reactivate(@PathVariable Long id) {
        return playerService.reactivate(id);
    }

    @GetMapping("/{id}/history")
    public List<PlayerSpellResponse> history(@PathVariable Long id) {
        return playerService.getHistory(id);
    }

    @PostMapping("/{id}/transfer")
    public PlayerResponse transfer(@PathVariable Long id, @Valid @RequestBody TransferRequest request) {
        return transferService.transfer(id, request);
    }

    @GetMapping("/{id}/stats")
    public PlayerStatsResponse stats(@PathVariable Long id,
                                     @RequestParam(required = false) Long seasonId,
                                     @RequestParam(required = false) Long teamId) {
        return playerStatsService.getPlayerStats(id, seasonId, teamId);
    }

    @GetMapping("/{id}/appearances")
    public PageResponse<MatchAppearanceResponse> appearances(
            @PathVariable Long id,
            @PageableDefault(size = 20) Pageable pageable) {
        return playerStatsService.getAppearances(id, pageable);
    }

    @GetMapping("/search")
    public PageResponse<PlayerDocument> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String nationality,
            @RequestParam(required = false) Position position,
            @PageableDefault(size = 20) Pageable pageable) {
        return playerIndexService.search(q, nationality, position, pageable);
    }

    @PostMapping("/reindex")
    public Map<String, Object> reindex() {
        return Map.of("reindexed", playerIndexService.reindexAll());
    }
}
