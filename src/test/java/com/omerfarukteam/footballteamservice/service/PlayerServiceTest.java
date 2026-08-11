package com.omerfarukteam.footballteamservice.service;

import com.omerfarukteam.footballteamservice.config.SquadRuleProperties;
import com.omerfarukteam.footballteamservice.dto.AddressDto;
import com.omerfarukteam.footballteamservice.dto.PlayerRequest;
import com.omerfarukteam.footballteamservice.dto.PlayerResponse;
import com.omerfarukteam.footballteamservice.enums.AddressType;
import com.omerfarukteam.footballteamservice.entity.Club;
import com.omerfarukteam.footballteamservice.entity.Player;
import com.omerfarukteam.footballteamservice.entity.Team;
import com.omerfarukteam.footballteamservice.entity.vo.Identity;
import com.omerfarukteam.footballteamservice.enums.Position;
import com.omerfarukteam.footballteamservice.enums.TeamCategory;
import com.omerfarukteam.footballteamservice.event.PlayerDeactivatedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerReactivatedEvent;
import com.omerfarukteam.footballteamservice.event.PlayerUpdatedEvent;
import com.omerfarukteam.footballteamservice.exception.InactiveEntityException;
import com.omerfarukteam.footballteamservice.exception.ResourceNotFoundException;
import com.omerfarukteam.footballteamservice.exception.SquadRuleViolationException;
import com.omerfarukteam.footballteamservice.mapper.PlayerMapper;
import com.omerfarukteam.footballteamservice.mapper.PlayerMapperImpl;
import com.omerfarukteam.footballteamservice.messaging.OutboxWriter;
import com.omerfarukteam.footballteamservice.metrics.FootballMetrics;
import com.omerfarukteam.footballteamservice.repository.PlayerRepository;
import com.omerfarukteam.footballteamservice.repository.PlayerSpellRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PlayerService - kadro kurallari (18/6/2)")
class PlayerServiceTest {

    private static final long TEAM_ID = 1L;

    @Mock
    private PlayerRepository playerRepository;

    @Mock
    private TeamService teamService;

    @Mock
    private PlayerSpellRepository playerSpellRepository;

    @Mock
    private OutboxWriter outboxWriter;

    @Mock
    private FootballMetrics metrics;

    private final PlayerMapper playerMapper = new PlayerMapperImpl();

    private PlayerService playerService;

    private PlayerService service() {
        if (playerService == null) {

            playerService = serviceWith(seniorRules());
        }
        return playerService;
    }

    private PlayerService serviceWith(SquadRuleProperties properties) {
        return new PlayerService(playerRepository, playerSpellRepository, teamService,
                playerMapper, outboxWriter, metrics, new SquadRuleValidator(metrics, properties),
                new ActiveStateGuard());
    }

    static SquadRuleProperties seniorRules() {
        return new SquadRuleProperties(Map.of(
                TeamCategory.SENIOR, new SquadRuleProperties.Limits(18, 6, 2)));
    }

    @Test
    @DisplayName("Bos kadroya oyuncu eklenebilir")
    void addsPlayerToEmptySquad() {
        Team team = seniorTeam("TR");
        when(teamService.getEntity(TEAM_ID)).thenReturn(team);
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> i.getArgument(0));

        PlayerResponse resp = service().addToTeam(TEAM_ID, request("TR", Position.DEFENDER, 4));

