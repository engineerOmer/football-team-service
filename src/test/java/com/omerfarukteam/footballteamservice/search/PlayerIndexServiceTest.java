package com.omerfarukteam.footballteamservice.search;

import com.omerfarukteam.footballteamservice.dto.PageResponse;
import com.omerfarukteam.footballteamservice.metrics.FootballMetrics;
import com.omerfarukteam.footballteamservice.repository.MatchAppearanceRepository;
import com.omerfarukteam.footballteamservice.repository.PlayerRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.Query;

import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PlayerIndexService - arama dayanikliligi")
class PlayerIndexServiceTest {

    @Mock
    private ElasticsearchOperations operations;

    @Mock
    private PlayerRepository playerRepository;

    @Mock
    private MatchAppearanceRepository appearanceRepository;

    @Mock
    private IndexOperations indexOperations;

    @Mock
    private FootballMetrics metrics;

    @InjectMocks
    private PlayerIndexService service;

    @Test
    @DisplayName("ES hata verirse arama 500 degil BOS sayfa doner")
    void searchReturnsEmptyPageWhenElasticsearchFails() {
        when(operations.search(any(Query.class), any(Class.class)))
                .thenThrow(new RuntimeException("index_not_found_exception"));

        PageResponse<PlayerDocument> result =
                service.search("icardi", null, null, PageRequest.of(0, 20));

        assertThat(result.content()).isEmpty();
        assertThat(result.totalElements()).isZero();
        assertThat(result.page()).isZero();
        assertThat(result.size()).isEqualTo(20);
    }

    @Test
    @DisplayName("Yutulan arama hatasi SESSIZ kalmaz: football.search.failures.total artar")
    void countsSwallowedSearchFailure() {
        when(operations.search(any(Query.class), any(Class.class)))
                .thenThrow(new RuntimeException("connection refused"));

        service.search("icardi", null, null, PageRequest.of(0, 20));

        verify(metrics).searchFailure(FootballMetrics.OP_SEARCH);
    }

    @Test
    @DisplayName("Yutulan indeksleme hatasi da sayilir (operation=index)")
    void countsSwallowedIndexFailure() {
        when(playerRepository.findById(7L)).thenThrow(new RuntimeException("db down"));

        service.reindexPlayer(7L);

        verify(metrics).searchFailure(FootballMetrics.OP_INDEX);
    }

    @Test
    @DisplayName("DB'de kayit yoksa reindexPlayer dokumani ES'ten siler (soft delete hazirligi)")
    void reindexRemovesDocumentWhenPlayerAbsent() {
        when(playerRepository.findById(9L)).thenReturn(Optional.empty());

        service.reindexPlayer(9L);

        verify(operations).delete("9", PlayerDocument.class);
        verify(operations, never()).save(any(PlayerDocument.class));
    }

    @Test
    @DisplayName("Pasif oyuncu reindex'te ES'ten silinir (soft delete → aramadan duser)")
    void reindexRemovesDocumentWhenPlayerInactive() {
        com.omerfarukteam.footballteamservice.entity.Player passive =
                new com.omerfarukteam.footballteamservice.entity.Player();
        passive.setId(9L);
        passive.deactivate();
        when(playerRepository.findById(9L)).thenReturn(Optional.of(passive));

        service.reindexPlayer(9L);

        verify(operations).delete("9", PlayerDocument.class);
        verify(operations, never()).save(any(PlayerDocument.class));
    }

    @Test
    @DisplayName("Yutulan silme hatasi da sayilir (operation=delete)")
    void countsSwallowedDeleteFailure() {
        doThrow(new RuntimeException("connection refused"))
                .when(operations).delete("7", PlayerDocument.class);

        service.removePlayer(7L);

        verify(metrics).searchFailure(FootballMetrics.OP_DELETE);
    }

    @Test
    @DisplayName("Basarili aramada sayac ARTMAZ (yanlis alarm uretmesin)")
    void doesNotCountSuccessfulSearch() {
        SearchHits<PlayerDocument> hits = mock(SearchHits.class);
        when(hits.stream()).thenReturn(Stream.empty());
        when(hits.getTotalHits()).thenReturn(0L);
        when(operations.search(any(Query.class), any(Class.class))).thenReturn(hits);

        service.search("icardi", null, null, PageRequest.of(0, 20));

        verify(metrics, never()).searchFailure(any());
    }

    @Test
    @DisplayName("Acilista index yoksa olusturulur")
    void createsIndexOnStartupWhenMissing() {
        when(operations.indexOps(PlayerDocument.class)).thenReturn(indexOperations);
        when(indexOperations.exists()).thenReturn(false);

        service.ensureIndexExists();

        verify(indexOperations).createWithMapping();
    }

    @Test
    @DisplayName("Acilista index varsa dokunulmaz (idempotent)")
    void doesNotRecreateExistingIndex() {
        when(operations.indexOps(PlayerDocument.class)).thenReturn(indexOperations);
        when(indexOperations.exists()).thenReturn(true);

        service.ensureIndexExists();

        verify(indexOperations, never()).createWithMapping();
    }

    @Test
    @DisplayName("ES kapaliysa acilis uygulamayi cokertmez")
    void startupSurvivesElasticsearchOutage() {
        when(operations.indexOps(PlayerDocument.class))
                .thenThrow(new RuntimeException("connection refused"));

        assertThatCode(() -> service.ensureIndexExists()).doesNotThrowAnyException();
    }
}
