package com.aetheria.util;

import com.aetheria.registry.ModSounds;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Front F2 (all the spells): the twelve reactions each with a sound and a colour of their own and a rest when they
 * consume nothing, the thrown flask landing where it was aimed, the weight of each blow (hit-stop) and the rule that a
 * blow is heard where it lands, never at the caster before it lands.
 */
class SpellFeelTest {
    @Test void twelveReactionsHaveTwelveSoundsAndTwelveColours(){
        var sounds=new HashSet<String>();var colours=new HashSet<Integer>();
        for(var k:ComboRules.Kind.values()){
            assertTrue(ModSounds.NAMES.contains(ComboRules.sound(k)),"no such sound for "+k+": "+ComboRules.sound(k));
            assertTrue(sounds.add(ComboRules.sound(k)),"two reactions share a sound: "+k);
            assertTrue(colours.add(ComboRules.numberColor(k)),"two reactions share a colour: "+k);
            float pitch=ComboRules.pitch(k);assertTrue(pitch>=.5F&&pitch<=2F,k.name());
            // the number is read against the sky and the ground alike: never darker than a mid grey
            int c=ComboRules.numberColor(k),lum=((c>>16&255)*299+(c>>8&255)*587+(c&255)*114)/1000;
            assertTrue(lum>=110,"the number of "+k+" is too dark to read: "+Integer.toHexString(c));
        }
        assertEquals(ComboRules.Kind.values().length,sounds.size());
    }

    @Test void aReactionThatConsumesNothingRestsASecondOnItsTarget(){
        var arc=new ComboRules.Reaction("Arco",1.2F,EnumSet.noneOf(ComboRules.State.class),true,0,ComboRules.Kind.ARC);
        var shatter=new ComboRules.Reaction("Estilhaço",1.5F,EnumSet.of(ComboRules.State.CHILL),true,0,ComboRules.Kind.SHATTER);
        long at=1000;
        assertTrue(ComboRules.rests(arc,at,at+1),"a field pulsing every five ticks would set the arc off every pulse");
        assertTrue(ComboRules.rests(arc,at,at+ComboRules.REACTION_REST-1));
        assertFalse(ComboRules.rests(arc,at,at+ComboRules.REACTION_REST));
        // one that spends a state cannot repeat by itself, so it never rests
        assertFalse(ComboRules.rests(shatter,at,at+1));
        assertFalse(ComboRules.rests(null,at,at+1));
    }

    @Test void aThrownFlaskLandsWhereItWasAimed(){
        // the server moves a flask by its velocity, then pulls the velocity down by the gravity (ClassCombat.tickShots)
        for(double[] to:List.of(new double[]{3,0,0},new double[]{0,-2,9},new double[]{12,1.5,-7},new double[]{-18,-4,2},new double[]{1,0,1})){
            double[] v=AimMath.lob(to[0],to[1],to[2],AbilityMath.FLASK_GRAVITY);int t=(int)v[3];
            double x=0,y=0,z=0,vy=v[1];
            for(int i=0;i<t;i++){x+=v[0];y+=vy;z+=v[2];vy-=AbilityMath.FLASK_GRAVITY;}
            assertEquals(to[0],x,1e-6);assertEquals(to[1],y,1e-6);assertEquals(to[2],z,1e-6);
            assertTrue(t>=6&&t<=40,"flight of "+t+" ticks");
        }
        // farther means longer in the air, never a flatter, faster throw
        assertTrue(AimMath.lob(20,0,0,AbilityMath.FLASK_GRAVITY)[3]>AimMath.lob(8,0,0,AbilityMath.FLASK_GRAVITY)[3]);
    }

