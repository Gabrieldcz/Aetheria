package com.aetheria.quests;

import com.aetheria.Aetheria;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.resource.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resource.*;
import net.minecraft.util.Identifier;
import java.util.*;

public final class QuestLoader implements SimpleSynchronousResourceReloadListener {
    @Override public Identifier getFabricId() { return Identifier.of("aetheria", "quests"); }
    @Override public void reload(ResourceManager manager) {
        var definitions = new ArrayList<QuestDefinition>();
        try {
            var resources = new TreeMap<>(manager.findResources("quests", id -> id.getNamespace().equals("aetheria") && id.getPath().endsWith(".json")));
            for (var entry : resources.entrySet()) {
                try (var reader = entry.getValue().getReader()) {
                    var q = QuestJson.parse(JsonParser.parseReader(reader).getAsJsonObject());
                    if (!entry.getKey().getPath().equals("quests/" + q.id() + ".json")) throw new IllegalArgumentException("Arquivo deve corresponder ao id");
                    for (var reward : q.items()) if (!net.minecraft.registry.Registries.ITEM.containsId(Identifier.of(reward.item()))) throw new IllegalArgumentException("Item de recompensa inexistente: " + reward.item());
                    for (var step : q.objectives()) {
                        if ((step.type() == QuestObjectiveType.COLLECT_ITEM || step.type() == QuestObjectiveType.DELIVER_ITEM) && !net.minecraft.registry.Registries.ITEM.containsId(Identifier.of(step.target()))) throw new IllegalArgumentException("Item alvo inexistente: " + step.target());
                        if ((step.type() == QuestObjectiveType.KILL_MOB || step.type() == QuestObjectiveType.DEFEAT_BOSS) && !net.minecraft.registry.Registries.ENTITY_TYPE.containsId(Identifier.of(step.target()))) throw new IllegalArgumentException("Entidade alvo inexistente: " + step.target());
                        if (step.type() == QuestObjectiveType.CRAFT_ITEM && !net.minecraft.registry.Registries.ITEM.containsId(Identifier.of(step.target()))) throw new IllegalArgumentException("Item a fabricar inexistente: " + step.target());
                        if (step.type() == QuestObjectiveType.DEFEND_POINT && !net.minecraft.registry.Registries.ENTITY_TYPE.containsId(Identifier.of(step.npc()))) throw new IllegalArgumentException("Guardião inexistente: " + step.npc());
                        if (step.type() == QuestObjectiveType.USE_ABILITY && step.target().startsWith("ability:") && com.aetheria.character.CharacterCatalog.ability(step.target().substring(8)) == null) throw new IllegalArgumentException("Habilidade inexistente: " + step.target());
                        if (step.type() == QuestObjectiveType.USE_ABILITY && step.target().startsWith("class:") && com.aetheria.character.CharacterCatalog.vocation(step.target().substring(6)) == null) throw new IllegalArgumentException("Classe inexistente: " + step.target());
                    }
                    definitions.add(q);
                }
            }
            Quests.replaceData(definitions);
            Aetheria.LOGGER.info("[Aetheria] Catálogo: {} missões JSON + 25 legadas", definitions.size());
        } catch (Exception error) {
            // Keep the previous complete catalog; do not activate half a dependency graph.
            throw new IllegalArgumentException("Catálogo de missões inválido; anterior preservado", error);
        }
    }
    public static void init() {
        ResourceManagerHelper.get(ResourceType.SERVER_DATA).registerReloadListener(new QuestLoader());
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, manager, success) -> {
            if (success) for (var player : server.getPlayerManager().getPlayerList()) QuestService.syncToClient(player);
        });
    }
}
