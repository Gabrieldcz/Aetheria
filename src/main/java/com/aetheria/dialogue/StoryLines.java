package com.aetheria.dialogue;

import com.aetheria.character.CharacterGroups;
import com.aetheria.dialogue.DialogueService.Choice;
import com.aetheria.dialogue.DialogueService.Node;
import com.aetheria.quests.PlayerQuestData;
import com.aetheria.quests.QuestDefinition;
import com.aetheria.quests.QuestRules;
import com.aetheria.quests.StoryNpcs;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * A conversa de um personagem da história, montada a partir de fatos simples sobre o jogador: as missões entre eles, a
 * classe e a linhagem que o jogador escolheu, e as respostas que o jogador já deu. Nenhum tipo do servidor aqui, então a árvore inteira
 * tem teste unitário. O texto fica em data/aetheria/dialogue/story_npcs.json.
 *
 * <p>Uma página nunca oferece mais de {@link #MAX_CHOICES} respostas (o packet da conversa leva seis): a primeira
 * página mostra as duas tarefas mais urgentes, "as outras tarefas" atrás de uma resposta, conversa fiada atrás de outra, e no máximo
 * uma pergunta que o personagem quer fazer.</p>
 */
public final class StoryLines {
    public static final int MAX_CHOICES = 6;
    private static final JsonObject LORE;
    static {
        try (var in = StoryLines.class.getResourceAsStream("/data/aetheria/dialogue/story_npcs.json")) {
            LORE = JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }

    /** Fields that are not words to be read: ids, conditions, actions and numbers stay as they are. */
    private static final java.util.Set<String> NOT_TEXT = java.util.Set.of("id", "after", "action", "decision", "voice", "value");
    /** The same file with every line replaced by its language key (story.aetheria.<npc>.<path>): what goes to the player. */
    private static final JsonObject KEYED = keyed(LORE, "story.aetheria");
    private static com.google.gson.JsonElement keyedElement(com.google.gson.JsonElement e, String path) {
        if (e.isJsonObject()) return keyed(e.getAsJsonObject(), path);
        if (e.isJsonArray()) { var out = new com.google.gson.JsonArray(); int i = 0; for (var x : e.getAsJsonArray()) out.add(keyedElement(x, path + "." + i++)); return out; }
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) return new com.google.gson.JsonPrimitive(path);
        return e;
    }
    private static JsonObject keyed(JsonObject o, String path) {
        var out = new JsonObject();
        for (var en : o.entrySet()) {
            if (NOT_TEXT.contains(en.getKey())) { out.add(en.getKey(), en.getValue()); continue; }
            out.add(en.getKey(), keyedElement(en.getValue(), path + "." + key(en.getKey())));
        }
        return out;
    }
    /** A field name as part of a key: "#melee" (a group's line) becomes "group_melee". */
    static String key(String field) { return field.toLowerCase(Locale.ROOT).replace("#", "group_").replaceAll("[^a-z0-9_]", "_"); }

    /** The file as written (Portuguese): structure for the tests and the journal. */
    public static JsonObject lore(String npc) { return LORE.getAsJsonObject(npc); }
    private static JsonObject said(String npc) { return KEYED.getAsJsonObject(npc); }

    /** O que este personagem diz sobre a classe do jogador: a fala própria, a fala do grupo dela, ou a geral. */
    public static String classLine(String npc, String vocation) {
        var lore = said(npc); var lines = lore.getAsJsonObject("classes");
        if (vocation != null && lines.has(vocation)) return lines.get(vocation).getAsString();
        var group = vocation == null ? CharacterGroups.ClassGroup.ALL : CharacterGroups.ofClass(vocation);
        String key = "#" + group.name().toLowerCase(Locale.ROOT);
        return group != CharacterGroups.ClassGroup.ALL && lines.has(key) ? lines.get(key).getAsString() : lore.get("path_default").getAsString();
    }

    /** O que este personagem diz sobre a linhagem do jogador, ou uma string vazia quando não tem nada a dizer. */
    public static String lineageLine(String npc, String lineage) {
        var lines = said(npc).getAsJsonObject("lineages");
        if (lineage == null || lineage.isEmpty()) return "";
        if (lines.has(lineage)) return lines.get(lineage).getAsString();
        var group = CharacterGroups.ofLineage(lineage);
        String key = "#" + group.name().toLowerCase(Locale.ROOT);
        return group != CharacterGroups.LineageGroup.ALL && lines.has(key) ? lines.get(key).getAsString() : "";
    }

    /** Ids de toda decisão que algum personagem pode pedir, na ordem do arquivo (usado pelos testes e pelo diário). */
    public static List<String> decisions() {
        var out = new ArrayList<String>();
        for (String npc : LORE.keySet()) if (lore(npc).has("decisions")) for (var d : lore(npc).getAsJsonArray("decisions")) out.add(d.getAsJsonObject().get("id").getAsString());
        return out;
    }

    private static int urgency(QuestRules.State state) {
        return switch (state) { case COMPLETED -> 0; case ACTIVE -> 1; case AVAILABLE -> 2; default -> 3; };
    }

    /**
     * @param quests   as missões entre este personagem e o jogador (nunca as LOCKED), na ordem do catálogo; a missão
     *                 {@code i} fica na página {@code "q" + i}, que os clientes automatizados abrem diretamente
     * @param vocation o id da classe do jogador, ou uma string vazia antes de criar o personagem
     * @param day      o número do dia do mundo (saudações e despedidas variam com ele)
     * @param rumor    0-2, qual boato aparece primeiro hoje
     * @param focus    qual missão a conversa informa como a principal
     */
    public static DialogueService.Tree build(String id, PlayerQuestData data, List<QuestDefinition> quests, String vocation, String lineage, long day, int rumor, int focus) {
        var lore = said(id);
        var nodes = new LinkedHashMap<String, Node>();
        record Task(int order, Choice choice) {}
        var tasks = new ArrayList<Task>();
        for (int i = 0; i < quests.size(); i++) {
            var q = quests.get(i); var state = QuestRules.state(q, data);
            // the quest's own words go out as language keys (with the file's words as fallback): the reader's client picks the language
            var lines = java.util.stream.IntStream.range(0, q.dialogue().size()).mapToObj(n -> com.aetheria.quests.QuestText.dialogueLine(q, n)).toList();
            String line = lines.get(Math.min(switch (state) { case AVAILABLE -> 0; case ACTIVE -> 1; case COMPLETED -> 2; default -> 3; }, lines.size() - 1));
            Choice choice;
            // Quests begin on their own, so nothing here is "accepted". A quest under way that its giver has not yet
            // explained gets the telling (and nothing is promised by listening); one that has not begun (the player
            // carries too many, or gave it up) begins by being asked about.
            boolean telling = state == QuestRules.State.ACTIVE && !data.briefed(q.id()) && StoryNpcs.giver(q).equals(id);
            switch (state) {
                case AVAILABLE -> {
                    choice = new Choice(tasks.isEmpty() ? t("help") : t("help_more", com.aetheria.quests.QuestText.titleLine(q)), "q" + i, "quest_start:" + q.id());
                    nodes.put("q" + i, Node.say(line, new Choice(t("got_it"), "root")));
                }
                case ACTIVE -> {
                    if (telling) {
                        choice = new Choice(tasks.isEmpty() ? t("wanted_me") : t("about_quest", com.aetheria.quests.QuestText.titleLine(q)), "q" + i);
                        nodes.put("q" + i, Node.say(lines.get(0), new Choice(t("on_it"), "accepted", "quest_brief:" + q.id()),
                                new Choice(t("what_to_do"), "hint" + i, "quest_brief:" + q.id()), new Choice(t("later"), "declined")));
                        nodes.put("hint" + i, Node.say(com.aetheria.quests.QuestText.descriptionLine(q), new Choice(t("got_it"), "root")));
                        tasks.add(new Task(urgency(state) * 1000 + i, choice));
                        continue;
                    }
                    choice = new Choice(t("regarding", com.aetheria.quests.QuestText.titleLine(q)), "q" + i);
                    nodes.put("q" + i, Node.say(line, new Choice(t("remind_me"), "hint" + i), new Choice(t("back_soon"), "end")));
                    nodes.put("hint" + i, Node.say(com.aetheria.quests.QuestText.descriptionLine(q), new Choice(t("got_it"), "root")));
                }
                case COMPLETED -> {
                    choice = new Choice(t("finished", com.aetheria.quests.QuestText.titleLine(q)), "q" + i);
                    nodes.put("q" + i, Node.say(line, new Choice(t("here_it_is"), "thanks" + i, "quest_claim:" + q.id()), new Choice(t("not_yet"), "root")));
                    nodes.put("thanks" + i, Node.say(lines.get(lines.size() - 1)));
                }
                default -> {
                    choice = new Choice(t("remember", com.aetheria.quests.QuestText.titleLine(q)), "q" + i);
                    nodes.put("q" + i, Node.say(line, new Choice(t("remember_yes"), "root")));
                }
            }
            tasks.add(new Task(urgency(state) * 1000 + i, choice));
        }
        // O que pode ser entregue vem primeiro, depois o que está em andamento, depois o que está sendo oferecido; as lembranças por último.
        tasks.sort(Comparator.comparingInt(Task::order));
        var root = new ArrayList<Choice>();
        if (tasks.size() <= 2) for (var t : tasks) root.add(t.choice());
        else {
            root.add(tasks.get(0).choice());
            root.add(new Choice(t("other_tasks"), "tasks"));
            var rest = new ArrayList<Choice>();
            for (var t : tasks.subList(1, Math.min(tasks.size(), MAX_CHOICES))) rest.add(t.choice());
            rest.add(new Choice(t("back"), "root"));
            nodes.put("tasks", new Node(t("one_at_a_time"), rest));
        }
        root.add(new Choice(t("talk"), "talk"));

        // ---- conversa fiada: quem são, o lugar, boatos, o que veem no jogador, o que já foi dito entre eles
        var talk = new ArrayList<Choice>();
        talk.add(new Choice(t("who"), "about"));
        talk.add(new Choice(t("place"), "place"));
        talk.add(new Choice(t("rumor"), "rumor"));
        if (vocation != null && !vocation.isEmpty()) {
            talk.add(new Choice(t("see_in_me"), "path"));
            String blood = lineageLine(id, lineage);
            if (blood.isEmpty()) nodes.put("path", Node.say(classLine(id, vocation), new Choice(t("got_it"), "talk")));
            else {
                nodes.put("path", Node.say(classLine(id, vocation), new Choice(t("blood"), "blood"), new Choice(t("got_it"), "talk")));
                nodes.put("blood", Node.say(blood, new Choice(t("will_remember"), "talk")));
            }
        }

        // ---- decisões: uma pergunta feita uma vez, num momento marcado; a resposta é guardada e volta na conversa
        var memory = new ArrayList<String>();
        boolean asking = false;
        if (lore.has("decisions")) {
            var list = lore.getAsJsonArray("decisions");
            for (int k = 0; k < list.size(); k++) {
                var d = list.get(k).getAsJsonObject();
                String decision = d.get("id").getAsString();
                if (d.has("after") && !data.isClaimed(d.get("after").getAsString())) continue;
                var options = d.getAsJsonArray("options");
                int made = data.choice(decision);
                if (made == 0) {
                    if (asking) continue; // uma pergunta por vez
                    asking = true;
                    root.add(new Choice(d.get("offer").getAsString(), "ask" + k));
                    var answers = new ArrayList<Choice>();
                    for (int v = 1; v <= options.size(); v++) {
                        var o = options.get(v - 1).getAsJsonObject();
                        String action = "choice:" + decision + ":" + v + (o.has("action") ? "|" + o.get("action").getAsString() : "");
                        answers.add(new Choice(o.get("text").getAsString(), "told" + k + "_" + v, action));
                        nodes.put("told" + k + "_" + v, Node.say(o.get("reply").getAsString()));
                    }
                    nodes.put("ask" + k, new Node(d.get("ask").getAsString(), answers));
                } else if (made <= options.size()) {
                    memory.add(options.get(made - 1).getAsJsonObject().get("echo").getAsString());
                }
            }
        }
        // O que os outros contaram a este personagem sobre as respostas do jogador (no máximo duas, para caber numa página).
        if (lore.has("hears")) {
            int heard = 0;
            for (var el : lore.getAsJsonArray("hears")) {
                var h = el.getAsJsonObject();
                if (heard >= 2 || data.choice(h.get("decision").getAsString()) != h.get("value").getAsInt()) continue;
                memory.add(h.get("line").getAsString()); heard++;
            }
        }
        if (!memory.isEmpty()) {
            talk.add(new Choice(t("what_i_said"), "memory"));
            nodes.put("memory", Node.say(DialogueService.join(memory.toArray(String[]::new)), new Choice(t("thats_it"), "talk")));
        }
        talk.add(new Choice(t("back"), "root"));
        nodes.put("talk", new Node(pick(lore, "greetings", day + 1), talk));

        root.add(new Choice(t("bye"), "bye"));
        nodes.put("root", new Node(pick(lore, "greetings", day), root));
        nodes.put("about", Node.say(lore.get("about").getAsString(), new Choice(t("interesting"), "talk")));
        nodes.put("place", Node.say(lore.get("place").getAsString(), new Choice(t("got_it"), "talk")));
        nodes.put("rumor", Node.say(pick(lore, "rumors", day + rumor), new Choice(t("will_remember"), "talk"), new Choice(t("another"), "rumor2")));
        nodes.put("rumor2", Node.say(pick(lore, "rumors", day + rumor + 1), new Choice(t("thanks"), "talk")));
        nodes.put("accepted", Node.say(lore.get("accept").getAsString()));
        nodes.put("declined", Node.say(lore.get("decline").getAsString()));
        nodes.put("fail", Node.say(t("too_many")));
        nodes.put("bye", Node.say(pick(lore, "farewell", day)));
        var main = quests.isEmpty() ? null : quests.get(Math.floorMod(focus, quests.size()));
        return new DialogueService.Tree(StoryNpcs.NAMES.get(id), lore.get("voice").getAsFloat(), nodes, main == null ? "" : main.id(), main == null ? "DEFAULT" : QuestRules.state(main, data).name());
    }

    /** A line of the conversation's own (an answer, a prompt), as a key the player's client translates. */
    private static String t(String key, String... args) { return DialogueService.line("dialogue.aetheria.story." + key, args); }

    private static String pick(JsonObject lore, String key, long seed) {
        var a = lore.getAsJsonArray(key);
        return a.get((int) Math.floorMod(seed, a.size())).getAsString();
    }

    private StoryLines() {
    }
}
