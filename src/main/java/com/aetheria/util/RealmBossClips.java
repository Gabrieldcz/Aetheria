package com.aetheria.util;

/**
 * Which authored clip the Sentinela (awakener rig) and the Arconte (magus rig) play during a pattern, and where in it.
 *
 * <p>Until front F5 each clip was stretched evenly over the pattern, a leftover of an older, slower timeline: the
 * Sentinela slammed for her meteor a second after the pattern had ended, the beam thrusts and the wave lunge came 5 to
 * 25 ticks after the hit, and every combo pose came after its arc. Here the clip time is a piecewise-linear map whose
 * anchors put the clip's contact keyframe on the very tick the server deals the damage (see
 * {@code RealmBossEntity}: the release at the end of the warning, the beam pulses 14 and 28 ticks later, the combo arcs
 * one gap apart). Between anchors the clip runs forwards or, to pull back for the next blow, backwards.</p>
 *
 * <p>The contact keyframes, from {@code animations/arcane_bosses.json}: awakener meteor_charge slam 4.83 s (rising
 * from 3.0 s), beam_large left-arm thrusts 1.08 / 1.50 / 1.92 s, beam_1 lunge 1.0 s (wound back at 0.42 s); magus
 * casting throw 1.25 s (arm overhead at 0.75 s) and forward cast 1.75 s, intro lean 1.0 s, glovepull release 2.62 s,
 * cast.quick peak 0.25 s.</p>
 */
public final class RealmBossClips {
    /** A clip and the time to show in it. */
    public record Frame(String clip, float seconds) {}

    public static final float AWAKENER_SLAM = 4.83F, AWAKENER_LUNGE = 1.0F, MAGUS_THROW = 1.25F, MAGUS_CAST = 1.75F, MAGUS_LEAN = 1.0F, MAGUS_PULL = 2.62F, MAGUS_QUICK = .25F;
    public static final float[] AWAKENER_THRUSTS = {1.08F, 1.50F, 1.92F};

    /** Ticks after the release at which the pattern deals its blows (the release itself is tick 0). */
    public static int[] blows(int attack, int phase) {
        return switch (attack) {
            case BossEncounterRules.BEAM -> new int[]{0, 14, 28};
            case BossEncounterRules.COMBO -> {int hits = phase + 1, gap = phase >= 3 ? 14 : 18; int[] out = new int[hits]; for (int i = 0; i < hits; i++) out[i] = gap * i; yield out;}
            default -> new int[]{0};
        };
    }

    /** How long the pattern lasts after the release (as RealmBossEntity ends it). */
    public static int tail(int attack, int phase) {
        return switch (attack) {
            case BossEncounterRules.COMBO -> (phase + 1) * (phase >= 3 ? 14 : 18);
            case BossEncounterRules.BEAM -> 44;
            case BossEncounterRules.METEOR, BossEncounterRules.WAVE -> 42;
            default -> 20;
        };
    }

    /**
     * The frame for {@code ticks} after the pattern began.
     * @param magus true for the Arconte's rig, false for the Sentinela's
     */
    public static Frame frame(int attack, boolean magus, float ticks, int phase) {
        int w = BossEncounterRules.windup(attack, phase), end = w + tail(attack, phase);
        return magus ? magus(attack, ticks, w, end, phase) : awakener(attack, ticks, w, end, phase);
    }

    private static Frame awakener(int attack, float t, int w, int end, int phase) {
        return switch (attack) {
            // Rises out of the charge loop through the warning and slams on the release.
            case BossEncounterRules.METEOR -> new Frame("animation.awakener.meteor_charge", map(t, 0, 3.0F, w - 7, 4.5F, w, AWAKENER_SLAM, end, 6F));
            case BossEncounterRules.BEAM -> new Frame("animation.awakener.beam_large", map(t, 0, 0F, w, AWAKENER_THRUSTS[0], w + 14, AWAKENER_THRUSTS[1], w + 28, AWAKENER_THRUSTS[2], end, 3F));
            case BossEncounterRules.WAVE, BossEncounterRules.SEEKER -> new Frame("animation.awakener.beam_1", map(t, 0, 0F, w - 8, .42F, w, AWAKENER_LUNGE, end, 1.5F));
            case BossEncounterRules.COMBO -> new Frame("animation.awakener.beam_1", combo(t, w, end, phase, .42F, AWAKENER_LUNGE, 1.5F));
            default -> new Frame("animation.awakener.meteor_channel", Math.max(0, t) / Math.max(1, end) * 6F);
        };
    }

    private static Frame magus(int attack, float t, int w, int end, int phase) {
        return switch (attack) {
            // Arm overhead through the warning, the throw comes down on the release.
            case BossEncounterRules.METEOR -> new Frame("animation.magus.casting", map(t, 0, 0F, w - 8, .75F, w, MAGUS_THROW, end, 2F));
            // Throw on the first pulse, forward cast on the second, pulls back and casts again on the third.
            case BossEncounterRules.BEAM -> new Frame("animation.magus.casting2", map(t, 0, 0F, w - 8, .75F, w, MAGUS_THROW, w + 14, MAGUS_CAST, w + 21, 1.5F, w + 28, MAGUS_CAST, end, 2F));
            case BossEncounterRules.WAVE -> new Frame("animation.magus.intro", map(t, 0, 0F, w - 6, .75F, w, MAGUS_LEAN, end, 1.5F));
            case BossEncounterRules.SEEKER -> new Frame("animation.magus.glovepull", map(t, 0, 0F, w, MAGUS_PULL, end, 3F));
            case BossEncounterRules.COMBO -> {
                // The dash forward through the warning, then a quick cast on each arc, peaking on the blow.
                if (t < w - 5) yield new Frame("animation.magus.dashforward", map(t, 0, 0F, w - 5, 1F));
                int[] blows = blows(attack, phase);int i = 0;
                for (int k = 0; k < blows.length; k++) if (t >= w + blows[k] - 5) i = k;
                float local = t - (w + blows[i]);
                yield new Frame(i % 2 == 0 ? "animation.magus.cast.quick" : "animation.magus.cast.quick2", Math.clamp(MAGUS_QUICK + local / 20F, 0F, .5F));
            }
            default -> new Frame("animation.magus.glovepull3", map(t, 0, 0F, w, MAGUS_PULL, end, 3F));
        };
    }

    /** Wound back before each arc, the lunge on the blow, back to the wind-up for the next one, follow-through after the last. */
    private static float combo(float t, int w, int end, int phase, float back, float lunge, float rest) {
        int[] blows = blows(BossEncounterRules.COMBO, phase);
        float[] anchors = new float[4 + blows.length * 4];int n = 0;
        anchors[n++] = 0;anchors[n++] = 0;
        for (int b : blows) {anchors[n++] = w + b - 8;anchors[n++] = back;anchors[n++] = w + b;anchors[n++] = lunge;}
        anchors[n++] = end;anchors[n++] = rest;
        return map(t, java.util.Arrays.copyOf(anchors, n));
    }

    /** Piecewise-linear map through (tick, seconds) pairs; before the first and after the last it holds. */
    public static float map(float t, float... pairs) {
        if (t <= pairs[0]) return pairs[1];
        for (int i = 2; i < pairs.length; i += 2) {
            float t0 = pairs[i - 2], t1 = pairs[i];
            if (t <= t1) return t1 <= t0 ? pairs[i + 1] : pairs[i - 1] + (pairs[i + 1] - pairs[i - 1]) * (t - t0) / (t1 - t0);
        }
        return pairs[pairs.length - 1];
    }

    private RealmBossClips() {}
}
