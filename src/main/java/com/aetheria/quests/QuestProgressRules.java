package com.aetheria.quests;

import com.aetheria.util.ComboRules;

import java.util.Collection;
import java.util.Locale;
import java.util.Set;

/**
 * How the newer objective types count: which cast satisfies USE_ABILITY, which reaction satisfies TRIGGER_COMBO,
 * which journal pages satisfy OBSERVE_CREATURE, how CRAFT_ITEM measures what was made after the step opened, and the
 * shape of a DEFEND_POINT attempt. Pure Java, so every rule is tested without a server.
 */
public final class QuestProgressRules {
    /** A reaction set off while an "any" USE_ABILITY step is open is worth this many casts in all. */
    public static final int REACTION_CREDIT = 3;
    /** A clanmate's reaction this close also counts for TRIGGER_COMBO. */
    public static final double ALLY_RANGE = 20;
    /** Elements an ability may belong to (see AbilityMath.element). */
    public static final Set<String> ELEMENTS = Set.of("earth", "fire", "water", "air", "ice", "void");

    // ------------------------------------------------------------------ USE_ABILITY
    public static boolean validAbilityTarget(String target) {
        if (target.equals("any")) return true;
        int cut = target.indexOf(':');
        if (cut <= 0 || cut == target.length() - 1) return false;
        String kind = target.substring(0, cut), value = target.substring(cut + 1);
        return switch (kind) {
            case "element" -> ELEMENTS.contains(value);
            case "class", "ability", "effect" -> value.matches("[a-z0-9_]+");
            default -> false;
        };
    }

    /** Whether a cast (the caster's class, the ability's id and effect, and the effect's element) satisfies the target. */
    public static boolean abilityMatches(String target, String vocation, String abilityId, String effect, String element) {
        if (target.equals("any")) return true;
        int cut = target.indexOf(':');
        if (cut <= 0) return false;
        String value = target.substring(cut + 1);
        return switch (target.substring(0, cut)) {
            case "element" -> value.equals(element);
            case "class" -> value.equals(vocation);
            case "ability" -> value.equals(abilityId);
            case "effect" -> value.equals(effect);
            default -> false;
        };
    }

    /** What a reaction adds to an open USE_ABILITY step: the cast itself already counted one. */
    public static int reactionBonus(String target) {
        return target.equals("any") ? REACTION_CREDIT - 1 : 0;
    }

    // ------------------------------------------------------------------ TRIGGER_COMBO
    public static boolean validComboTarget(String target) {
        if (target.equals("any")) return true;
        if (!target.startsWith("kind:")) return false;
        String name = target.substring(5);
        for (var kind : ComboRules.Kind.values()) if (kind.name().toLowerCase(Locale.ROOT).equals(name)) return true;
        return false;
    }

    public static boolean reactionMatches(String target, ComboRules.Kind kind) {
        return target.equals("any") || kind != null && target.equals("kind:" + kind.name().toLowerCase(Locale.ROOT));
    }

    // ------------------------------------------------------------------ OBSERVE_CREATURE
    /** {@code aetheria:crystal_deer} names one journal page; {@code #aetheria:dragon} every page that starts with dragon_. */
    public static boolean creatureMatches(String target, String page) {
        boolean family = target.startsWith("#");
        String path = target.substring(target.indexOf(':') + 1);
        return family ? page.equals(path) || page.startsWith(path + "_") : page.equals(path);
    }

    /** How many distinct journal pages satisfy the target. */
    public static int observed(String target, Collection<String> discovered) {
        int n = 0;
        for (String page : Set.copyOf(discovered)) if (creatureMatches(target, page)) n++;
        return n;
    }

    // ------------------------------------------------------------------ CRAFT_ITEM
    /**
     * The crafting statistic never goes down, so the step stores where it stood when it opened (as {@code value + 1},
     * because zero means "not stored yet") and counts only what was made since.
     */
    public static int craftBaseline(int statistic) { return Math.max(0, statistic) + 1; }

    public static int crafted(int statistic, int storedBaseline) {
        return storedBaseline <= 0 ? 0 : Math.max(0, statistic - (storedBaseline - 1));
    }

    // ------------------------------------------------------------------ DEFEND_POINT
    /** Guardians in a wave (the first is wave 0): three, then one more each wave, six at most. */
    public static int waveSize(int wave) { return Math.min(6, 3 + Math.max(0, wave)); }
    /** Ticks a single wave may last before the attempt is called off. */
    public static final int WAVE_TICKS = 2400;
    /** Ticks between the end of a failed attempt and the next one, so the waves are not a mob farm. */
    public static final int RETRY_TICKS = 600;
    /** How far past the point's radius the defender may stray. */
    public static final double LEASH = 14;

    public enum Defence { HOLD, NEXT_WAVE, WON, LOST }

    /**
     * What happens to a defence this moment.
     *
     * @param alive      guardians of the current wave still alive
     * @param wave       waves already cleared
     * @param waves      waves needed
     * @param defending  the defender is alive, in the same world and within the leash
     * @param waveAge    ticks since the current wave arrived
     */
    public static Defence defence(int alive, int wave, int waves, boolean defending, int waveAge) {
        if (!defending || waveAge > WAVE_TICKS) return Defence.LOST;
        if (alive > 0) return Defence.HOLD;
        return wave + 1 >= waves ? Defence.WON : Defence.NEXT_WAVE;
    }

    // ------------------------------------------------------------------ INTERACT_RITUAL
    /** Ticks a rite takes from the touch to its answer, and how far the celebrant may drift meanwhile. */
    public static final int RITE_TICKS = 60;
    public static final double RITE_DRIFT = 8;

    /** Whether a clicked block (or a player) at this distance from the rite's point is inside its circle. */
    public static boolean inCircle(double dx, double dy, double dz, double radius) {
        return dx * dx + dz * dz <= radius * radius && Math.abs(dy) <= Math.max(6, radius);
    }

    private QuestProgressRules() {
    }
}
