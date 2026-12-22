package com.microgames.fallenempire.game.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.game.dto.CreateGameDTO;
import com.microgames.fallenempire.game.entities.GameType;
import com.microgames.fallenempire.game.entities.VictoryType;
import com.microgames.fallenempire.game.rules.ColonyRules;

/** Las reglas de colonias de una partida: las de su tipo con las opciones que el tipo deja elegir. */
class GameServiceColonyRulesTest {

    private static GameType colonies() {
        GameType t = new GameType("COLONIES", "Colonias", false, 2, 6, 1.0, VictoryType.SECTOR_POINTS);
        t.setColony(ColonyRules.standard("GAL01"));
        return t;
    }

    @Test
    void aplicaLaDuracionElegida() {
        CreateGameDTO dto = new CreateGameDTO();
        dto.setDurationCycles(21);
        ColonyRules r = GameService.colonyRules(colonies(), dto);
        assertEquals(21, r.getDurationCycles());
        assertEquals("GAL01", r.getGalaxyTemplateCode());
    }

    @Test
    void unaDuracionFueraDeLimitesSeQuedaLaDelTipo() {
        CreateGameDTO dto = new CreateGameDTO();
        dto.setDurationCycles(999);
        assertEquals(ColonyRules.STANDARD_DURATION_CYCLES, GameService.colonyRules(colonies(), dto).getDurationCycles());
    }

    @Test
    void unTipoSinColoniasNoTieneMapa() {
        GameType battles = new GameType("BATTLE_TEST", "Partida normal", false, 2, 2, 1.0, VictoryType.BATTLE_WINS);
        CreateGameDTO dto = new CreateGameDTO();
        dto.setDurationCycles(21);
        ColonyRules r = GameService.colonyRules(battles, dto);
        assertFalse(r.hasMap());
        assertEquals(ColonyRules.STANDARD_DURATION_CYCLES, r.getDurationCycles());
    }
}