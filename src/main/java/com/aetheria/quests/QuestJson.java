package com.aetheria.quests;

import com.google.gson.*;
import java.util.*;

/** Contrato de dados estrito e limitado, compartilhado pelo reload do servidor e pela sincronização do catálogo. */
public final class QuestJson {
    private static final Gson GSON = new Gson();
    public static QuestDefinition parse(JsonObject json) {
        String id = string(json, "id", 96);
        if (!id.matches("[a-z0-9_]+")) throw new IllegalArgumentException("ID inválido: " + id);
        String title = string(json, "title", 100), description = string(json, "description", 320);
        var prerequisites = strings(json.getAsJsonArray("prerequisites"), 32, 96);
        var steps = new ArrayList<QuestObjective>();
        var array = json.getAsJsonArray("steps");
        if (array == null || array.isEmpty() || array.size() > 8) throw new IllegalArgumentException("De 1 a 8 passos obrigatórios");
        for (var element : array) {
            var step = element.getAsJsonObject();
            var type = QuestObjectiveType.valueOf(string(step, "type", 32));
            String target = string(step, "target", 160);
            int count = step.get("count").getAsInt();
            String npc = step.has("npc") ? string(step, "npc", 96) : "";
            if (type == QuestObjectiveType.REACH_LOCATION || type == QuestObjectiveType.INTERACT_RITUAL || type == QuestObjectiveType.DEFEND_POINT) {
                var parts = target.split(";");
                if (parts.length != 5 || !resourceId(parts[0])) throw new IllegalArgumentException("Local: dimensão;x;y;z;raio");
                for (int i = 1; i < 5; i++) if (!Double.isFinite(Double.parseDouble(parts[i]))) throw new IllegalArgumentException("Local não finito");
                if (Double.parseDouble(parts[4]) <= 0 || Double.parseDouble(parts[4]) > 256) throw new IllegalArgumentException("Raio inválido");
            } else if (type == QuestObjectiveType.USE_ABILITY) {
                if (!QuestProgressRules.validAbilityTarget(target)) throw new IllegalArgumentException("Habilidade: any, element:<elemento>, class:<id>, ability:<id> ou effect:<nome>");
            } else if (type == QuestObjectiveType.TRIGGER_COMBO) {
                if (!QuestProgressRules.validComboTarget(target)) throw new IllegalArgumentException("Reação: any ou kind:<tipo>");
            } else if (type != QuestObjectiveType.REACH_LEVEL && type != QuestObjectiveType.CLEAR_TRIAL
                    && !(type == QuestObjectiveType.TALK_NPC && target.matches("[a-z0-9_]+"))
                    && !resourceId(target.startsWith("#") ? target.substring(1) : target)) throw new IllegalArgumentException("Alvo inválido: " + target);
            if (type == QuestObjectiveType.DELIVER_ITEM && npc.isBlank()) throw new IllegalArgumentException("Entrega exige npc");
            if (type == QuestObjectiveType.DEFEND_POINT && (!resourceId(npc) || count > 5)) throw new IllegalArgumentException("Defesa exige npc (tipo do guardião) e de 1 a 5 ondas");
            if (type == QuestObjectiveType.OBSERVE_CREATURE && !target.startsWith("#") && count != 1) throw new IllegalArgumentException("Uma página exata do diário conta uma vez");
            if (type == QuestObjectiveType.INTERACT_RITUAL && count > 5) throw new IllegalArgumentException("De 1 a 5 ritos");
            steps.add(new QuestObjective(type, target, count, npc, string(step, "text", 120)));
        }
        var rewards = json.getAsJsonObject("rewards");
        int xp = rewards.get("experience").getAsInt(), points = rewards.get("points").getAsInt();
        if (xp < 0 || xp > 100000) throw new IllegalArgumentException("XP inválido");
        var items = new ArrayList<QuestDefinition.ItemReward>();
        var itemArray = rewards.getAsJsonArray("items");
        if (itemArray == null || itemArray.size() > 16) throw new IllegalArgumentException("Lista de recompensas inválida");
        for (var element : itemArray) {
            var item = element.getAsJsonObject();
            items.add(new QuestDefinition.ItemReward(string(item, "item", 128), item.get("count").getAsInt()));
        }
        var dialogue = json.get("dialogue").isJsonObject()
                ? java.util.List.of(string(json.getAsJsonObject("dialogue"),"available",240),string(json.getAsJsonObject("dialogue"),"active",240),string(json.getAsJsonObject("dialogue"),"completed",240),string(json.getAsJsonObject("dialogue"),"claimed",240))
                : strings(json.getAsJsonArray("dialogue"), 12, 240);
        if(json.has("npc")&&!java.util.Set.of("iara","nilo","brasa","salvia","elian","vespera","mael","orun","persefone","minecraft:villager","aetheria:traveler").contains(string(json,"npc",32)))throw new IllegalArgumentException("NPC desconhecido");
        if (dialogue.isEmpty()) throw new IllegalArgumentException("Diálogo obrigatório");
        var first = items.isEmpty() ? new QuestDefinition.ItemReward("minecraft:book", 1) : items.getFirst();
        return new QuestDefinition(id, "story", json.has("tier") ? json.get("tier").getAsInt() : 0,
                prerequisites, steps, xp, first.item(), items.isEmpty() ? 0 : first.count(), title, description, points, items, dialogue, true, json.has("npc") ? string(json,"npc",32) : "");
    }
    private static boolean resourceId(String value) { return value.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"); }
    private static String string(JsonObject json, String key, int max) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive() || !json.getAsJsonPrimitive(key).isString())
            throw new IllegalArgumentException("Texto obrigatório: " + key);
        var text = json.get(key).getAsString();
        if (text.isBlank() || text.length() > max) throw new IllegalArgumentException("Texto inválido: " + key);
        return text;
    }
    private static List<String> strings(JsonArray array, int maxCount, int maxLength) {
        if (array == null || array.size() > maxCount) throw new IllegalArgumentException("Lista obrigatória ou extensa demais");
        var result = new ArrayList<String>();
        for (var element : array) {
            String value = element.getAsString();
            if (value.isBlank() || value.length() > maxLength || result.contains(value)) throw new IllegalArgumentException("Texto repetido/inválido");
            result.add(value);
        }
        return List.copyOf(result);
    }
    public static String encode(Collection<QuestDefinition> definitions) {
        var array = new JsonArray();
        for (var q : definitions) {
            var json = new JsonObject();
            json.addProperty("id", q.id()); json.addProperty("title", q.title()); json.addProperty("description", q.description());
            if(!q.npc().isEmpty())json.addProperty("npc",q.npc());
            json.addProperty("tier", q.tier()); json.add("prerequisites", GSON.toJsonTree(q.prerequisites()));
            var steps = new JsonArray();
            for (var o : q.objectives()) {
                var step = new JsonObject(); step.addProperty("type", o.type().name()); step.addProperty("target", o.target());
                step.addProperty("count", o.count()); step.addProperty("text", o.label());
                if (!o.npc().isEmpty()) step.addProperty("npc", o.npc()); steps.add(step);
            }
            json.add("steps", steps); var rewards = new JsonObject();
            rewards.addProperty("experience", q.rewardXp()); rewards.addProperty("points", q.rewardPoints());
            rewards.add("items", GSON.toJsonTree(q.items())); json.add("rewards", rewards);
            json.add("dialogue", GSON.toJsonTree(q.dialogue())); array.add(json);
        }
        return GSON.toJson(array);
    }
    public static List<QuestDefinition> decode(String json) {
        var array = JsonParser.parseString(json).getAsJsonArray();
        if (array.size() > 128) throw new IllegalArgumentException("Catálogo excede 128 missões de dados");
        return array.asList().stream().map(e -> parse(e.getAsJsonObject())).toList();
    }
    private QuestJson() {}
}
