package com.aetheria.social;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Clans2Test {
    @Test
    void sanitizeMottoStripsFormattingAndBoundsLength() {
        assertEquals("", Clans.sanitizeMotto(null));
        assertEquals("", Clans.sanitizeMotto("   "));
        assertEquals("Pelo Reino de Aetheria", Clans.sanitizeMotto("  §6Pelo Reino\nde Aetheria  "));
        String longText = "A".repeat(80);
        assertEquals(Clans.MAX_MOTTO_LEN, Clans.sanitizeMotto(longText).length());
    }

    @Test
    void crestColorLookupAndCycleCoverEntirePalette() {
        assertEquals(Clans.CREST_COLORS.length, Clans.CREST_NAMES.size());
        for (int i = 0; i < Clans.CREST_NAMES.size(); i++) {
            assertEquals(Clans.CREST_COLORS[i], Clans.colorByName(Clans.CREST_NAMES.get(i)));
        }
        assertEquals(Clans.DEFAULT_COLOR, Clans.colorByName("unknown_color"));
        int col = Clans.CREST_COLORS[0];
        for (int i = 0; i < Clans.CREST_COLORS.length; i++) {
            col = Clans.nextColor(col);
        }
        assertEquals(Clans.CREST_COLORS[0], col);
    }
}
