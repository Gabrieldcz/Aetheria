package com.aetheria.dragon;

import com.aetheria.dialogue.DialogueService;
import com.aetheria.dialogue.DialogueService.Choice;
import com.aetheria.dialogue.DialogueService.Node;
import net.minecraft.server.network.ServerPlayerEntity;
import java.util.LinkedHashMap;

/** A escolha depois da luta, na mesma caixa de diálogo de todas as outras conversas. */
public final class DragonTaming {
    // Every line is a key (dialogue.aetheria.dragon.*): the reader's client picks the language.
    private static String l(String key){return DialogueService.line("dialogue.aetheria.dragon."+key);}

    public static void open(ServerPlayerEntity p,ElementalDragonEntity d){
        DialogueService.open(p,d,()->{
            var nodes=new LinkedHashMap<String,Node>();
            nodes.put("root",Node.say(l("plea."+d.element()),
                new Choice(l("spare"),"spared","dragon:spare"),
                new Choice(l("slay"),"slain","dragon:slay"),
                new Choice(l("undecided"),"end")));
            nodes.put("spared",Node.say(l("spared")));
            nodes.put("slain",Node.say(l("slain")));
            return new DialogueService.Tree("entity.aetheria.dragon_"+d.elementId(),.55F,nodes,"","DEFAULT");
        },"root");
    }

    /** Chamado pelo DialogueService para dragon:spare / dragon:slay. */
    public static boolean act(ServerPlayerEntity p,net.minecraft.entity.Entity speaker,String what){
        if(!(speaker instanceof ElementalDragonEntity d)||!d.subdued())return false;
        if(what.equals("spare"))d.spare(p);else d.slay(p);
        return true;
    }
    private DragonTaming(){}
}
