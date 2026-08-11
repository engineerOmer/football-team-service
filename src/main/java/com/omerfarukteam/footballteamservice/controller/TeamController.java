package com.omerfarukteam.footballteamservice.controller;

import com.omerfarukteam.footballteamservice.dto.PageResponse;
import com.omerfarukteam.footballteamservice.dto.PlayerRequest;
import com.omerfarukteam.footballteamservice.dto.PlayerResponse;
import com.omerfarukteam.footballteamservice.dto.TeamRequest;
import com.omerfarukteam.footballteamservice.dto.TeamResponse;
import com.omerfarukteam.footballteamservice.dto.TopScorerResponse;
import com.omerfarukteam.footballteamservice.service.PlayerService;
import com.omerfarukteam.footballteamservice.service.PlayerStatsService;
import com.omerfarukteam.footballteamservice.service.TeamService;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/teams")
@RequiredArgsConstructor
public class TeamController {

    private final TeamService teamService;
    private final PlayerService playerService;
    private final PlayerStatsService playerStatsService;

    @GetMapping
    public PageResponse<TeamResponse> list(@PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return teamService.findAll(pageable);
    }

    @GetMapping("/{id}")
    public TeamResponse get(@PathVariable Long id) {
        return teamService.getById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TeamResponse create(@Valid @RequestBody TeamRequest request) {
        return teamService.create(request);
    }

    @PutMapping("/{id}")
    public TeamResponse update(@PathVariable Long id, @Valid @RequestBody TeamRequest request) {
        return teamService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        teamService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/reactivate")
    public TeamResponse reactivate(@PathVariable Long id) {
        return teamService.reactivate(id);
    }

    @GetMapping("/{id}/players")
    public List<PlayerResponse> players(@PathVariable Long id) {
        return teamService.getPlayers(id);
    }

    @GetMapping("/{id}/top-scorers")
    public List<TopScorerResponse> topScorers(@PathVariable Long id,
                                              @RequestParam(required = false) Long seasonId) {
        return playerStatsService.getTopScorers(id, seasonId);
    }

    @PostMapping("/{id}/players")
    @ResponseStatus(HttpStatus.CREATED)
    public PlayerResponse addPlayer(@PathVariable Long id, @Valid @RequestBody PlayerRequest request) {
        return playerService.addToTeam(id, request);
    }
}
