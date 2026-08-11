package com.omerfarukteam.footballteamservice.controller;

import com.omerfarukteam.footballteamservice.dto.SeasonRequest;
import com.omerfarukteam.footballteamservice.dto.SeasonResponse;
import com.omerfarukteam.footballteamservice.service.SeasonService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/seasons")
@RequiredArgsConstructor
public class SeasonController {

    private final SeasonService seasonService;

    @GetMapping
    public List<SeasonResponse> list() {
        return seasonService.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SeasonResponse create(@Valid @RequestBody SeasonRequest request) {
        return seasonService.create(request);
    }
}
