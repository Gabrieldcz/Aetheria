package com.aetheria.dialogue;

import com.aetheria.entity.StoryNpcEntity;
import com.aetheria.quests.*;
import net.minecraft.server.network.ServerPlayerEntity;
import java.util.*;

/**
 * Conversas com os nove personagens da história: uma saudação que muda de um dia para outro, suas missões (oferta,
 * lembrete, entrega, lembrança), conversa fiada sobre eles mesmos, sua cidade e boatos que apontam para os segredos do mundo,
 * o que acham da classe e da linhagem do jogador, e as perguntas que fazem em momentos marcados da campanha,
 * cujas respostas ficam guardadas para sempre. A árvore em si é montada por {@link StoryLines} a partir de fatos simples; esta classe só
 * reúne esses fatos no servidor. O texto fica em data/aetheria/dialogue/story_npcs.json.
 */
public final class StoryTalk {
    /** As missões que este personagem oferece ou recebe, na ordem que o paginador antigo usava (nó de missão "q<i>"). */
    public static List<QuestDefinition> quests(ServerPlayerEntity p,String identity){
        var data=QuestDataAttachment.get(p);
        return Quests.dataDefinitions().stream()
            .filter(q->StoryNpcs.giver(q).equals(identity)||data.isActive(q.id())&&StoryNpcs.recipient(q).equals(identity))
            .filter(q->QuestRules.state(q,data)!=QuestRules.State.LOCKED).toList();
    }

    public static DialogueService.Tree tree(ServerPlayerEntity p,StoryNpcEntity npc){return tree(p,npc,0);}

    /** {@code focus} escolhe qual missão a conversa informa como a principal (a página de missão que está sendo mostrada). */
    public static DialogueService.Tree tree(ServerPlayerEntity p,StoryNpcEntity npc,int focus){
        var profile=com.aetheria.character.CharacterService.get(p);
        long day=p.getServerWorld().getTimeOfDay()/24000L;
        return StoryLines.build(npc.identity(),QuestDataAttachment.get(p),quests(p,npc.identity()),profile.chosen()?profile.vocation():"",profile.chosen()?profile.lineage():"",day,p.getRandom().nextInt(3),focus);
    }

    private StoryTalk(){}
}
