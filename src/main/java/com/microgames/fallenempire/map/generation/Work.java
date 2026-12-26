package com.microgames.fallenempire.map.generation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import com.microgames.fallenempire.map.catalog.SectorRole;
import com.microgames.fallenempire.map.generation.GeneratedGalaxy.Source;

/**
 * Mapa a medio generar: piezas que se pueden cambiar (añadir una fuente, cambiar un planeta por el natal, copiar el
 * sector inicial). Al terminar, {@link GalaxyGenerator} lo pasa a {@link GeneratedGalaxy}, que ya no cambia.
 */
final class Work {

    private Work() {
    }

    /** Qué sector hace falta: papel, tipo y zona de facción. */
    record SectorSpec(SectorRole role, String typeCode, int zone) {
    }

    static final class Sector {
        final SectorSpec spec;
        double x;
        double y;
        /** Ángulo desde el centro de la galaxia (para orientar el sector inicial). */
        double angle;
        String name;
        Map<String, Integer> richness = new LinkedHashMap<>();
        final List<Sys> systems = new ArrayList<>();

        Sector(SectorSpec spec) {
            this.spec = spec;
        }
    }

    /** Sistema estelar (Sys, para no chocar con java.lang.System). */
    static final class Sys {
        String name;
        final String starTypeCode;
        final int solarEnergyPercent;
        double x;
        double y;
        final List<Body> planets = new ArrayList<>();

        Sys(String starTypeCode, int solarEnergyPercent, double x, double y) {
            this.starTypeCode = starTypeCode;
            this.solarEnergyPercent = solarEnergyPercent;
            this.x = x;
            this.y = y;
        }

        /** Planetas y lunas, en orden (cada planeta seguido de sus lunas). */
        List<Body> bodies() {
            List<Body> out = new ArrayList<>();
            for (Body p : planets) {
                out.add(p);
                out.addAll(p.moons);
            }
            return out;
        }

        Sys copy() {
            Sys s = new Sys(starTypeCode, solarEnergyPercent, x, y);
            planets.forEach(p -> s.planets.add(p.copy()));
            return s;
        }
    }

    static final class Body {
        final String typeCode;
        final String sizeCode;
        /** Zona orbital (código; vacío si el catálogo no tiene). */
        String orbitBand = "";
        boolean habitable;
        boolean home;
        final List<String> traits = new ArrayList<>();
        final List<District> districts = new ArrayList<>();
        final List<Body> moons = new ArrayList<>();

        Body(String typeCode, String sizeCode) {
            this.typeCode = typeCode;
            this.sizeCode = sizeCode;
        }

        Body copy() {
            Body b = new Body(typeCode, sizeCode);
            b.orbitBand = orbitBand;
            b.habitable = habitable;
            b.home = home;
            b.traits.addAll(traits);
            districts.forEach(d -> b.districts.add(d.copy()));
            moons.forEach(m -> b.moons.add(m.copy()));
            return b;
        }
    }

    /** Distrito: su terreno y cupos, su clima y sus características (el clima primero) y sus yacimientos, uno por cupo. */
    static final class District {
        String kindCode;
        int slots;
        final List<String> zones = new ArrayList<>();
        final List<Source> sources = new ArrayList<>();

        /** Los cupos sin yacimiento, en orden. */
        List<Integer> freeSlots() {
            return IntStream.rangeClosed(1, slots).filter(n -> sources.stream().noneMatch(s -> s.slot() == n)).boxed()
                    .toList();
        }

        District copy() {
            District d = new District();
            d.kindCode = kindCode;
            d.slots = slots;
            d.zones.addAll(zones);
            d.sources.addAll(sources);
            return d;
        }
    }
}
