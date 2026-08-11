package com.omerfarukteam.footballteamservice.service;

import com.omerfarukteam.footballteamservice.dto.SeasonRequest;
import com.omerfarukteam.footballteamservice.dto.SeasonResponse;
import com.omerfarukteam.footballteamservice.entity.Season;
import com.omerfarukteam.footballteamservice.exception.ResourceNotFoundException;
import com.omerfarukteam.footballteamservice.repository.SeasonRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class SeasonService {

    private final SeasonRepository seasonRepository;

    @Transactional(readOnly = true)
    public List<SeasonResponse> findAll() {
        return seasonRepository.findAll().stream().map(this::toResponse).toList();
    }

    public SeasonResponse create(SeasonRequest request) {
        Season season = new Season();
        season.setName(request.name());
        season.setStartDate(request.startDate());
        season.setEndDate(request.endDate());
        return toResponse(seasonRepository.save(season));
    }

    public Season getEntity(Long id) {
        return seasonRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sezon bulunamadı: " + id));
    }

    private SeasonResponse toResponse(Season s) {
        return new SeasonResponse(s.getId(), s.getName(), s.getStartDate(), s.getEndDate());
    }
}
