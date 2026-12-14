package com.aetheria.client;

import com.aetheria.character.CharacterCatalog;
import com.aetheria.client.ui.*;
import com.aetheria.util.AbilityMath;
import net.fabricmc.api.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import java.util.*;

/** Mostra as fórmulas atuais do personagem, com os limites de dano condicional bem identificados. */
@Environment(EnvType.CLIENT)
public final class AbilityDetailsScreen extends AetheriaScreen {
    private final ClassTreeScreen parent;
    private final CharacterCatalog.Ability ability;
    private boolean conditions;
    /** 0 os números, 1 o que um golpe deixa no alvo, 2 os combos elementais (uma página só deles: não cabem mais junto do resto). */
    private int page;
    public AbilityDetailsScreen(ClassTreeScreen parent, CharacterCatalog.Ability ability) {
        super("screen.aetheria.ability_details",0);this.parent=parent;this.ability=ability;
    }
    /** Abre na página dos combos elementais. */
    public AbilityDetailsScreen combos() { page = 2; return this; }
    private boolean talent(String kind) {
        return ability.branch()>=0 && ClientTree.get().unlocked().stream().map(CharacterCatalog::talent)
                .filter(Objects::nonNull).anyMatch(t -> t.owner().equals(ability.owner()) && t.branch()==ability.branch() && t.kind().equals(kind));
    }
    @Override protected void renderPage(DrawContext c,int mx,int my,float delta) {
        var vocation=CharacterCatalog.vocation(ability.owner());var stats=ClientStats.get();
        int stat=switch(vocation.affinity()){case "strength"->stats.strength();case "vitality"->stats.vitality();case "dexterity"->stats.dexterity();default->stats.arcane();};
        String attribute=Text.translatable("stat.aetheria."+vocation.affinity()).getString();
        boolean flow=talent("flow"),technique=talent("technique");int color=0xff000000|vocation.color();
        UiKit.card(c,18,55,564,263,color);
        UiKit.text(c,textRenderer,CharLang.name(ability),32,68,color);
        UiKit.text(c,textRenderer,CharLang.name(vocation)+" · "+Text.translatable("ui.aetheria.ability_single_rank").getString(),32,83,UiKit.TEXT_MUTED);
        if(page==2){
            // Todas as reações que esta habilidade pode disparar, por inteiro: o estado que ela deixa e o que faz com cada estado que encontra.
            var style=com.aetheria.util.CastMotion.style(ability.effect());boolean melee=style==com.aetheria.util.CastMotion.Style.SLASH||style==com.aetheria.util.CastMotion.Style.HEAVY||style==com.aetheria.util.CastMotion.Style.MARTIAL;
            var lines=com.aetheria.util.ComboRules.describe(ability.effect(),melee);var own=com.aetheria.util.ComboRules.applies(ability.effect());
            UiKit.text(c,textRenderer,Text.translatable("ui.aetheria.combo_details").getString(),32,104,UiKit.TEXT_GOLD);
            if(own!=null){int gx=36+textRenderer.getWidth(Text.translatable("ui.aetheria.combo_details"));StateGlyphs.emblem(c,gx+5,107.5F,1,own);}
            int y=122;var m=c.getMatrices();
            if(lines.isEmpty())UiKit.wrapped(c,textRenderer,Text.translatable("ui.aetheria.combo_none"),32,y,532,UiKit.TEXT_MUTED);
            for(int i=0;i<lines.size();i++)for(var l:textRenderer.wrapLines(com.aetheria.dialogue.DialogueService.text(lines.get(i)),590)){if(y>262)break;m.push();m.translate(32,y,0);m.scale(.9F,.9F,1);c.drawText(textRenderer,l,0,0,i==0&&own!=null?0xFF000000|own.color:UiKit.TEXT,false);m.pop();y+=10;}
            m.push();m.translate(32,270,0);m.scale(.9F,.9F,1);c.drawText(textRenderer,Text.translatable("ui.aetheria.ability_augment",Text.translatable(AbilityMath.augmentKey(ability.effect()))),0,0,UiKit.TEXT_GOLD,false);m.pop();
            footer(c,mx,my);return;
        }
        if(page==1){
            var impact=AbilityMath.impactStatus(ability.effect());
            UiKit.wrapped(c,textRenderer,Text.translatable("ui.aetheria.impact_scope"),32,106,532,UiKit.TEXT_MUTED);
            if(impact!=null){
                UiKit.text(c,textRenderer,Text.translatable("effect.minecraft."+impact.kind()).getString(),32,150,color);
                UiKit.wrapped(c,textRenderer,Text.translatable("ui.aetheria.impact_normal",seconds(AbilityMath.statusTicks(impact.ticks(),technique,false)),impact.amplifier()+1),32,172,532,UiKit.TEXT);
                UiKit.wrapped(c,textRenderer,Text.translatable("ui.aetheria.impact_technique",seconds(AbilityMath.statusTicks(impact.ticks(),false,false)),seconds(AbilityMath.statusTicks(impact.ticks(),true,false))),32,196,532,UiKit.TEXT_GOLD);
                UiKit.wrapped(c,textRenderer,Text.translatable("ui.aetheria.impact_boss",AbilityMath.BOSS_HEALTH_THRESHOLD,seconds(AbilityMath.statusTicks(impact.ticks(),technique,true)),AbilityMath.statusAmplifier(impact.amplifier(),true)+1),32,220,532,UiKit.TEXT);
                UiKit.wrapped(c,textRenderer,Text.translatable("ui.aetheria.impact_chance"),32,248,532,UiKit.TEXT_MUTED);
            }else UiKit.wrapped(c,textRenderer,Text.translatable("ui.aetheria.impact_other"),32,155,532,UiKit.TEXT);
            // Os combos elementais têm uma página própria (o botão do meio): aqui, só onde encontrá-los.
            UiKit.text(c,textRenderer,Text.translatable("ui.aetheria.combo_hint").getString(),32,impact!=null?270:190,UiKit.TEXT_GREEN);
            footer(c,mx,my);return;
        }
        if(conditions){
            var node=vocation.nodes().stream().filter(t->ability.id().equals(t.skill())).findFirst().orElse(null);
            metric(c,32,108,"ui.aetheria.ability_windup",seconds(AbilityMath.windupTicks(ability.effect()))+" s");
            metric(c,310,108,"ui.aetheria.ability_recovery",seconds(AbilityMath.recoveryTicks(ability.effect()))+" s");
            UiKit.wrapped(c,textRenderer,Text.translatable("ui.aetheria.ability_cast_conditions"),32,139,532,UiKit.TEXT);
            if(node!=null){
                UiKit.wrapped(c,textRenderer,Text.translatable("ui.aetheria.ability_unlock_conditions",CharLang.name(vocation),node.level(),node.cost()),32,183,532,UiKit.TEXT_GOLD);
                String required=node.requires().stream().map(CharacterCatalog::talent).filter(Objects::nonNull).map(CharLang::name).collect(java.util.stream.Collectors.joining(", "));
                if(!required.isBlank())UiKit.wrapped(c,textRenderer,Text.translatable("ui.aetheria.ability_requires",required),32,211,532,UiKit.TEXT_MUTED);
            }
            UiKit.wrapped(c,textRenderer,Text.translatable("ui.aetheria.ability_timing_note"),32,245,532,UiKit.TEXT_MUTED);
            footer(c,mx,my);return;
        }
        // Everything stacks under the description, which runs from one line to five (the initiate of the geomancer):
        // the numbers, the note on what they mean and the branch preview each start where the one above ended.
        int y=103;
        for(var line:textRenderer.wrapLines(Text.literal(CharLang.description(ability)),532)){c.drawText(textRenderer,line,32,y,UiKit.TEXT,false);y+=11;}
        y+=7;
        String resource=Text.translatable(ability.mana()?"hud.aetheria.mana":"hud.aetheria.vigor").getString();
        metric(c,32,y,"ui.aetheria.ability_cost",number(AbilityMath.cost(ability.cost(),flow))+" "+resource);
        metric(c,310,y,"ui.aetheria.ability_cooldown",seconds(AbilityMath.cooldown(ability.cooldown(),flow))+" s");
        // F2: an area held to a fixed radius shows that radius, and says it is the area's limit.
        boolean capped=AbilityMath.areaCap(ability.effect())>0&&AbilityMath.range(ability.range(),true)>AbilityMath.areaCap(ability.effect());
        boolean ranged=AbilityMath.usesRange(ability.effect());
        metric(c,32,y+18,"ui.aetheria.ability_range",!ranged?Text.translatable("ui.aetheria.ability_range_fixed").getString():number(AbilityMath.reach(ability.effect(),ability.range(),technique))+" m"+(capped?" ("+Text.translatable("ui.aetheria.ability_range_capped").getString()+")":""));
        // F2: an ability that never reads its power (the shouts) shows none, instead of a number with no use.
        boolean powered=AbilityMath.usesPower(ability.effect());
        // F2: a heal that stops at 7 says so, and its preview stops there too, instead of promising growth that is lost.
        float healCap=AbilityMath.healCap(ability.effect());String capNote=healCap>0?" ("+Text.translatable("ui.aetheria.ability_heal_cap",number(healCap)).getString()+")":"";
        metric(c,310,y+18,"ui.aetheria.ability_power",powered?number(AbilityMath.usedPower(ability.effect(),ability.power(),stat))+capNote:Text.translatable("ui.aetheria.ability_no_power").getString());
        metric(c,32,y+36,"ui.aetheria.ability_attribute",attribute+" "+stat);
        metric(c,310,y+36,"ui.aetheria.ability_scaling",powered?number(AbilityMath.usedPower(ability.effect(),ability.power(),stat))+" → "+number(AbilityMath.usedPower(ability.effect(),ability.power(),stat+1))+" (+1)":"—");
        y+=56;
        UiKit.divider(c,32,y,532);
        y=small(c,Text.translatable("ui.aetheria.ability_damage_note"),y+7,UiKit.TEXT_MUTED)+4;
        // F2: vigor blows are physical (armour softens them), mana spells magic (armour does not): the screen says which.
        if(powered&&com.aetheria.util.CastMotion.style(ability.effect())!=com.aetheria.util.CastMotion.Style.RESTORE)y=small(c,Text.translatable(ability.mana()?"ui.aetheria.ability_damage_magic":"ui.aetheria.ability_damage_physical"),y,UiKit.TEXT_MUTED)+4;
        if(ability.branch()>=0){
            String preview=Text.translatable("ui.aetheria.ability_branch_preview").getString()+" ";
            preview+=Text.translatable("ui.aetheria.ability_cost").getString()+" "+number(AbilityMath.cost(ability.cost(),flow))+" → "+number(AbilityMath.cost(ability.cost(),true));
            if(ranged)preview+=" · "+Text.translatable("ui.aetheria.ability_range").getString()+" "+number(AbilityMath.reach(ability.effect(),ability.range(),technique))+" → "+number(AbilityMath.reach(ability.effect(),ability.range(),true))+" m";
            small(c,Text.literal(preview),y,UiKit.TEXT_GOLD);
        }
        footer(c,mx,my);
    }
    private void footer(DrawContext c,int mx,int my){
        UiKit.button(c,32,288,188,20,Text.translatable((conditions||page>0)?"ui.aetheria.ability_values":"ui.aetheria.ability_conditions"),UiKit.inside(mx,my,32,288,188,20),true);
        // O botão do meio mostra o nome da página para onde leva: impacto, depois combos, depois de volta ao impacto.
        UiKit.button(c,230,288,175,20,Text.translatable(page==1?"ui.aetheria.combo_details":"ui.aetheria.impact_details"),UiKit.inside(mx,my,230,288,175,20),true);
        UiKit.button(c,418,288,150,20,Text.translatable("gui.back"),UiKit.inside(mx,my,418,288,150,20),true);
    }
    private void metric(DrawContext c,int x,int y,String key,String value){
        UiKit.text(c,textRenderer,Text.translatable(key).getString(),x,y,UiKit.TEXT_MUTED);
        UiKit.text(c,textRenderer,value,x+109,y,UiKit.TEXT);
    }
    /** Text at 85%, wrapped to the card; returns the line under the last one. */
    private int small(DrawContext c,Text text,int y,int color){
        var m=c.getMatrices();
        for(var line:textRenderer.wrapLines(text,Math.round(532/.85F))){m.push();m.translate(32,y,0);m.scale(.85F,.85F,1);c.drawText(textRenderer,line,0,0,color,false);m.pop();y+=10;}
        return y;
    }
    private static String number(double n){return UiKit.decimal(n,1);}
    private static String seconds(int ticks){return UiKit.decimal(ticks/20.0,2);}
    @Override protected boolean clickPage(double x,double y,int button){if(button==0&&UiKit.inside(x,y,230,288,175,20)){page=page==1?2:1;return true;}if(button==0&&UiKit.inside(x,y,32,288,188,20)){if(page>0){page=0;conditions=false;}else conditions=!conditions;return true;}if(button==0&&UiKit.inside(x,y,418,288,150,20)){close();return true;}return false;}
    @Override public void close(){if(client!=null)client.setScreen(parent);}
}
