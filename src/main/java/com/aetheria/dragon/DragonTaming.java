package com.aetheria.dragon;

import com.aetheria.dialogue.DialogueService;
import com.aetheria.dialogue.DialogueService.Choice;
import com.aetheria.dialogue.DialogueService.Node;
import net.minecraft.server.network.ServerPlayerEntity;
import java.util.LinkedHashMap;

/** A escolha depois da luta, na mesma caixa de diálogo de todas as outras conversas. */
public final class DragonTaming {
    private static final String[] PLEAS={
        "O gelo do dragão racha. Ele abaixa a cabeça até a neve e espera, respirando devagar. Nos olhos pálidos não há medo, só cansaço.",
        "As chamas encolhem até virar brasa. O dragão dobra as asas sobre o corpo e encosta o focinho no chão quente.",
        "Os ossos do dragão estalam ao se curvar. Um vento seco passa por entre as costelas, quase como um suspiro.",
        "O dragão afunda metade do corpo no lodo. Da garganta sai um ronco baixo, como quem pede silêncio.",
        "Faíscas morrem nas escamas. O dragão fecha os olhos e o trovão some do céu, como se esperasse a sua palavra.",
        "O dragão deita na água rasa. As guelras se abrem e fecham devagar, e a maré parece parar para ouvir.",
        "Os cristais nas costas do dragão perdem o brilho, um a um. Ele encosta a testa no chão e a gema da fronte pulsa devagar.",
        "A fumaça escorre das asas rasgadas e se desfaz no chão. Os olhos violeta piscam, pela primeira vez sem ameaça.",
        "As folhas das costas do dragão murcham e as flores se fecham. Ele se deita entre as raízes como uma árvore tombada.",
        "Areia escorre das escamas como numa ampulheta. O dragão baixa o capuz e o chocalho da cauda fica em silêncio."};

    public static void open(ServerPlayerEntity p,ElementalDragonEntity d){
        DialogueService.open(p,d,()->{
            var nodes=new LinkedHashMap<String,Node>();
            nodes.put("root",Node.say(PLEAS[d.element()],
                new Choice("Poupar e aceitar como aliado.","spared","dragon:spare"),
                new Choice("Dar o golpe final.","slain","dragon:slay"),
                new Choice("Ainda não sei.","end")));
            nodes.put("spared",Node.say("O dragão ergue a cabeça e encosta o focinho na sua mão. Um laço antigo se fecha: ele agora é seu aliado."));
            nodes.put("slain",Node.say("A última luz deixa os olhos do dragão. O silêncio que fica é pesado."));
            return new DialogueService.Tree(ElementalDragonEntity.NAMES[d.element()],.55F,nodes,"","DEFAULT");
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
