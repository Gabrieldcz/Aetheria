package com.aetheria.quests;

import com.aetheria.dialogue.DialogueService;
import net.minecraft.text.Text;

/**
 * The words of a quest in the reader's language. A quest file is written in Portuguese; its title, description,
 * steps and lines also live in the language files under {@code quest.aetheria.<id>.<part>}, and the text in the
 * file stays as the fallback (a quest added by a data pack without language keys still reads as written).
 * Everything here is translated by the client that shows it, never by the server.
 */
public final class QuestText {
    private QuestText() {}

    public static String key(QuestDefinition q, String part) { return "quest.aetheria." + q.id() + "." + part; }
    public static String stepKey(QuestDefinition q, int index) { return key(q, "step." + index); }
    public static String dialogueKey(QuestDefinition q, int index) { return key(q, "dialogue." + index); }

    public static Text title(QuestDefinition q) {
        return q.title().isEmpty() ? Text.translatable(q.titleKey()) : Text.translatableWithFallback(key(q, "title"), q.title());
    }
    public static Text description(QuestDefinition q) {
        return q.description().isEmpty() ? Text.translatable(key(q, "description")) : Text.translatableWithFallback(key(q, "description"), q.description());
    }
    /** The step's own words, or null when it has none (the screen then describes it from its type and target). */
    public static Text step(QuestDefinition q, int index) {
        var label = q.objectives().get(index).label();
        return label.isEmpty() ? null : Text.translatableWithFallback(stepKey(q, index), label);
    }
    /** A step's name for a title on screen: its words, or the quest's title. */
    public static Text stepOrTitle(QuestDefinition q, int index) {
        var step = step(q, index);
        return step == null ? title(q) : step;
    }
    public static Text dialogue(QuestDefinition q, int index) {
        return Text.translatableWithFallback(dialogueKey(q, index), q.dialogue().get(index));
    }

    // The same words for a conversation page (DialogueService sends strings the player's client resolves).
    public static String titleLine(QuestDefinition q) {
        return q.title().isEmpty() ? q.titleKey() : DialogueService.lineOr(key(q, "title"), q.title());
    }
    public static String descriptionLine(QuestDefinition q) {
        return DialogueService.lineOr(key(q, "description"), q.description());
    }
    public static String stepLine(QuestDefinition q, int index) {
        return DialogueService.lineOr(stepKey(q, index), q.objectives().get(index).label());
    }
    public static String dialogueLine(QuestDefinition q, int index) {
        return DialogueService.lineOr(dialogueKey(q, index), q.dialogue().get(index));
    }
}
