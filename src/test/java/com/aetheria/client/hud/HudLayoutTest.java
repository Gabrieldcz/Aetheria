package com.aetheria.client.hud;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class HudLayoutTest {
    /** Scaled screens: 1080p at GUI scales 2 to 4, 720p at 2 and 3 (the game holds 720p to 3), 1440p at 2, a small window. */
    private static final int[][] SCREENS={{960,540},{640,360},{480,270},{427,240},{1280,720},{854,480},{320,240}};
    private static final float[] WANTED={.65F,.8F,1,1.25F};

    private interface Check{void at(HudLayout.Plan plan,boolean experience,String where);}
    private static void everywhere(Check check){
        for(int preset=0;preset<HudLayout.PRESETS;preset++)for(int[] screen:SCREENS)for(float wanted:WANTED)for(boolean experience:new boolean[]{true,false})
            check.at(HudLayout.plan(preset,screen[0],screen[1],wanted,experience),experience,HudLayout.NAMES[preset]+" "+screen[0]+"x"+screen[1]+" scale "+wanted+(experience?" with":" without")+" experience bar");
    }

    @Test void nothingLeavesTheScreenAndNoTwoPiecesOverlap(){
        everywhere((plan,experience,where)->{
            var zones=HudLayout.zones(plan);
            for(var zone:zones)assertTrue(zone.inside(plan.width(),plan.height()),zone.name()+" leaves the screen: "+zone+" at "+where);
            for(int i=0;i<zones.size();i++)for(int j=i+1;j<zones.size();j++)
                assertFalse(zones.get(i).overlaps(zones.get(j)),zones.get(i).name()+" overlaps "+zones.get(j).name()+" at "+where);
        });
    }
    @Test void theHotbarTheExperienceNumberAndTheCrosshairStayClear(){
        everywhere((plan,experience,where)->{
            float cx=plan.width()/2F,h=plan.height();
            HudLayout.Rect hotbar=new HudLayout.Rect("hotbar",cx-91,h-22,cx+91,h),offhand=new HudLayout.Rect("offhand",cx-120,h-23,cx-91,h);
            HudLayout.Rect number=new HudLayout.Rect("experience",cx-91,h-35,cx+91,h-24),crosshair=new HudLayout.Rect("crosshair",cx-8,h/2F-8,cx+8,h/2F+8);
            for(var zone:HudLayout.zones(plan)){
                assertFalse(zone.overlaps(hotbar),zone.name()+" covers the hotbar at "+where);
                assertFalse(zone.overlaps(offhand),zone.name()+" covers the off hand at "+where);
                assertFalse(zone.overlaps(crosshair),zone.name()+" covers the crosshair at "+where);
                if(experience)assertFalse(zone.overlaps(number),zone.name()+" covers the experience bar at "+where);
            }
        });
    }
    @Test void theItemNameAndTheMessageOfTheGameGoAboveTheGroupAndApart(){
        everywhere((plan,experience,where)->{
            float h=plan.height(),name=h-59-HudLayout.lift(plan,h-59,0),message=h-68-HudLayout.lift(plan,h-68,1);
            assertTrue(name+9<=plan.stackTop()+.01F,"the item name is drawn across the group at "+where);
            assertTrue(message+9<=name+.01F,"the message is drawn across the item name at "+where);
            assertTrue(message>=h/2F+9,"the message reaches the crosshair at "+where);
        });
    }
    @Test void theScaleAskedForIsKeptWhereverThereIsRoomAndNeverGrown(){
        for(int preset=0;preset<HudLayout.PRESETS;preset++){
            for(float wanted:WANTED){
                assertEquals(wanted,HudLayout.plan(preset,960,540,wanted,true).scale(),1e-6,HudLayout.NAMES[preset]);
                assertTrue(HudLayout.plan(preset,427,240,wanted,true).scale()<=wanted+1e-6);
            }
        }
        assertEquals(HudLayout.BRASAO,HudLayout.preset("something else"));assertEquals(HudLayout.MINIMO,HudLayout.preset("minimo"));
    }
    @Test void onlyTheCornerLayoutTakesTheTopLeft(){
        assertEquals(0,HudLayout.plan(HudLayout.BRASAO,960,540,1,true).cornerBottom());assertEquals(0,HudLayout.plan(HudLayout.MINIMO,960,540,1,true).cornerBottom());
        assertTrue(HudLayout.plan(HudLayout.CANTOS,960,540,1,true).cornerBottom()>40);
    }

    // ---- the atlas
    @Test void theAtlasHoldsEveryPieceTheCodeAsksFor() throws IOException{
        var asked=new TreeSet<String>();var get=Pattern.compile("HudAtlas\\.get\\(\"([a-z0-9_]+)\"\\)");var loop=Pattern.compile("HudAtlas\\.loop\\(\"([a-z0-9_]+)\"\\)");
        try(var files=Files.walk(Path.of("src/main/java/com/aetheria"))){
            for(var file:(Iterable<Path>)files.filter(f->f.toString().endsWith(".java"))::iterator){
                String source=Files.readString(file);
                for(var m=get.matcher(source);m.find();)asked.add(m.group(1));
                for(var m=loop.matcher(source);m.find();)for(int i=0;i<HudAtlas.frames();i++)asked.add(m.group(1)+"_"+i);
            }
        }
        assertTrue(asked.size()>60,"the scan found too few pieces: "+asked.size());
        for(String name:asked)assertTrue(HudAtlas.has(name),"the atlas has no piece named "+name+" (run tools/generate_hud_textures.py)");
        for(var state:com.aetheria.util.ComboRules.State.values())assertTrue(HudAtlas.has("state_"+state.name().toLowerCase(java.util.Locale.ROOT)),"no emblem for "+state);
    }
    @Test void everyPieceLiesInsideThePicture(){
        assertEquals(4,HudAtlas.density());assertTrue(HudAtlas.frames()>=8);
        for(String name:HudAtlas.names()){
            var s=HudAtlas.get(name);
            assertTrue(s.u0()>=0&&s.v0()>=0&&s.u1()<=1&&s.v1()<=1&&s.u0()<s.u1()&&s.v0()<s.v1(),name);
            assertTrue(s.w()>0&&s.h()>0&&s.w()<=260&&s.h()<=260,name);
        }
    }
    @Test void everyAbilityHasItsOwnIcon(){
        var icons=HudAtlas.table("/assets/aetheria/hud/abilities.txt");
        assertTrue(com.aetheria.character.CharacterCatalog.abilities().size()>=147);
        for(var ability:com.aetheria.character.CharacterCatalog.abilities())
            assertTrue(icons.containsKey(ability.id()),"no icon for "+ability.id()+" (run tools/generate_ability_icons.py)");
    }
    @Test void everyKindOfTalentHasItsSign(){
        // The class tree draws a painted sign for every node that is not an ability (F7; tools/generate_talent_icons.py).
        var signs=HudAtlas.table("/assets/aetheria/hud/talents.txt");
        var kinds=new java.util.TreeSet<String>();
        for(var vocation:com.aetheria.character.CharacterCatalog.classes())for(var node:vocation.nodes())kinds.add(node.kind());
        for(var node:com.aetheria.character.CharacterCatalog.general())kinds.add(node.kind());
        kinds.remove("skill");
        assertTrue(kinds.size()>=20,"the catalogue has its kinds of talent: "+kinds);
        for(String kind:kinds)assertTrue(signs.containsKey(kind),"no sign for the talent kind "+kind+" (run tools/generate_talent_icons.py)");
    }

    // ---- the measures
    @Test void aHitSnapsDownLeavesAGhostThatHoldsAndThenDrains(){
        var meter=new Meter();
        assertFalse(meter.update(20,20,.016F,true));assertEquals(1,meter.shown,1e-6);
        assertTrue(meter.update(12,20,.016F,true),"losing eight of twenty is a hit");
        assertEquals(.6F,meter.shown,1e-6);assertEquals(1,meter.ghost,1e-6);assertEquals(8,meter.popAmount,1e-9);
        for(int i=0;i<20;i++)meter.update(12,20,.016F,true);
        assertEquals(1,meter.ghost,1e-6,"the ghost holds for a beat");
        for(int i=0;i<300;i++)meter.update(12,20,.016F,true);
        assertEquals(.6F,meter.ghost,1e-3,"then it drains to the filling");
    }
    @Test void aTrickleIsNotAHitAndAGainEasesIn(){
        var meter=new Meter();meter.update(100,100,.016F,true);
        for(int i=0;i<200;i++)meter.update(100-i*.01,100,.016F,true);
        assertFalse(meter.update(97.5,100,.016F,true),"a slow drain never pops a number");
        var gain=new Meter();gain.update(5,20,.016F,true);gain.update(15,20,.016F,true);
        assertTrue(gain.shown>.25F&&gain.shown<.75F,"a gain is eased, not snapped: "+gain.shown);
        for(int i=0;i<200;i++)gain.update(15,20,.016F,true);
        assertEquals(.75F,gain.shown,1e-6);
    }
    @Test void withReducedMotionEveryMeasureJumpsStraightToItsValue(){
        var meter=new Meter();meter.update(20,20,.016F,false);
        assertFalse(meter.update(5,20,.016F,false));assertEquals(.25F,meter.shown,1e-6);assertEquals(.25F,meter.ghost,1e-6);assertEquals(0,meter.flash,1e-6);
    }
    @Test void theRowOfEffectsStaysOnTheRightHalfAndWrapsDownwards(){
        for(int w:new int[]{320,427,480,640,854,960}){
            int columns=HudLayout.effectColumns(w);
            assertTrue(columns>=2,"at least two emblems side by side at "+w);
            for(int cell=0;cell<24;cell++){
                float x=HudLayout.effectX(cell,w,columns),y=HudLayout.effectY(cell,columns);
                assertTrue(x+13<=w&&(x-13>=w/2F-HudLayout.EFFECT_PITCH||columns==2),"emblem "+cell+" leaves its corner at "+w+": x="+x);
                assertTrue(y-13>=0&&y+23<=HudLayout.effectBottom(cell+1,w),"emblem "+cell+" and its time fit above the row's end at "+w);
                if(cell>0&&cell%columns!=0)assertEquals(HudLayout.EFFECT_PITCH,HudLayout.effectX(cell-1,w,columns)-x,1e-3,"emblems keep their pitch");
            }
            assertEquals(0,HudLayout.effectBottom(0,w),"nothing on the player, nothing reserved");
            assertTrue(HudLayout.effectBottom(columns+1,w)>HudLayout.effectBottom(columns,w),"a full row wraps to a second one");
        }
    }
    @Test void timeLeftReadsAsSecondsThenMinutes(){
        assertEquals("0",EffectRow.clock(0));assertEquals("1",EffectRow.clock(1));assertEquals("1",EffectRow.clock(20));assertEquals("2",EffectRow.clock(21));
        assertEquals("59",EffectRow.clock(59*20));assertEquals("1:00",EffectRow.clock(60*20));assertEquals("8:05",EffectRow.clock(485*20));
        assertEquals("120",EffectRow.clock(120*60*20));
    }
}