        assertThat(resp.firstName()).isEqualTo("Ad");
        assertThat(team.getPlayers()).hasSize(1);
        verify(playerRepository).save(any(Player.class));
    }

    @Test
    @DisplayName("19. oyuncu reddedilir (max 18)")
    void rejectsNineteenthPlayer() {
        Team team = seniorTeam("TR");
        fill(team, 18, "TR", Position.DEFENDER);
        when(teamService.getEntity(TEAM_ID)).thenReturn(team);

        assertThatThrownBy(() -> service().addToTeam(TEAM_ID, request("TR", Position.DEFENDER, 19)))
                .isInstanceOf(SquadRuleViolationException.class)
                .hasMessageContaining("18");

        verify(playerRepository, never()).save(any());
    }

    @Test
    @DisplayName("2. kaleci eklenebilir")
    void allowsSecondGoalkeeper() {
        Team team = seniorTeam("TR");
        fill(team, 1, "TR", Position.GOALKEEPER);
        when(teamService.getEntity(TEAM_ID)).thenReturn(team);
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> i.getArgument(0));

        service().addToTeam(TEAM_ID, request("TR", Position.GOALKEEPER, 12));

        assertThat(team.getPlayers()).hasSize(2);
        verify(playerRepository).save(any(Player.class));
    }

    @Test
    @DisplayName("3. kaleci reddedilir (max 2)")
    void rejectsThirdGoalkeeper() {
        Team team = seniorTeam("TR");
        fill(team, 2, "TR", Position.GOALKEEPER);
        when(teamService.getEntity(TEAM_ID)).thenReturn(team);

        assertThatThrownBy(() -> service().addToTeam(TEAM_ID, request("TR", Position.GOALKEEPER, 25)))
                .isInstanceOf(SquadRuleViolationException.class)
                .hasMessageContaining("kaleci");

        verify(playerRepository, never()).save(any());
    }

    @Test
    @DisplayName("6. yabanci eklenebilir")
    void allowsSixthForeigner() {
        Team team = seniorTeam("TR");
        fill(team, 5, "BR", Position.DEFENDER);
        when(teamService.getEntity(TEAM_ID)).thenReturn(team);
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> i.getArgument(0));

        PlayerResponse resp = service().addToTeam(TEAM_ID, request("AR", Position.FORWARD, 9));

        assertThat(resp.foreign()).isTrue();
        assertThat(team.getPlayers()).hasSize(6);
    }

    @Test
    @DisplayName("7. yabanci reddedilir (max 6)")
    void rejectsSeventhForeigner() {
        Team team = seniorTeam("TR");
        fill(team, 6, "BR", Position.DEFENDER);
        when(teamService.getEntity(TEAM_ID)).thenReturn(team);

        assertThatThrownBy(() -> service().addToTeam(TEAM_ID, request("AR", Position.FORWARD, 9)))
                .isInstanceOf(SquadRuleViolationException.class)
                .hasMessageContaining("yabanc");

        verify(playerRepository, never()).save(any());
    }

    @Test
    @DisplayName("Yerli oyuncu yabanci limitine takilmaz (6 yabanci varken yerli eklenebilir)")
    void domesticPlayerBypassesForeignLimit() {
        Team team = seniorTeam("TR");
        fill(team, 6, "BR", Position.DEFENDER);
        when(teamService.getEntity(TEAM_ID)).thenReturn(team);
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> i.getArgument(0));

        PlayerResponse resp = service().addToTeam(TEAM_ID, request("TR", Position.MIDFIELDER, 8));

        assertThat(resp.foreign()).isFalse();
        assertThat(team.getPlayers()).hasSize(7);
    }

    @Test
    @DisplayName("Limit yapilandirmadan gelir: max-goalkeepers=3 ise 3. kaleci KABUL edilir")
    void limitsComeFromConfiguration() {
        Team team = seniorTeam("TR");
        fill(team, 2, "TR", Position.GOALKEEPER);
        when(teamService.getEntity(TEAM_ID)).thenReturn(team);
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> i.getArgument(0));

        PlayerService withLooserRules = serviceWith(new SquadRuleProperties(Map.of(
                TeamCategory.SENIOR, new SquadRuleProperties.Limits(18, 6, 3))));

        withLooserRules.addToTeam(TEAM_ID, request("TR", Position.GOALKEEPER, 25));

        assertThat(team.getPlayers()).hasSize(3);
        verify(playerRepository).save(any(Player.class));
    }

    @Test
    @DisplayName("Kategori yapilandirmada yoksa hic kural uygulanmaz")
    void noRulesWhenCategoryNotConfigured() {
        Team team = seniorTeam("TR");
        fill(team, 25, "BR", Position.GOALKEEPER);
        when(teamService.getEntity(TEAM_ID)).thenReturn(team);
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> i.getArgument(0));

        PlayerService withoutRules = serviceWith(new SquadRuleProperties(Map.of()));

        withoutRules.addToTeam(TEAM_ID, request("BR", Position.GOALKEEPER, 30));

        assertThat(team.getPlayers()).hasSize(26);
    }

    @Test
    @DisplayName("SENIOR olmayan takimda kurallar uygulanmaz")
    void skipsRulesForNonSeniorTeam() {
        Team team = team(TeamCategory.YOUTH_U19, "TR");
        fill(team, 20, "BR", Position.GOALKEEPER);
        when(teamService.getEntity(TEAM_ID)).thenReturn(team);
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> i.getArgument(0));

        service().addToTeam(TEAM_ID, request("BR", Position.GOALKEEPER, 30));

        assertThat(team.getPlayers()).hasSize(21);
        verify(playerRepository).save(any(Player.class));
    }

    @Test
    @DisplayName("Var olan oyuncu pasife cekilir ve ES icin deactivate event'i yazilir (silinmez)")
    void deactivatesExistingPlayer() {
        Player p = player("TR", Position.DEFENDER, 4);
        when(playerRepository.findById(5L)).thenReturn(Optional.of(p));

        service().deactivate(5L);

        assertThat(p.isActive()).isFalse();
        verify(playerRepository).save(p);
        verify(playerRepository, never()).delete(any());

        ArgumentCaptor<PlayerDeactivatedEvent> captor =
                ArgumentCaptor.forClass(PlayerDeactivatedEvent.class);
        verify(outboxWriter).recordPlayerDeactivated(captor.capture());
        assertThat(captor.getValue().playerId()).isEqualTo(5L);
        verify(metrics).playerDeactivated(1);
    }

    @Test
    @DisplayName("Zaten pasif oyuncu tekrar pasife cekilemez (409 - InactiveEntity)")
    void deactivateRejectsAlreadyInactive() {
        Player p = player("TR", Position.DEFENDER, 4);
        p.deactivate();
        when(playerRepository.findById(5L)).thenReturn(Optional.of(p));

        assertThatThrownBy(() -> service().deactivate(5L))
                .isInstanceOf(InactiveEntityException.class);

        verify(outboxWriter, never()).recordPlayerDeactivated(any());
    }

    @Test
    @DisplayName("Olmayan oyuncu pasife cekilmek istenince 404 (ResourceNotFound)")
    void deactivateThrowsWhenNotFound() {
        when(playerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().deactivate(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(playerRepository, never()).save(any());
    }

    @Test
    @DisplayName("Pasif oyuncu aktif takim altinda reaktive edilir + reactivate event'i yazilir")
    void reactivatesPlayerUnderActiveMaster() {
        Team team = seniorTeam("TR");
        Player p = player("TR", Position.DEFENDER, 4);
        p.setTeam(team);
        p.deactivate();
        when(playerRepository.findById(5L)).thenReturn(Optional.of(p));

        service().reactivate(5L);

        assertThat(p.isActive()).isTrue();
        verify(playerRepository).save(p);
        verify(outboxWriter).recordPlayerReactivated(any(PlayerReactivatedEvent.class));
        verify(metrics).playerReactivated(1);
    }

    @Test
    @DisplayName("R3: pasif takim altindaki oyuncu reaktive edilemez (409)")
    void reactivateRejectedWhenMasterInactive() {
        Team team = seniorTeam("TR");
        team.deactivate();
        Player p = player("TR", Position.DEFENDER, 4);
        p.setTeam(team);
        p.deactivate();
        when(playerRepository.findById(5L)).thenReturn(Optional.of(p));

        assertThatThrownBy(() -> service().reactivate(5L))
                .isInstanceOf(InactiveEntityException.class);

        verify(outboxWriter, never()).recordPlayerReactivated(any());
    }

    @Test
    @DisplayName("R2: pasif takima oyuncu eklenemez (409)")
    void addToTeamRejectedWhenTeamInactive() {
        Team team = seniorTeam("TR");
        team.deactivate();
        when(teamService.getEntity(TEAM_ID)).thenReturn(team);

        assertThatThrownBy(() -> service().addToTeam(TEAM_ID, request("TR", Position.DEFENDER, 4)))
                .isInstanceOf(InactiveEntityException.class);

        verify(playerRepository, never()).save(any());
    }

    @Test
    @DisplayName("R2: pasif kulup altindaki takima oyuncu eklenemez (409)")
    void addToTeamRejectedWhenClubInactive() {
        Team team = seniorTeam("TR");
        team.getClub().deactivate();
        when(teamService.getEntity(TEAM_ID)).thenReturn(team);

        assertThatThrownBy(() -> service().addToTeam(TEAM_ID, request("TR", Position.DEFENDER, 4)))
                .isInstanceOf(InactiveEntityException.class);

        verify(playerRepository, never()).save(any());
    }

    @Test
    @DisplayName("Adres GONDERILMEZSE (null) adreslere dokunulmaz, diger alanlar guncellenir")
    void updateLeavesAddressesUntouchedWhenNull() {
        Team team = seniorTeam("TR");
        Player p = squadPlayer(team, 5L, "TR", Position.DEFENDER, 4);
        p.replaceAddresses(List.of(address("Istanbul")));
        when(playerRepository.findById(5L)).thenReturn(Optional.of(p));
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> i.getArgument(0));

        service().update(5L, new PlayerRequest("Yeni", "Soyad", null, null, "TR",
                Position.DEFENDER, 77, null));

        assertThat(p.getShirtNumber()).isEqualTo(77);
        assertThat(p.getIdentity().getFirstName()).isEqualTo("Yeni");
        assertThat(p.getAddresses()).hasSize(1);
        assertThat(p.getAddresses().iterator().next().getCity()).isEqualTo("Istanbul");
    }

    @Test
    @DisplayName("Adres BOS LISTE gelirse tum adresler silinir")
    void updateClearsAddressesWhenEmptyList() {
        Team team = seniorTeam("TR");
        Player p = squadPlayer(team, 5L, "TR", Position.DEFENDER, 4);
        p.replaceAddresses(List.of(address("Istanbul")));
        when(playerRepository.findById(5L)).thenReturn(Optional.of(p));
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> i.getArgument(0));

        service().update(5L, new PlayerRequest("Ad", "Soyad", null, null, "TR",
                Position.DEFENDER, 4, List.of()));

        assertThat(p.getAddresses()).isEmpty();
    }

    @Test
    @DisplayName("Adres listesi gelirse eskiler gider, gelenler kalir (tam liste semantigi)")
    void updateReplacesAddresses() {
        Team team = seniorTeam("TR");
        Player p = squadPlayer(team, 5L, "TR", Position.DEFENDER, 4);
        p.replaceAddresses(List.of(address("Istanbul")));
        when(playerRepository.findById(5L)).thenReturn(Optional.of(p));
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> i.getArgument(0));

        service().update(5L, new PlayerRequest("Ad", "Soyad", null, null, "TR",
                Position.DEFENDER, 4,
                List.of(new AddressDto(AddressType.HOME, "Cadde", "Ankara", "Cankaya", "TR", "06000"))));

        assertThat(p.getAddresses()).hasSize(1);
        assertThat(p.getAddresses().iterator().next().getCity()).isEqualTo("Ankara");
    }

    @Test
    @DisplayName("KALECI kaleci kalirken guncellenebilir - kendini reddetmemeli (sayim tuzagi)")
    void updateAllowsGoalkeeperStayingGoalkeeper() {
        Team team = seniorTeam("TR");
        Player keeper = squadPlayer(team, 5L, "TR", Position.GOALKEEPER, 1);
        squadPlayer(team, 6L, "TR", Position.GOALKEEPER, 12);
        when(playerRepository.findById(5L)).thenReturn(Optional.of(keeper));
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> i.getArgument(0));

        service().update(5L, new PlayerRequest("Yeni", "Soyad", null, null, "TR",
                Position.GOALKEEPER, 1, null));

        assertThat(keeper.getIdentity().getFirstName()).isEqualTo("Yeni");
    }

    @Test
    @DisplayName("3. kaleciye DONUSUM reddedilir (409)")
    void updateRejectsBecomingThirdGoalkeeper() {
        Team team = seniorTeam("TR");
        squadPlayer(team, 5L, "TR", Position.GOALKEEPER, 1);
        squadPlayer(team, 6L, "TR", Position.GOALKEEPER, 12);
        Player defender = squadPlayer(team, 7L, "TR", Position.DEFENDER, 4);
        when(playerRepository.findById(7L)).thenReturn(Optional.of(defender));

        assertThatThrownBy(() -> service().update(7L, new PlayerRequest("Ad", "Soyad", null, null,
                "TR", Position.GOALKEEPER, 4, null)))
                .isInstanceOf(SquadRuleViolationException.class)
                .hasMessageContaining("kaleci");

        verify(playerRepository, never()).save(any());
    }

    @Test
    @DisplayName("Yabanci kotasi dolu takimda YERLI -> YABANCI uyruk degisimi reddedilir (409)")
    void updateRejectsExceedingForeignQuota() {
        Team team = seniorTeam("TR");
        for (int i = 0; i < 6; i++) {
            squadPlayer(team, 100L + i, "BR", Position.MIDFIELDER, 20 + i);
        }
        Player local = squadPlayer(team, 7L, "TR", Position.DEFENDER, 4);
        when(playerRepository.findById(7L)).thenReturn(Optional.of(local));

        assertThatThrownBy(() -> service().update(7L, new PlayerRequest("Ad", "Soyad", null, null,
                "DE", Position.DEFENDER, 4, null)))
                .isInstanceOf(SquadRuleViolationException.class);

        verify(metrics).ruleViolation("max_foreign");
        verify(playerRepository, never()).save(any());
    }

    @Test
    @DisplayName("Pasif oyuncu guncellenemez (409 - R1)")
    void updateRejectsInactivePlayer() {
        Team team = seniorTeam("TR");
        Player p = squadPlayer(team, 5L, "TR", Position.DEFENDER, 4);
        p.deactivate();
        when(playerRepository.findById(5L)).thenReturn(Optional.of(p));

        assertThatThrownBy(() -> service().update(5L, new PlayerRequest("Ad", "Soyad", null, null,
                "TR", Position.DEFENDER, 4, null)))
                .isInstanceOf(InactiveEntityException.class);

        verify(playerRepository, never()).save(any());
    }

    @Test
    @DisplayName("Guncelleme outbox'a PlayerUpdated yazar - yoksa ES'teki kopya eskir")
    void updateWritesOutboxEvent() {
        Team team = seniorTeam("TR");
        Player p = squadPlayer(team, 5L, "TR", Position.DEFENDER, 4);
        when(playerRepository.findById(5L)).thenReturn(Optional.of(p));
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> i.getArgument(0));

        service().update(5L, new PlayerRequest("Ad", "Yeni Soyad", null, null, "TR",
                Position.DEFENDER, 4, null));

        ArgumentCaptor<PlayerUpdatedEvent> captor = ArgumentCaptor.forClass(PlayerUpdatedEvent.class);
        verify(outboxWriter).recordPlayerUpdated(captor.capture());
        assertThat(captor.getValue().playerId()).isEqualTo(5L);
    }

    private Player squadPlayer(Team team, Long id, String nationality, Position position, int shirt) {
        Player p = player(nationality, position, shirt);
        p.setId(id);
        p.setTeam(team);
        team.getPlayers().add(p);
        return p;
    }

    private com.omerfarukteam.footballteamservice.entity.vo.Address address(String city) {
        return new com.omerfarukteam.footballteamservice.entity.vo.Address(
                AddressType.HOME, "Sokak", city, "Merkez", "TR", "34000");
    }

    private Team seniorTeam(String clubCountry) {
        return team(TeamCategory.SENIOR, clubCountry);
    }

    private Team team(TeamCategory category, String clubCountry) {
        Club club = new Club();
        club.setCountry(clubCountry);
        Team team = new Team();
        team.setCategory(category);
        team.setClub(club);
        return team;
    }

    private void fill(Team team, int count, String nationality, Position position) {
        for (int i = 0; i < count; i++) {
            team.getPlayers().add(player(nationality, position, 100 + i));
        }
    }

    private Player player(String nationality, Position position, int shirtNumber) {
        Player p = new Player();
        Identity id = new Identity();
        id.setFirstName("Ad");
        id.setLastName("Soyad");
        id.setNationality(nationality);
        p.setIdentity(id);
        p.setPosition(position);
        p.setShirtNumber(shirtNumber);
        return p;
    }

    private PlayerRequest request(String nationality, Position position, int shirtNumber) {
        return new PlayerRequest("Ad", "Soyad", null, null, nationality, position, shirtNumber, null);
    }
}
