package com.aetheria.client;

import com.aetheria.network.QuestSyncPayload;

import java.util.List;
import java.util.Map;

/** Estado de missoes recebido do servidor. Cache de exibicao. */
public final class ClientQuests {
    private static Map<String,com.aetheria.quests.StoryLocations.Anchor> locations=Map.of();
    public static Map<String,com.aetheria.quests.StoryLocations.Anchor> locations(){return locations;}
    public static void locations(String json){
        var type=new com.google.gson.reflect.TypeToken<Map<String,com.aetheria.quests.StoryLocations.Anchor>>(){}.getType();
        locations=Map.copyOf(new com.google.gson.Gson().fromJson(json,type));
    }

    private static volatile QuestSyncPayload latest =
            new QuestSyncPayload(1, List.of(), List.of(), Map.of());

    public static void update(QuestSyncPayload payload) {
        latest = payload;
    }

    public static QuestSyncPayload get() {
        return latest;
    }

    private ClientQuests() {
    }
}
