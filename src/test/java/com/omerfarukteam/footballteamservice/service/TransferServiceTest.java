package com.omerfarukteam.footballteamservice.service;

import com.omerfarukteam.footballteamservice.dto.TransferRequest;
import com.omerfarukteam.footballteamservice.entity.Club;
import com.omerfarukteam.footballteamservice.entity.Player;
import com.omerfarukteam.footballteamservice.entity.PlayerSpell;
import com.omerfarukteam.footballteamservice.entity.Team;
import com.omerfarukteam.footballteamservice.entity.Transfer;
import com.omerfarukteam.footballteamservice.entity.vo.Identity;
import com.omerfarukteam.footballteamservice.enums.Position;
import com.omerfarukteam.footballteamservice.enums.TeamCategory;
import com.omerfarukteam.footballteamservice.enums.TransferType;
import com.omerfarukteam.footballteamservice.exception.SquadRuleViolationException;
import com.omerfarukteam.footballteamservice.mapper.PlayerMapperImpl;
import com.omerfarukteam.footballteamservice.messaging.OutboxWriter;
import com.omerfarukteam.footballteamservice.metrics.FootballMetrics;
import com.omerfarukteam.footballteamservice.repository.PlayerSpellRepository;
import com.omerfarukteam.footballteamservice.repository.TransferRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("TransferService - transfer ve gecmis")
class TransferServiceTest {

    private static final long PLAYER_ID = 7L;

    @Mock
    private PlayerService playerService;

    @Mock
    private TeamService teamService;

    @Mock
    private PlayerSpellRepository spellRepository;

    @Mock
    private TransferRepository transferRepository;

    @Mock
    private OutboxWriter outboxWriter;

    @Mock
    private FootballMetrics metrics;

    private TransferService transferService;

    private TransferService service() {
        if (transferService == null) {
            transferService = new TransferService(playerService, teamService, spellRepository,
                    transferRepository, new SquadRuleValidator(metrics, PlayerServiceTest.seniorRules()),
                    outboxWriter, metrics, new PlayerMapperImpl(), new ActiveStateGuard());
        }
        return transferService;
    }

    @Test
    @DisplayName("Transfer: eski donem kapanir, yeni donem acilir, guncel takim degisir")
    void transferClosesOldSpellAndOpensNew() {
        Team from = team(1L, "TR");
        Team to = team(2L, "TR");
        Player player = player(from);
        PlayerSpell activeSpell = spell(player, from, LocalDate.of(2024, 1, 1));

        when(playerService.getEntity(PLAYER_ID)).thenReturn(player);
        when(teamService.getEntity(2L)).thenReturn(to);
        when(spellRepository.findByPlayerIdAndEndDateIsNull(PLAYER_ID)).thenReturn(Optional.of(activeSpell));

        LocalDate date = LocalDate.of(2026, 1, 15);
        service().transfer(PLAYER_ID, new TransferRequest(2L, TransferType.PERMANENT, date, null, null));

        assertThat(activeSpell.getEndDate()).isEqualTo(date);
        assertThat(activeSpell.isActive()).isFalse();

        assertThat(player.getTeam()).isSameAs(to);

        ArgumentCaptor<PlayerSpell> spellCaptor = ArgumentCaptor.forClass(PlayerSpell.class);
        verify(spellRepository).save(spellCaptor.capture());
        PlayerSpell created = spellCaptor.getValue();
        assertThat(created.getTeam()).isSameAs(to);
        assertThat(created.getStartDate()).isEqualTo(date);
        assertThat(created.isActive()).isTrue();
    }

    @Test
    @DisplayName("Transfer kaydi ticari bilgilerle olusturulur ve event yayinlanir")
    void transferRecordsTransferAndPublishesEvent() {
        Team from = team(1L, "TR");
        Team to = team(2L, "TR");
        Player player = player(from);

        when(playerService.getEntity(PLAYER_ID)).thenReturn(player);
        when(teamService.getEntity(2L)).thenReturn(to);
        when(spellRepository.findByPlayerIdAndEndDateIsNull(PLAYER_ID)).thenReturn(Optional.empty());

        service().transfer(PLAYER_ID,
                new TransferRequest(2L, TransferType.LOAN, LocalDate.of(2026, 2, 1), null, "EUR"));

        ArgumentCaptor<Transfer> captor = ArgumentCaptor.forClass(Transfer.class);
        verify(transferRepository).save(captor.capture());
        Transfer saved = captor.getValue();
        assertThat(saved.getFromTeam()).isSameAs(from);
        assertThat(saved.getToTeam()).isSameAs(to);
        assertThat(saved.getType()).isEqualTo(TransferType.LOAN);
        assertThat(saved.getCurrency()).isEqualTo("EUR");

        verify(outboxWriter).recordPlayerTransferred(any());
        verify(metrics).transferRecorded("LOAN");
    }

    @Test
    @DisplayName("Hedef takim doluysa transfer reddedilir (18 oyuncu kurali)")
    void rejectsTransferWhenDestinationSquadFull() {
        Team from = team(1L, "TR");
        Team to = team(2L, "TR");
        for (int i = 0; i < 18; i++) {
            to.getPlayers().add(player(to));
        }
        Player player = player(from);

        when(playerService.getEntity(PLAYER_ID)).thenReturn(player);
        when(teamService.getEntity(2L)).thenReturn(to);

        assertThatThrownBy(() -> service().transfer(PLAYER_ID,
                new TransferRequest(2L, TransferType.PERMANENT, null, null, null)))
                .isInstanceOf(SquadRuleViolationException.class)
                .hasMessageContaining("18");

        assertThat(player.getTeam()).isSameAs(from);
        verify(transferRepository, never()).save(any());
        verify(spellRepository, never()).save(any());
    }

    @Test
    @DisplayName("Ayni takima transfer reddedilir")
    void rejectsTransferToSameTeam() {
        Team from = team(1L, "TR");
        Player player = player(from);

        when(playerService.getEntity(PLAYER_ID)).thenReturn(player);
        when(teamService.getEntity(1L)).thenReturn(from);

        assertThatThrownBy(() -> service().transfer(PLAYER_ID,
                new TransferRequest(1L, TransferType.PERMANENT, null, null, null)))
                .isInstanceOf(SquadRuleViolationException.class)
                .hasMessageContaining("zaten");

        verify(transferRepository, never()).save(any());
    }

    private Team team(Long id, String clubCountry) {
        Club club = new Club();
        club.setId(id);
        club.setName("Kulup " + id);
        club.setCountry(clubCountry);
        Team team = new Team();
        team.setId(id);
        team.setName("Takim " + id);
        team.setCategory(TeamCategory.SENIOR);
        team.setClub(club);
        return team;
    }

    private Player player(Team team) {
        Player p = new Player();
        p.setId(PLAYER_ID);
        Identity id = new Identity();
        id.setFirstName("Ad");
        id.setLastName("Soyad");
        id.setNationality("TR");
        p.setIdentity(id);
        p.setPosition(Position.MIDFIELDER);
        p.setShirtNumber(8);
        p.setTeam(team);
        return p;
    }

    private PlayerSpell spell(Player player, Team team, LocalDate start) {
        PlayerSpell s = new PlayerSpell();
        s.setPlayer(player);
        s.setTeam(team);
        s.setStartDate(start);
        return s;
    }
}
