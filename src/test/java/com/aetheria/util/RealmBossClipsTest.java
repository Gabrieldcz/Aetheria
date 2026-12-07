package com.aetheria.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * F5: the Sentinela and the Arconte show each blow on the tick it is dealt. Before, the clips were stretched evenly
 * over the pattern and the contact came 5 to 25 ticks late (the Sentinela's meteor slam after the pattern had ended).
 */
class RealmBossClipsTest {
    private static float at(int attack, boolean magus, float ticks, int phase) {return RealmBossClips.frame(attack, magus, ticks, phase).seconds();}

    @Test void everyBlowShowsItsContactKeyframeOnTheTickOfTheDamage() {
        for (int phase = 1; phase <= 3; phase++) {
            int w = BossEncounterRules.windup(BossEncounterRules.METEOR, phase);
            assertEquals(RealmBossClips.AWAKENER_SLAM, at(1, false, w, phase), 1e-4, "Sentinela's slam on the meteor, phase " + phase);
            assertEquals(RealmBossClips.MAGUS_THROW, at(1, true, w, phase), 1e-4, "Arconte's throw on the meteor, phase " + phase);
            w = BossEncounterRules.windup(BossEncounterRules.BEAM, phase);
            int[] pulses = RealmBossClips.blows(BossEncounterRules.BEAM, phase);
            for (int i = 0; i < 3; i++) assertEquals(RealmBossClips.AWAKENER_THRUSTS[i], at(2, false, w + pulses[i], phase), 1e-4, "beam thrust " + i);
            assertEquals(RealmBossClips.MAGUS_THROW, at(2, true, w, phase), 1e-4);
            assertEquals(RealmBossClips.MAGUS_CAST, at(2, true, w + 14, phase), 1e-4);
            assertEquals(RealmBossClips.MAGUS_CAST, at(2, true, w + 28, phase), 1e-4);
            w = BossEncounterRules.windup(BossEncounterRules.WAVE, phase);
            assertEquals(RealmBossClips.AWAKENER_LUNGE, at(3, false, w, phase), 1e-4);
            assertEquals(RealmBossClips.MAGUS_LEAN, at(3, true, w, phase), 1e-4);
            w = BossEncounterRules.windup(BossEncounterRules.SEEKER, phase);
            assertEquals(RealmBossClips.AWAKENER_LUNGE, at(4, false, w, phase), 1e-4);
            assertEquals(RealmBossClips.MAGUS_PULL, at(4, true, w, phase), 1e-4);
            w = BossEncounterRules.windup(BossEncounterRules.COMBO, phase);
            int[] arcs = RealmBossClips.blows(BossEncounterRules.COMBO, phase);
            assertEquals(phase + 1, arcs.length);
            for (int arc : arcs) {
                assertEquals(RealmBossClips.AWAKENER_LUNGE, at(5, false, w + arc, phase), 1e-4, "Sentinela's lunge on arc " + arc);
                var frame = RealmBossClips.frame(5, true, w + arc, phase);
                assertTrue(frame.clip().startsWith("animation.magus.cast.quick"));
                assertEquals(RealmBossClips.MAGUS_QUICK, frame.seconds(), 1e-4, "Arconte's quick cast peaks on arc " + arc);
            }
        }
    }

    @Test void theClipsStayInsideTheirLengthAndMoveSmoothly() {
        java.util.Map<String, Float> lengths = java.util.Map.ofEntries(
                java.util.Map.entry("animation.awakener.meteor_charge", 6F), java.util.Map.entry("animation.awakener.beam_large", 3F),
                java.util.Map.entry("animation.awakener.beam_1", 1.5F), java.util.Map.entry("animation.awakener.meteor_channel", 6F),
                java.util.Map.entry("animation.magus.casting", 2F), java.util.Map.entry("animation.magus.casting2", 2F),
                java.util.Map.entry("animation.magus.intro", 1.5F), java.util.Map.entry("animation.magus.glovepull", 3F),
                java.util.Map.entry("animation.magus.glovepull3", 3F), java.util.Map.entry("animation.magus.dashforward", 1F),
                java.util.Map.entry("animation.magus.cast.quick", .5F), java.util.Map.entry("animation.magus.cast.quick2", .5F));
        for (int attack = 1; attack <= 6; attack++) for (boolean magus : new boolean[]{false, true}) for (int phase = 1; phase <= 3; phase++) {
            int end = BossEncounterRules.windup(attack, phase) + RealmBossClips.tail(attack, phase);
            RealmBossClips.Frame before = null;
            for (float t = 0; t <= end; t += .5F) {
                var f = RealmBossClips.frame(attack, magus, t, phase);
                assertTrue(lengths.containsKey(f.clip()), "unknown clip " + f.clip());
                assertTrue(f.seconds() >= 0 && f.seconds() <= lengths.get(f.clip()) + 1e-4, f.clip() + " at " + f.seconds());
                // Within one clip, half a tick never jumps more than a fifth of a second (no snapping on a hit).
                if (before != null && before.clip().equals(f.clip())) assertTrue(Math.abs(f.seconds() - before.seconds()) < .2F, "attack " + attack + (magus ? " magus" : " awakener") + " phase " + phase + " jumps at " + t + ": " + before.seconds() + " -> " + f.seconds());
                before = f;
            }
        }
    }

    @Test void theMapHoldsOutsideItsAnchors() {
        assertEquals(0, RealmBossClips.map(-3, 0, 0, 10, 1), 1e-6);
        assertEquals(.5F, RealmBossClips.map(5, 0, 0, 10, 1), 1e-6);
        assertEquals(1, RealmBossClips.map(99, 0, 0, 10, 1), 1e-6);
        assertEquals(.75F, RealmBossClips.map(15, 0, 0, 10, 1, 20, .5F), 1e-6, "runs backwards to pull back");
    }
}
