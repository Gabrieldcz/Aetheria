package com.aetheria.character;
import com.aetheria.util.AbilityMath;
import java.util.*;

/** Redação em pt-BR do que um talento faz, com os números exatos que o combate usa. Compartilhado pela tela da árvore e pelos testes. */
public final class TalentText {
    public static String kind(CharacterCatalog.Talent t){
        return switch(t.kind()){
            case "skill"->t.branch()<0?"Origem":"Habilidade";case "capacity"->"Reserva";case "technique"->"Técnica";case "flow"->"Ritmo";case "mastery"->"Maestria";
            case "power"->"Potência";case "augment"->"Aprimoramento";case "keystone"->"Escolha exclusiva";case "capstone"->"Ápice";
            default->t.general()?"Caminho comum":"Talento";
        };
    }
    /** Linhas que descrevem o efeito; os números batem com TalentSummary, AbilityMath e ClassCombat. */
    public static List<String> effect(CharacterCatalog.Talent t){
        var out=new ArrayList<String>();
        switch(t.kind()){
            case "skill"->{var a=CharacterCatalog.ability(t.skill());if(a!=null){out.add(a.description());out.add("Concede a habilidade ativa "+a.name()+".");}}
            case "capacity"->{var v=CharacterCatalog.vocation(t.owner());out.add("+8 de "+(v!=null&&v.mana()>=12?"mana":"vigor")+" máximo.");}
            case "technique"->out.add("+15% de alcance e +15% de duração de controle nas habilidades deste caminho.");
            case "flow"->out.add("-10% de custo e -8% de recarga nas habilidades deste caminho.");
            case "power"->out.add("+8% de dano nas habilidades deste caminho.");
            case "mastery"->out.add(t.description());
            case "capstone"->{out.add("+10% de poder nas habilidades deste caminho.");out.add("Usar uma delas reduz em 2 s a recarga da outra.");}
            case "keystone"->{out.add(keystone(t.skill()));out.add("Só uma das duas escolhas do caminho pode ser aprendida.");}
            case "augment"->{var a=CharacterCatalog.ability(t.skill());if(a!=null){out.add("Aprimora "+a.name()+":");out.add(AbilityMath.augment(a.effect()).text);}}
            default->out.add(t.description());
        }
        return out;
    }
    public static String keystone(String type){
        return switch(type){
            case "overload"->"Sobrecarga: +25% de poder e +15% de custo.";
            case "echo"->"Eco: habilidades de dano repetem o efeito após "+String.format(Locale.ROOT,"%.1f",AbilityMath.ECHO_DELAY/20.0).replace('.',',')+" s com "+Math.round(AbilityMath.ECHO_POWER*100)+"% do poder.";
            case "haste"->"Fluxo: -20% de recarga e -10% de poder.";
            case "vamp"->"Sede: cura 12% do dano causado (até 3 por acerto).";
            default->"";
        };
    }
    private TalentText(){}
}
