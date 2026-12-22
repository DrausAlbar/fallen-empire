package com.microgames.fallenempire.victory.view;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.microgames.fallenempire.colony.Empire;
import com.microgames.fallenempire.colony.EmpireRepository;
import com.microgames.fallenempire.map.Galaxy;
import com.microgames.fallenempire.map.GalaxyRepository;
import com.microgames.fallenempire.map.Sector;
import com.microgames.fallenempire.map.SectorRepository;
import com.microgames.fallenempire.player.PlayerAccount;
import com.microgames.fallenempire.player.PlayerAccountRepository;

/** Clasificación de una partida de colonias (paso 9.4): puntos y sectores dominados de cada imperio. */
@Service
public class StandingsViewService {

    private final EmpireRepository empires;
    private final GalaxyRepository galaxies;
    private final SectorRepository sectors;
    private final PlayerAccountRepository accounts;

    public StandingsViewService(EmpireRepository empires, GalaxyRepository galaxies, SectorRepository sectors,
                                PlayerAccountRepository accounts) {
        this.empires = empires;
        this.galaxies = galaxies;
        this.sectors = sectors;
        this.accounts = accounts;
    }

    /** Un puesto: posición, jugador, puntos, sectores dominados, si es el que mira y si está inactivo. */
    public record Standing(int rank, String player, long points, int sectors, boolean me, boolean inactive) {
    }

    @Transactional(readOnly = true)
    public List<Standing> standings(long gameId, long userId) {
        Map<Long, Integer> controlled = new TreeMap<>();
        Optional<Galaxy> galaxy = galaxies.findByGameId(gameId);
        if (galaxy.isPresent()) {
            for (Sector s : sectors.findByGalaxyIdOrderById(galaxy.get().getId())) {
                if (s.getControllerId() != null) {
                    controlled.merge(s.getControllerId(), 1, Integer::sum);
                }
            }
        }
        List<Empire> all = new ArrayList<>(empires.findByGameIdOrderById(gameId));
        all.sort(Comparator.comparingLong(Empire::getPoints).reversed().thenComparing(Empire::getId));
        List<Standing> out = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            Empire e = all.get(i);
            Long user = e.getPlayer().getUserId();
            out.add(new Standing(i + 1, accounts.findById(user).map(PlayerAccount::getUsername).orElse("Jugador " + user),
                    e.getPoints(), controlled.getOrDefault(e.getPlayer().getId(), 0), Objects.equals(user, userId),
                    e.isInactive()));
        }
        return out;
    }
}