    /** Every effect of the 147 abilities (aetheria_classes.json), the same list AbilitySoundResourceTest pins. */
    private static final List<String> EFFECTS=List.of("strike","sweep","smite","execute","smash","fury","rally","aspect","arrow","pierce","volley",
        "bolt","firebolt","frostbolt","poisonbolt","holybolt","drainbolt","thornbolt","sparkbolt","chain","mark","curse","drain",
        "meteor","nova","wave","holywave","runeburst","curseburst","harvest","roots","trap","runetrap","thorns","poisoncloud",
        "guard","counter","heal","secondwind","meditate","ward","aura","enchant","familiar","companion","procession","turret",
        "dash","lunge","leap","blink","palm","flurry","whirl","impale","jumpslam","skydive","spearrain",
        "stormbolt","thunder","tempest","stormdash","cyclone","balllightning","staticfield",
        "notebolt","echonote","anthem","ballad","lullaby","crescendo","dissonance",
        "chronobolt","haste","rewind","stasis","delayedblast","paradox","recast",
        "flask","firepool","acidflask","frostflask","bigbomb","elixir","catalyst","harpoon","updraft","stormeye",
        "rockthrow","earthwall","pillar","fissure","basaltskin","rockprison","earthquake",
        "emberlance","flametorrent","magmaeruption","firedash","ashmantle","chaincombust","supernova",
        "waterwhip","tidalwave","geyser","tidesurf","glacialprison","restoringtide","maelstrom",
        "windblade","gustdeflect","zephyrstep","tornado","vacuum","galebarrage",
        "riftslash","voidstep","gravitywell","shadowecho","drainblade","silenceveil","voidrend",
        "iceshard","frostspikes","blizzard","icelance","crystalarmor","frozentomb","absolutezero");

    @Test void aBlowIsHeardWhereItLandsAndWeighsWhatItIs(){
        Set<String> seen=new HashSet<>();
        for(String e:EFFECTS){
            assertTrue(seen.add(e),"listed twice: "+e);
            int w=AbilityMath.impactWeight(e,7);
            assertTrue(w>=AbilityMath.LIGHT&&w<=AbilityMath.HEAVY,e);
            int stop=AbilityMath.hitStopTicks(w);assertTrue(stop>=0&&stop<=3,e);
            // anything aimed at a foe lands over there: its blow is never played at the caster when it is cast
            if(AbilityMath.aimed(e))assertFalse(AbilityMath.soundsAtCaster(e),e+" is aimed but sounds at the caster");
        }
        // a light flurry never freezes the frame; the heaviest blows do, a little
        assertEquals(0,AbilityMath.hitStopTicks(AbilityMath.impactWeight("flurry",7)));
        assertTrue(AbilityMath.hitStopTicks(AbilityMath.impactWeight("meteor",7))>0);
        assertTrue(AbilityMath.hitStopTicks(AbilityMath.impactWeight("execute",7))>0);
        // wards, heals and steps happen at the caster, and are heard there
        for(String e:List.of("guard","heal","ward","familiar","dash","blink","fury","haste","rewind"))assertTrue(AbilityMath.soundsAtCaster(e),e);
        // a leap that crashes down on someone is heard when it lands
        for(String e:List.of("jumpslam","skydive","paradox"))assertFalse(AbilityMath.soundsAtCaster(e),e);
        // every bolt, the elemental ones too, is heard where it strikes: none is left to an engine that stays silent there
        for(String e:EFFECTS)if(AbilityMath.isProjectile(e))assertFalse(AbilityMath.ownsHitSound(e),e+" strikes in silence");
        assertFalse(AbilityMath.ownsHitSound("riftslash"));assertTrue(AbilityMath.ownsHitSound("geyser"));
    }

    @Test void everyAimedAbilityExistsAndGoesThroughTheAimService(){
        for(String e:AbilityMath.GROUNDED)assertTrue(EFFECTS.contains(e),"no ability "+e);
        for(String e:AbilityMath.SINGLE)assertTrue(EFFECTS.contains(e),"no ability "+e);
        long aimed=EFFECTS.stream().filter(AbilityMath::aimed).count();
        assertTrue(aimed>=50,"only "+aimed+" aimed abilities");
        for(String e:List.of("rockthrow","flask","bigbomb","meteor","thunder","chain","mark","icelance","harpoon","balllightning"))assertTrue(AbilityMath.aimed(e),e);
        for(String e:List.of("guard","heal","whirl","earthquake","nova","dash"))assertFalse(AbilityMath.aimed(e),e);
    }
}
