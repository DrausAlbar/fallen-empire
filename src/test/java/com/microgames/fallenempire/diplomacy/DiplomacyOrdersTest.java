package com.microgames.fallenempire.diplomacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.microgames.fallenempire.colony.ColonyFixture;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.diplomacy.rules.DiplomacyRules;
import com.microgames.fallenempire.diplomacy.rules.Relations;
import com.microgames.fallenempire.diplomacy.rules.TreatyType;
import com.microgames.fallenempire.game.engine.PulseContext;
import com.microgames.fallenempire.game.entities.Game;
import com.microgames.fallenempire.game.repository.GamePlayerRepository;
import com.microgames.fallenempire.game.repository.GameRepository;
import com.microgames.fallenempire.player.PlayerAccount;
import com.microgames.fallenempire.player.PlayerAccountRepository;
import com.microgames.fallenempire.testsupport.MemoryTable;

/** Tratados, guerra con aviso, defensores, alianzas y su paso por el pulso (paso 11). */
class DiplomacyOrdersTest {

    private static final long GAME = ColonyFixture.GAME_ID;
    private static final long NOTICE = DiplomacyRules.WAR_NOTICE_SECONDS;

    private final ColonyFixture f = new ColonyFixture(3);
    private final MemoryTable<Game> gameTable = new MemoryTable<>("fe_game", 1);
    private final MemoryTable<Treaty> treaties = new MemoryTable<>("fe_treaty", 1);
    private final MemoryTable<Alliance> alliances = new MemoryTable<>("fe_alliance", 1);
    private final MemoryTable<AllianceMember> members = new MemoryTable<>("fe_alliance_member", 1);
    private final MemoryTable<PlayerAccount> accounts = new MemoryTable<>("fe_player", 1);
    private final DiplomacyState state = new DiplomacyState(treaties.repository(TreatyRepository.class),
            members.repository(AllianceMemberRepository.class));
    private final DiplomacyOrders orders;
    private final DiplomacyStep step;
    private final long a;
    private final long b;
    private final long c;

    DiplomacyOrdersTest() {
        gameTable.repository(GameRepository.class).save(f.game);
        orders = new DiplomacyOrders(gameTable.repository(GameRepository.class),
                f.players.repository(GamePlayerRepository.class), treaties.repository(TreatyRepository.class),
                alliances.repository(AllianceRepository.class), members.repository(AllianceMemberRepository.class),
                f.empires.repository(EmpireRepository.class), state, f.log,
                accounts.repository(PlayerAccountRepository.class));
        step = new DiplomacyStep(treaties.repository(TreatyRepository.class),
                alliances.repository(AllianceRepository.class), members.repository(AllianceMemberRepository.class),
                f.log);
        a = f.homeColony(100).getOwner().getId();
        b = f.homeColony(200).getOwner().getId();
        c = f.homeColony(300).getOwner().getId();
    }

    private void at(long gameSeconds) {
        ReflectionTestUtils.setField(f.game, "clockGameSeconds", gameSeconds);
    }

    private void pulse(long gameSeconds) {
        at(gameSeconds);
        step.run(new PulseContext(f.game, gameSeconds / 600, gameSeconds, new Random(1)));
    }

    private Relations relations(long now) {
        return state.relations(GAME, now);
    }

    private Treaty proposed(TreatyType type) {
        return treaties.rows().stream().filter(t -> t.getType() == type && t.getStatus() == Treaty.Status.PROPOSED)
                .findFirst().orElseThrow();
    }

    /** Propone y acepta un tratado entre dos usuarios. */
    private void sign(long fromUser, long toPlayer, long toUser, TreatyType type) {
        assertEquals(List.of(), orders.propose(GAME, fromUser, toPlayer, type,
                DiplomacyRules.DEFAULT_NON_AGGRESSION_CYCLES, DiplomacyRules.DEFAULT_TRIBUTE_PERCENT, true));
        assertEquals(List.of(), orders.accept(GAME, toUser, proposed(type).getId()));
    }

    private boolean logged(long player, String title) {
        return f.logs.rows().stream().anyMatch(e -> e.getPlayer().getId() == player && e.getTitle().equals(title));
    }

    @Test
    void sinTratadosSonNeutrales() {
        assertFalse(relations(0).hostile(a, b));
    }

    @Test
    void laGuerraEmpiezaTrasElAvisoYSeAnunciaATodos() {
        assertEquals(List.of(), orders.declareWar(GAME, 100, b));
        assertFalse(relations(0).hostile(a, b));
        assertTrue(relations(NOTICE).hostile(a, b));
        assertTrue(logged(c, "Declaración de guerra"));
        pulse(NOTICE);
        assertTrue(logged(a, "Empieza la guerra"));
        assertTrue(logged(b, "Empieza la guerra"));
        assertEquals(List.of(DiplomacyRules.ALREADY), orders.declareWar(GAME, 100, b));
    }

    @Test
    void laDefensaMutuaArrastraAlDefensor() {
        sign(300, b, 200, TreatyType.MUTUAL_DEFENSE);
        orders.declareWar(GAME, 100, b);
        assertTrue(relations(NOTICE).hostile(a, c));
    }

    @Test
    void unTratadoQueImpideLaGuerraDejaFueraAlDefensor() {
        sign(300, b, 200, TreatyType.MUTUAL_DEFENSE);
        sign(300, a, 100, TreatyType.NON_AGGRESSION);
        orders.declareWar(GAME, 100, b);
        assertFalse(relations(NOTICE).hostile(a, c));
        assertTrue(logged(c, "No puedes defender a Jugador 200"));
        assertEquals(List.of(DiplomacyRules.BLOCKED_WAR), orders.declareWar(GAME, 100, c));
    }

