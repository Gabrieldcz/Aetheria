package com.aetheria.character;
import com.aetheria.util.AbilityMath;
import java.util.*;

/** What a talent does, with the exact numbers combat uses. Shared by the tree screen and tests. */
public final class TalentText {
    public static String kind(CharacterCatalog.Talent t){
        return switch(t.kind()){
            case "skill"->t.branch()<0?"Origem":"Habilidade";case "capacity"->"Reserva";case "technique"->"Técnica";case "flow"->"Ritmo";case "mastery"->"Maestria";
            case "power"->"Potência";case "augment"->"Aprimoramento";case "keystone"->"Escolha exclusiva";case "capstone"->"Ápice";
            default->t.general()?"Caminho comum":"Talento";
        };
    }
    /**
     * Lines describing the effect; numbers match TalentSummary, AbilityMath and ClassCombat. Each line is a language key
     * with its arguments (talent.aetheria.text.*, see DialogueService.text); names and descriptions from the catalog go
     * with their own keys and the catalog's Portuguese as fallback.
     */
    public static List<String> effect(CharacterCatalog.Talent t){
        var out=new ArrayList<String>();
        switch(t.kind()){
            case "skill"->{var a=CharacterCatalog.ability(t.skill());if(a!=null){out.add(abilityDescription(a));out.add(l("grants",abilityName(a)));}}
            case "capacity"->{var v=CharacterCatalog.vocation(t.owner());out.add(l(v!=null&&v.mana()>=12?"capacity.mana":"capacity.vigor"));}
            case "technique"->out.add(l("technique"));
            case "flow"->out.add(l("flow"));
            case "power"->out.add(l("power"));
            case "capstone"->{out.add(l("capstone.1"));out.add(l("capstone.2"));}
            case "keystone"->{out.add(keystone(t.skill()));out.add(l("exclusive"));}
            case "augment"->{var a=CharacterCatalog.ability(t.skill());if(a!=null){out.add(l("augments",abilityName(a)));out.add("ui.aetheria.augment."+AbilityMath.augment(a.effect()).name().toLowerCase(Locale.ROOT));}}
            default->out.add(talentDescription(t));
        }
        return out;
    }
    public static String keystone(String type){
        return switch(type){
            case "overload","haste","vamp"->l("keystone."+type);
            case "echo"->l("keystone.echo",String.format(Locale.ROOT,"%.1f",AbilityMath.ECHO_DELAY/20.0),String.valueOf(Math.round(AbilityMath.ECHO_POWER*100)));
            default->"";
        };
    }
    public static String abilityName(CharacterCatalog.Ability a){return com.aetheria.dialogue.DialogueService.lineOr("ability.aetheria."+a.id()+".name",a.name());}
    public static String abilityDescription(CharacterCatalog.Ability a){return com.aetheria.dialogue.DialogueService.lineOr("ability.aetheria."+a.id()+".description",a.description());}
    public static String talentDescription(CharacterCatalog.Talent t){return com.aetheria.dialogue.DialogueService.lineOr("talent.aetheria."+t.id()+".description",t.description());}
    private static String l(String key,String... args){return com.aetheria.dialogue.DialogueService.line("talent.aetheria.text."+key,args);}
    private TalentText(){}
}
