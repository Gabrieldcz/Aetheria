package com.aetheria.quests;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * When a quest begins on its own. Nobody "accepts" a quest any more: it becomes active when something natural happens,
 * and only the reward is still fetched by hand. Pure Java, so the rules are unit-tested without a server.
 *
 * <ul>
 * <li><b>CHAIN</b> (chapters, arcs, elemental trials, and the journey's goals of level and trial): under way the
 * moment everything before it has been claimed.</li>
 * <li><b>CONTEXT</b> (side stories and errands): under way when the player comes within {@link #ENTER} blocks of who
 * gives it, or stumbles on what it is about (its biome, its place, its creature). At most {@link #CONTEXT_LIMIT} of
 * them at once; the rest wait in the journal. Villagers and travellers hand out one errand at a time, and not another
 * until the player has gone away and come back.</li>
 * <li><b>DISCOVERY</b> (the survival journey): under way when the player does the thing for the first time: holds the
 * item, kills the creature, sets foot in the place. They read as milestones, never as a list handed out at once.</li>
 * </ul>
 *
 * A quest the player gave up stays quiet until a new trigger: walking away from who gives it and coming back, asking
 * about it, or picking it up again in the journal.
 */
public final class QuestTriggers {
    /** Side stories and errands under way at the same time. */
    public static final int CONTEXT_LIMIT = 3;
    /** Blocks from the giver at which a quest begins, and at which the player counts as gone again. */
    public static final double ENTER = 24, LEAVE = 40;
    /** Bumped when the rules change in a way old saves must be walked through once. */
    public static final int VERSION = 1;

    public enum Kind { CHAIN, CONTEXT, DISCOVERY }

    /** What the server knows about the player at this moment; every answer is cheap and loads nothing. */
    public interface Facts {
        /** Within {@link #ENTER} of this giver: a story character, "minecraft:villager" or "aetheria:traveler". */
        boolean near(String giver);
        /** Beyond {@link #LEAVE} of every such giver. */
        boolean away(String giver);
        boolean holds(String item);
        boolean inBiome(String biome);
        boolean inStructure(String structure);
        /**
         * A creature of the mod seen and written down in the field journal, or slain before; any creature slain this
         * very moment. (A zombie killed last week begins nothing: the journey counts from the kill that starts it.)
         */
        boolean met(String creature);
        /** Picks one errand among several of the same giver (the nearest one's own taste); any number. */
        int taste(String giver);
    }

    public static Kind kind(QuestDefinition quest) {
        return switch (QuestGroups.of(quest.id())) {
            case MAIN, ARCS, TRIALS -> Kind.CHAIN;
            case SIDE, ERRANDS -> Kind.CONTEXT;
            case JOURNEY -> switch (quest.objectives().getFirst().type()) {
                case COLLECT_ITEM, KILL_MOB, VISIT_BIOME, VISIT_STRUCTURE -> Kind.DISCOVERY;
                default -> Kind.CHAIN;
            };
        };
    }

    /** Errands of villagers and travellers: any of them gives and receives, so they are dealt one at a time. */
    public static boolean pooled(QuestDefinition quest) { return quest.npc().contains(":"); }

    /** The player has just come across what the quest's first step is about. */
    public static boolean discovered(QuestDefinition quest, Facts facts) {
        var first = quest.objectives().getFirst();
        return switch (first.type()) {
            case COLLECT_ITEM -> kind(quest) == Kind.DISCOVERY && facts.holds(first.target());
            case VISIT_BIOME -> facts.inBiome(first.target());
            case VISIT_STRUCTURE -> facts.inStructure(first.target());
            // The journey begins a hunt on its first kill. For a side story only a creature of the mod is a discovery:
            // a common zombie belongs to whoever asks for it.
            case KILL_MOB -> (kind(quest) == Kind.DISCOVERY || first.target().startsWith("aetheria:")) && facts.met(first.target());
            default -> false;
        };
    }

    /** Side stories and errands under way: what the limit counts. */
    public static int contextLoad(Collection<String> active) {
        int n = 0;
        for (String id : active) { var group = QuestGroups.of(id); if (group == QuestGroups.Group.SIDE || group == QuestGroups.Group.ERRANDS) n++; }
        return n;
    }

    /**
     * The errand a giver has for this player: the first still open one of the first {@code reach} counted from the
     * giver's taste, or null when one of the pool is already under way or nothing is left within reach.
     */
    public static String errand(List<String> pool, int taste, int reach, Collection<QuestDefinition> catalogue, PlayerQuestData data) {
        for (String id : pool) if (data.isActive(id)) return null;
        var claimed = Set.copyOf(data.claimed());
        int start = Math.floorMod(taste, Math.max(1, pool.size()));
        for (int k = 0; k < Math.min(reach, pool.size()); k++) {
            String id = pool.get((start + k) % pool.size());
            for (var quest : catalogue)
                if (quest.id().equals(id) && !claimed.contains(id) && !data.abandoned(id) && QuestRules.prerequisitesMet(quest, claimed)) return id;
        }
        return null;
    }

    /** Giving a quest up. An errand given up also closes the visit: its giver has no other until the player comes back. */
    public static PlayerQuestData abandon(QuestDefinition quest, PlayerQuestData data) {
        if (!data.isActive(quest.id())) return data;
        data = data.abandon(quest.id());
        return pooled(quest) ? data.withResting(quest.npc(), true) : data;
    }

    /** The marks a handed-in quest leaves: an errand closes the visit to its giver. */
    public static PlayerQuestData handedIn(QuestDefinition quest, PlayerQuestData data) {
        return pooled(quest) ? data.withResting(quest.npc(), true) : data;
    }

    /**
     * The player asks for a quest by hand (asking its giver, or picking it up again in the journal). Asking is a
     * trigger of its own, so it lifts the "gave it up" mark; only the limit can still say no.
     */
    public static QuestRules.StartResult checkResume(QuestDefinition quest, PlayerQuestData data) {
        var result = QuestRules.checkStart(quest, data);
        if (result != QuestRules.StartResult.OK) return result;
        return kind(quest) == Kind.CONTEXT && contextLoad(data.active()) >= CONTEXT_LIMIT ? QuestRules.StartResult.TOO_MANY : QuestRules.StartResult.OK;
    }

    /** What a pass decided: the quests that begin now, in catalogue order, and the data with its marks brought up to date. */
    public record Decision(List<String> begin, PlayerQuestData data) {}

    /**
     * One pass over the catalogue. It never begins a claimed or active quest, never passes the limit, and brings the
     * "gave it up" and "one errand per visit" marks up to date (they lift once the player has gone away).
     *
     * @param villagerErrands how far a villager looks past its own taste for an open errand (travellers look at all)
     */
    public static Decision evaluate(Collection<QuestDefinition> catalogue, PlayerQuestData data, Facts facts, int villagerErrands) {
        var claimed = Set.copyOf(data.claimed());
        // Marks lift when the player is away from the giver (or, with no giver, no longer standing in the discovery).
        for (var quest : catalogue) {
            if (!data.abandoned(quest.id())) continue;
            boolean lifted = quest.npc().isEmpty() ? kind(quest) == Kind.DISCOVERY && !discovered(quest, facts) : facts.away(quest.npc());
            if (lifted) data = data.withAbandoned(quest.id(), false);
        }
        var givers = new HashSet<String>();
        for (var quest : catalogue) if (pooled(quest)) givers.add(quest.npc());
        for (String giver : givers) if (data.resting(giver) && facts.away(giver)) data = data.withResting(giver, false);

        var begin = new ArrayList<String>();
        int load = contextLoad(data.active());
        var dealt = new HashSet<String>();
        for (var quest : catalogue) {
            String id = quest.id();
            if (claimed.contains(id) || data.isActive(id) || data.abandoned(id) || !QuestRules.prerequisitesMet(quest, claimed)) continue;
            switch (kind(quest)) {
                case CHAIN -> begin.add(id);
                case DISCOVERY -> { if (discovered(quest, facts)) begin.add(id); }
                case CONTEXT -> {
                    if (load < CONTEXT_LIMIT && !pooled(quest) && (facts.near(quest.npc()) || discovered(quest, facts))) { begin.add(id); load++; }
                }
            }
        }
        // Errands come after the side stories: when only one place is left, the character with a name gets it.
        for (var quest : catalogue) {
            if (load >= CONTEXT_LIMIT) break;
            String giver = quest.npc();
            if (kind(quest) != Kind.CONTEXT || !pooled(quest) || dealt.contains(giver) || data.resting(giver) || !facts.near(giver)) continue;
            dealt.add(giver);
            var pool = new ArrayList<String>();
            for (var other : catalogue) if (other.npc().equals(giver)) pool.add(other.id());
            String pick = errand(pool, facts.taste(giver), giver.equals("minecraft:villager") ? villagerErrands : pool.size(), catalogue, data);
            if (pick == null) continue;
            begin.add(pick); load++;
        }
        return new Decision(List.copyOf(begin), data);
    }

    private QuestTriggers() {
    }
}