    @Test
    void laPazAcabaLaGuerraYEnGuerraNoSeFirmaOtraCosa() {
        orders.declareWar(GAME, 100, b);
        at(NOTICE);
        assertEquals(List.of(DiplomacyRules.AT_WAR), orders.propose(GAME, 200, a, TreatyType.TRADE, 0, 0, true));
        sign(200, a, 100, TreatyType.PEACE);
        assertFalse(relations(NOTICE).hostile(a, b));
    }

    @Test
    void romperAvisaATodosYDejaDeValerTrasElPlazo() {
        sign(100, b, 200, TreatyType.PASSAGE);
        Treaty passage = treaties.rows().get(0);
        assertEquals(List.of(), orders.breakTreaty(GAME, 100, passage.getId()));
        assertTrue(logged(c, "Tratado roto"));
        long end = DiplomacyRules.BREAK_NOTICE_SECONDS;
        assertTrue(relations(end - 1).has(a, b, TreatyType.PASSAGE));
        assertFalse(relations(end).has(a, b, TreatyType.PASSAGE));
        pulse(end);
        assertEquals(Treaty.Status.ENDED, passage.getStatus());
    }

    @Test
    void laNoAgresionNoSeRompeYAcabaSola() {
        sign(100, b, 200, TreatyType.NON_AGGRESSION);
        Treaty pact = treaties.rows().get(0);
        assertEquals(List.of(DiplomacyRules.NOT_BREAKABLE), orders.breakTreaty(GAME, 100, pact.getId()));
        long end = (long) DiplomacyRules.DEFAULT_NON_AGGRESSION_CYCLES * 24 * 3600;
        pulse(end);
        assertEquals(Treaty.Status.ENDED, pact.getStatus());
    }

    @Test
    void lasPropuestasCaducan() {
        orders.propose(GAME, 100, b, TreatyType.TRADE, 0, 0, true);
        pulse(DiplomacyRules.PROPOSAL_TTL_SECONDS + 1);
        assertTrue(treaties.rows().isEmpty());
    }

    @Test
    void elProtectoradoImpideAlVasalloDeclararGuerras() {
        sign(100, b, 200, TreatyType.VASSALAGE);
        assertEquals(a, relations(0).protectorOf(b));
        assertEquals(List.of(DiplomacyRules.VASSAL), orders.declareWar(GAME, 200, c));
    }

    @Test
    void elTributoPasaDelVasalloAlProtector() {
        sign(100, b, 200, TreatyType.VASSALAGE);
        Map<Long, Double> taxes = new HashMap<>(Map.of(a, 100.0, b, 50.0));
        new Tributes(treaties.repository(TreatyRepository.class))
                .share(new PulseContext(f.game, 1, 600, new Random(1)), taxes);
        double paid = 50.0 * DiplomacyRules.DEFAULT_TRIBUTE_PERCENT / 100.0;
        assertEquals(50.0 - paid, taxes.get(b), 1e-9);
        assertEquals(100.0 + paid, taxes.get(a), 1e-9);
    }

    @Test
    void entrarEnUnaAlianzaAcabaLasGuerrasEntreMiembros() {
        orders.declareWar(GAME, 100, b);
        assertEquals(List.of(), orders.createAlliance(GAME, 100, "Liga", true));
        assertEquals(List.of(), orders.invite(GAME, 100, b));
        AllianceMember invite = members.rows().stream()
                .filter(m -> m.getStatus() == AllianceMember.Status.INVITED).findFirst().orElseThrow();
        assertEquals(List.of(), orders.answerInvite(GAME, 200, invite.getId(), true));
        Relations r = relations(NOTICE);
        assertTrue(r.allied(a, b));
        assertFalse(r.hostile(a, b));
        assertTrue(r.sharesVision(b, a));
        assertTrue(treaties.rows().stream().allMatch(t -> t.getStatus() == Treaty.Status.ENDED));
    }

    @Test
    void sinTratadosLibresFirmaElLiderYSuGuerraEsDeTodos() {
        orders.createAlliance(GAME, 100, "Hegemonía", false);
        orders.invite(GAME, 100, b);
        orders.answerInvite(GAME, 200, members.rows().get(1).getId(), true);
        assertEquals(List.of(DiplomacyRules.NOT_FREE), orders.propose(GAME, 200, c, TreatyType.TRADE, 0, 0, true));
        orders.declareWar(GAME, 100, c);
        assertTrue(relations(NOTICE).hostile(b, c));
    }

    @Test
    void salirTardaYElLiderazgoPasaAlMasAntiguo() {
        orders.createAlliance(GAME, 100, "Liga", true);
        orders.invite(GAME, 100, b);
        orders.answerInvite(GAME, 200, members.rows().get(1).getId(), true);
        assertEquals(List.of(), orders.leave(GAME, 100));
        assertTrue(relations(0).allied(a, b));
        pulse(DiplomacyRules.BREAK_NOTICE_SECONDS);
        assertFalse(relations(DiplomacyRules.BREAK_NOTICE_SECONDS).allied(a, b));
        assertEquals(b, alliances.rows().get(0).getLeader().getId());
        assertTrue(logged(b, "Lideras Liga"));
    }

    @Test
    void unaAlianzaVaciaSeDisuelve() {
        orders.createAlliance(GAME, 100, "Sola", true);
        orders.leave(GAME, 100);
        pulse(DiplomacyRules.BREAK_NOTICE_SECONDS);
        assertTrue(alliances.rows().isEmpty());
        assertTrue(members.rows().isEmpty());
    }
}
