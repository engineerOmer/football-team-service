package com.omerfarukteam.footballteamservice.controller;

import com.omerfarukteam.footballteamservice.dto.MatchAppearanceRequest;
import com.omerfarukteam.footballteamservice.dto.MatchAppearanceResponse;
import com.omerfarukteam.footballteamservice.dto.MatchRequest;
import com.omerfarukteam.footballteamservice.dto.MatchResponse;
import com.omerfarukteam.footballteamservice.dto.PageResponse;
import com.omerfarukteam.footballteamservice.service.MatchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
@RequiredArgsConstructor
public class MatchController {

    private final MatchService matchService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MatchResponse create(@Valid @RequestBody MatchRequest request) {
        return matchService.create(request);
    }

    @GetMapping
    public PageResponse<MatchResponse> list(
            @RequestParam(required = false) Long seasonId,
            @PageableDefault(size = 20, sort = "matchDate") Pageable pageable) {
        return matchService.findAll(seasonId, pageable);
    }

    @GetMapping("/{id}")
    public MatchResponse get(@PathVariable Long id) {
        return matchService.getById(id);
    }

    @GetMapping("/{id}/appearances")
    public List<MatchAppearanceResponse> appearances(@PathVariable Long id) {
        return matchService.getAppearances(id);
    }

    @PostMapping("/{id}/appearances")
    @ResponseStatus(HttpStatus.CREATED)
    public MatchAppearanceResponse recordAppearance(@PathVariable Long id,
                                                    @Valid @RequestBody MatchAppearanceRequest request) {
        return matchService.recordAppearance(id, request);
    }
}
