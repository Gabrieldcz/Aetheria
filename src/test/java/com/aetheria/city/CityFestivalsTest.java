package com.aetheria.city;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CityFestivalsTest {
    @Test
    void scheduledFestivalMatchesCitizenScheduleFestaEvenings() {
        long festaDay = -1;
        for (long d = 0; d < 8; d++) {
            if (CitizenSchedule.festa(d)) {
                festaDay = d;
                break;
            }
        }
        assertTrue(festaDay >= 0);
        assertFalse(CityFestivals.isScheduledFestival(festaDay * 24_000L + 6_000L));
        assertTrue(CityFestivals.isScheduledFestival(festaDay * 24_000L + 13_000L));
        assertTrue(CityFestivals.isScheduledFestival(festaDay * 24_000L + 18_000L));
        assertFalse(CityFestivals.isScheduledFestival(festaDay * 24_000L + 21_000L));
        assertFalse(CityFestivals.isScheduledFestival((festaDay + 1) * 24_000L + 15_000L));
    }

    @Test
    void contextualCitizenRemarksCoverFestivalRanksMilestonesAndClasses() {
        var festivalCtx = new CitizenTalk.PlayerContext(
                CityReputation.Rank.OUTSIDER, "geomancer", "terran", true, false, false, false, false, false, false);
        assertEquals("citizen.aetheria.dialogue.festival", CitizenTalk.dialogueRemarkKey(1, festivalCtx));

        boolean sawFestivalCheer = false;
        for (long s = 0; s < 40; s++) {
            String k = CitizenTalk.contextualGreetKey(2, s, festivalCtx);
            if (k != null && k.startsWith("citizen.aetheria.festival.cheer.")) sawFestivalCheer = true;
        }
        assertTrue(sawFestivalCheer);

        var champCtx = new CitizenTalk.PlayerContext(
                CityReputation.Rank.CHAMPION, "pyromancer", "cinderborn", false, true, true, true, true, true, true);
        boolean sawChampGuard = false, sawMilestone = false, sawClassOrLineage = false;
        for (long s = 0; s < 200; s++) {
            String k = CitizenTalk.contextualGreetKey(0, s, champCtx);
            if ("citizen.aetheria.rank.champion.guard".equals(k)) sawChampGuard = true;
            if (k != null && k.startsWith("citizen.aetheria.milestone.")) sawMilestone = true;
            if (k != null && (k.startsWith("citizen.aetheria.vocation.") || k.startsWith("citizen.aetheria.lineage."))) sawClassOrLineage = true;
        }
        assertTrue(sawChampGuard);
        assertTrue(sawMilestone);
        assertTrue(sawClassOrLineage);

        for (String cls : List.of("geomancer", "pyromancer", "hydromancer", "aeromancer", "cryomancer", "voidblade")) {
            assertNotNull(CitizenTalk.vocationRemarkKey(cls), cls);
        }
        for (String lin : List.of("terran", "cinderborn", "atlantean", "zephyr", "echoborn", "titanborn")) {
            assertNotNull(CitizenTalk.lineageRemarkKey(lin), lin);
        }
    }
}
