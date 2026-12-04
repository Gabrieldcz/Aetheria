package com.aetheria.quests;

import com.aetheria.util.ComboRules;

import java.util.Collection;
import java.util.Locale;
import java.util.Set;

/**
 * Como os tipos de objetivo mais novos contam: qual uso satisfaz USE_ABILITY, qual reação satisfaz TRIGGER_COMBO,
 * quais páginas do diário satisfazem OBSERVE_CREATURE, como CRAFT_ITEM mede o que foi feito depois que o passo abriu, e o
 * formato de uma tentativa de DEFEND_POINT. Java puro, então toda regra é testada sem servidor.
 */
public final class QuestProgressRules {
    /** Uma reação disparada enquanto um passo USE_ABILITY "any" está aberto vale este número de usos no total. */
    public static final int REACTION_CREDIT = 3;
    /** A reação de um colega de clã a esta distância também conta para TRIGGER_COMBO. */
    public static final double ALLY_RANGE = 20;
    /** Elementos a que uma habilidade pode pertencer (veja AbilityMath.element). */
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

    /** Se um uso (a classe de quem lançou, o id e o efeito da habilidade, e o elemento do efeito) satisfaz o alvo. */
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

    /** O que uma reação acrescenta a um passo USE_ABILITY aberto: o próprio uso já contou um. */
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
    /** {@code aetheria:crystal_deer} indica uma página do diário; {@code #aetheria:dragon}, toda página que começa com dragon_. */
    public static boolean creatureMatches(String target, String page) {
        boolean family = target.startsWith("#");
        String path = target.substring(target.indexOf(':') + 1);
        return family ? page.equals(path) || page.startsWith(path + "_") : page.equals(path);
    }

    /** Quantas páginas distintas do diário satisfazem o alvo. */
    public static int observed(String target, Collection<String> discovered) {
        int n = 0;
        for (String page : Set.copyOf(discovered)) if (creatureMatches(target, page)) n++;
        return n;
    }

    // ------------------------------------------------------------------ CRAFT_ITEM
    /**
     * A estatística de criação nunca diminui, então o passo guarda onde ela estava quando abriu (como {@code value + 1},
     * porque zero significa "ainda não guardado") e conta só o que foi feito desde então.
     */
    public static int craftBaseline(int statistic) { return Math.max(0, statistic) + 1; }

    public static int crafted(int statistic, int storedBaseline) {
        return storedBaseline <= 0 ? 0 : Math.max(0, statistic - (storedBaseline - 1));
    }

    // ------------------------------------------------------------------ DEFEND_POINT
    /** Guardiões numa onda (a primeira é a onda 0): três, depois mais um a cada onda, no máximo seis. */
    public static int waveSize(int wave) { return Math.min(6, 3 + Math.max(0, wave)); }
    /** Ticks que uma única onda pode durar antes de a tentativa ser cancelada. */
    public static final int WAVE_TICKS = 2400;
    /** Ticks entre o fim de uma tentativa fracassada e a próxima, para que as ondas não virem uma farm de mobs. */
    public static final int RETRY_TICKS = 600;
    /** Quanto além do raio do ponto o defensor pode se afastar. */
    public static final double LEASH = 14;

    public enum Defence { HOLD, NEXT_WAVE, WON, LOST }

    /**
     * O que acontece com uma defesa neste momento.
     *
     * @param alive      guardiões da onda atual ainda vivos
     * @param wave       ondas já vencidas
     * @param waves      ondas necessárias
     * @param defending  o defensor está vivo, no mesmo mundo e dentro da coleira
     * @param waveAge    ticks desde que a onda atual chegou
     */
    public static Defence defence(int alive, int wave, int waves, boolean defending, int waveAge) {
        if (!defending || waveAge > WAVE_TICKS) return Defence.LOST;
        if (alive > 0) return Defence.HOLD;
        return wave + 1 >= waves ? Defence.WON : Defence.NEXT_WAVE;
    }

    // ------------------------------------------------------------------ INTERACT_RITUAL
    /** Ticks que um rito leva do toque até a resposta, e quanto o celebrante pode se afastar nesse meio-tempo. */
    public static final int RITE_TICKS = 60;
    public static final double RITE_DRIFT = 8;

    /** Se um bloco clicado (ou um jogador) a esta distância do ponto do rito está dentro do seu círculo. */
    public static boolean inCircle(double dx, double dy, double dz, double radius) {
        return dx * dx + dz * dz <= radius * radius && Math.abs(dy) <= Math.max(6, radius);
    }

    private QuestProgressRules() {
    }
}
