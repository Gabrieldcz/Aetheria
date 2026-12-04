package com.aetheria.dialogue;

import com.aetheria.entity.StoryNpcEntity;
import com.aetheria.quests.*;
import net.minecraft.server.network.ServerPlayerEntity;
import java.util.*;

/**
 * Conversations with the nine story characters: a greeting that changes from day to day, their quests (offer,
 * reminder, hand-in, memory), small talk about themselves, their city and rumours that point at the world's secrets,
 * what they make of the player's class and lineage, and the questions they ask at marked moments of the campaign,
 * whose answers are kept for good. The tree itself is built by {@link StoryLines} from plain facts; this class only
 * gathers those facts from the server. Text lives in data/aetheria/dialogue/story_npcs.json.
 */
public final class StoryTalk {
    /** The quests this character offers or receives, in the order the old pager used (quest node "q<i>"). */
    public static List<QuestDefinition> quests(ServerPlayerEntity p,String identity){
        var data=QuestDataAttachment.get(p);
        return Quests.dataDefinitions().stream()
            .filter(q->StoryNpcs.giver(q).equals(identity)||data.isActive(q.id())&&StoryNpcs.recipient(q).equals(identity))
            .filter(q->QuestRules.state(q,data)!=QuestRules.State.LOCKED).toList();
    }

    public static DialogueService.Tree tree(ServerPlayerEntity p,StoryNpcEntity npc){return tree(p,npc,0);}

    /** {@code focus} picks which quest the conversation reports as its main one (the quest page being shown). */
    public static DialogueService.Tree tree(ServerPlayerEntity p,StoryNpcEntity npc,int focus){
        var profile=com.aetheria.character.CharacterService.get(p);
        long day=p.getServerWorld().getTimeOfDay()/24000L;
        return StoryLines.build(npc.identity(),QuestDataAttachment.get(p),quests(p,npc.identity()),profile.chosen()?profile.vocation():"",profile.chosen()?profile.lineage():"",day,p.getRandom().nextInt(3),focus);
    }

    private StoryTalk(){}
}
