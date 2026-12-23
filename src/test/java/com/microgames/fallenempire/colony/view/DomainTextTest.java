package com.microgames.fallenempire.colony.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.microgames.fallenempire.economy.catalog.ResourceUnit;

/** Cifras de la web de colonias: separador de miles de la norma española, signo, plurales y unidades. */
class DomainTextTest {

    private static final String NBSP = "\u00A0";

    @Test
    void fourDigitNumbersStayTogetherAndLongerOnesAreGroupedByThree() {
        assertEquals("0", DomainText.number(0));
        assertEquals("8900", DomainText.number(8900));
        assertEquals("12" + NBSP + "400", DomainText.number(12400));
        assertEquals("1" + NBSP + "245" + NBSP + "300", DomainText.number(1245300));
        assertEquals("100" + NBSP + "000", DomainText.number(100000));
        assertEquals("−15" + NBSP + "300", DomainText.number(-15300));
    }

    @Test
    void signedNumbersShowThePlusOnlyWhenPositive() {
        assertEquals("+12", DomainText.signed(12));
        assertEquals("0", DomainText.signed(0));
        assertEquals("−3", DomainText.signed(-3));
    }

    @Test
    void countsUseTheSingularOnlyForOne() {
        assertEquals("1 colonia", DomainText.count(1, "colonia", "colonias"));
        assertEquals("0 colonias", DomainText.count(0, "colonia", "colonias"));
        assertEquals("3 colonias", DomainText.count(3, "colonia", "colonias"));
    }

    @Test
    void everyUnitHasItsAbbreviation() {
        assertEquals("t", DomainText.unit(ResourceUnit.TON));
        assertEquals("u", DomainText.unit(ResourceUnit.UNIT));
        assertEquals("pt", DomainText.unit(ResourceUnit.POINT));
        assertEquals("u", DomainText.unit(null));
    }
}
