package com.aetheria.client;

import com.aetheria.character.CharacterCatalog;
import com.aetheria.character.CharacterProfile;
import com.aetheria.client.config.ClientPreferences;
import com.aetheria.client.hud.*;
import com.aetheria.client.hud.HudAtlas.Sprite;
import com.aetheria.util.LevelCurve;
import net.fabricmc.api.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.MathHelper;

/**
 * The vitals and the abilities, drawn from the HUD atlas in one of three layouts ({@link HudLayout}). Life is an orb
 * of moving liquid in a bronze ring; mana and vigor are two vessels beside it (wings round the orb in the crest
 * layout); hunger, armour and air are small measures with an icon each, so every resource is told by its shape and
 * its place as well as by its colour. A loss leaves a pale ghost that drains; low life beats and darkens the corners.
 */
@Environment(EnvType.CLIENT)
public final class ResourceHud {
    private static final float ORB=15.2F;
    private static final int STRIPS=16;
    private static final Sprite ORB_BACK=HudAtlas.get("orb_back"),ORB_RING=HudAtlas.get("orb_ring"),ORB_SHADE=HudAtlas.get("orb_shade"),ORB_GLASS=HudAtlas.get("orb_glass"),
        ORB_WHITE=HudAtlas.get("orb_white"),ORB_GLOW=HudAtlas.get("orb_glow"),ORB_ABSORB=HudAtlas.get("orb_absorb"),THREAD_TRACK=HudAtlas.get("thread_track"),THREAD_FILL=HudAtlas.get("thread_fill"),
        WING_TRACK_L=HudAtlas.get("wing_track_l"),WING_TRACK_R=HudAtlas.get("wing_track_r"),WING_MANA=HudAtlas.get("wing_mana"),WING_VIGOR=HudAtlas.get("wing_vigor"),
        WING_WHITE_L=HudAtlas.get("wing_white_l"),WING_WHITE_R=HudAtlas.get("wing_white_r"),AIR_TRACK=HudAtlas.get("air_track"),AIR_FILL=HudAtlas.get("air_fill"),
        CARTOUCHE=HudAtlas.get("cartouche"),SLOT=HudAtlas.get("slot"),SLOT_FIELD=HudAtlas.get("slot_field"),SLOT_GLOW=HudAtlas.get("slot_glow"),SLOT_RIM=HudAtlas.get("slot_rim"),
        CHIP=HudAtlas.get("chip"),CHIP_RIM=HudAtlas.get("chip_rim"),TAG=HudAtlas.get("tag"),PIP_ON=HudAtlas.get("pip_on"),PIP_OFF=HudAtlas.get("pip_off"),
        PILL_TRACK=HudAtlas.get("pill_track"),PILL_FILL=HudAtlas.get("pill_fill"),TUBE_TRACK=HudAtlas.get("tube_track"),TUBE_MANA=HudAtlas.get("tube_mana"),TUBE_VIGOR=HudAtlas.get("tube_vigor"),
        TUBE_WHITE=HudAtlas.get("tube_white"),LINE_TRACK=HudAtlas.get("line_track"),LINE_FILL=HudAtlas.get("line_fill"),VIGNETTE=HudAtlas.get("vignette"),SPARK=HudAtlas.get("spark"),
        ICON_MANA=HudAtlas.get("icon_mana"),ICON_VIGOR=HudAtlas.get("icon_vigor"),ICON_HEALTH=HudAtlas.get("icon_health"),ICON_HUNGER=HudAtlas.get("icon_hunger"),
        ICON_ARMOR=HudAtlas.get("icon_armor"),ICON_AIR=HudAtlas.get("icon_air"),ICON_DODGE=HudAtlas.get("icon_dodge"),ICON_EMPTY=HudAtlas.get("icon_empty");
    private static final Sprite[][] LIQUID={HudAtlas.loop("liquid_health"),HudAtlas.loop("liquid_poison"),HudAtlas.loop("liquid_wither"),HudAtlas.loop("liquid_frost")};
    private static final int WHITE=0xffffffff,GOLD=0xffe8c46a,PALE=0xfffff0d8,MANA_TEXT=0xffa8d0ff,VIGOR_TEXT=0xffffd890,HEALTH_TINT=0xffff5a4c,MANA_TINT=0xff78b8ff,VIGOR_TINT=0xffffc850,
        HUNGER_TINT=0xffffaa50,ARMOR_TINT=0xffbeccde,MOUNT_TINT=0xffff8a70,DANGER=0xffff3a30;
    private static final Meter HEALTH=new Meter(),MANA=new Meter(),VIGOR=new Meter(),HUNGER=new Meter(),AIR=new Meter(),MOUNT=new Meter();
    private static final HudBatch BATCH=new HudBatch();
    private static final java.util.Map<Integer,Long> READY=new java.util.HashMap<>();
    private static float clock,shake,slosh,pulse=.2F;private static long previous;
    private static HudLayout.Plan plan;
    // O texto traduzido é resolvido quando muda (valor ou idioma), não a cada frame.
    private static double costMicros;private static int costFrames,lastQuads;

    public static void reset(){for(var m:new Meter[]{HEALTH,MANA,VIGOR,HUNGER,AIR,MOUNT})m.reset();shake=slosh=0;previous=0;READY.clear();}
    public static boolean active(){
        var mc=MinecraftClient.getInstance();
        return ClientPreferences.get().enabled && mc.player!=null && !mc.player.isSpectator() && !mc.options.hudHidden;
    }
    /** The layout of this frame, for the other HUD pieces that keep clear of it. */
    public static HudLayout.Plan plan(){
        var mc=MinecraftClient.getInstance();var prefs=ClientPreferences.get();var w=mc.getWindow();
        var p=plan;
        if(p==null||p.width()!=w.getScaledWidth()||p.height()!=w.getScaledHeight())
            plan=p=HudLayout.plan(HudLayout.preset(prefs.hudLayout),w.getScaledWidth(),w.getScaledHeight(),prefs.hudScale,mc.interactionManager==null||mc.interactionManager.hasExperienceBar());
        return p;
    }
    /** Where the top left corner is free again (the party list starts there). */
    public static int cornerBottom(){return active()?Math.round(plan().cornerBottom()):0;}
    /** Mean cost of drawing the HUD in microseconds and the quads of the last frame (QA). */
    public static String cost(){return String.format(java.util.Locale.ROOT,"micros=%.1f frames=%d quads=%d",costFrames==0?0:costMicros/costFrames,costFrames,lastQuads);}
    public static void resetCost(){costMicros=0;costFrames=0;}

    public static void render(DrawContext c,RenderTickCounter ticks){
        if(!active()) return;
        var mc=MinecraftClient.getInstance();
        if(mc.currentScreen instanceof com.aetheria.client.ui.AetheriaScreen) return;
        long started=System.nanoTime();
        var prefs=ClientPreferences.get();var p=mc.player;var r=ClientResources.get();var font=mc.textRenderer;
        boolean motion=!prefs.reducedMotion;
        float dt=previous==0?.016F:Math.min(.1F,(started-previous)/1e9F);previous=started;clock=(clock+dt)%3600;
        plan=HudLayout.plan(HudLayout.preset(prefs.hudLayout),c.getScaledWindowWidth(),c.getScaledWindowHeight(),prefs.hudScale,mc.interactionManager==null||mc.interactionManager.hasExperienceBar());
        var plan=ResourceHud.plan;
        boolean air=p.isSubmergedInWater()||p.getAir()<p.getMaxAir();
        var hunger=p.getHungerManager();
        if(HEALTH.update(p.getHealth(),p.getMaxHealth(),dt,motion)){shake=.3F;slosh=1;}
        MANA.update(r.mana(),r.maxMana(),dt,motion);
        VIGOR.update(r.vigor(),r.maxVigor(),dt,motion);
        HUNGER.update(hunger.getFoodLevel(),20,dt,motion);
        if(air)AIR.update(Math.max(0,p.getAir()),p.getMaxAir(),dt,motion);else AIR.reset();
        LivingEntity mount=p.getVehicle() instanceof LivingEntity living&&!(living instanceof com.aetheria.dragon.ElementalDragonEntity)?living:null;
        if(mount!=null)MOUNT.update(mount.getHealth(),mount.getMaxHealth(),dt,motion);else MOUNT.reset();
        shake=Math.max(0,shake-dt);slosh=Math.max(0,slosh-dt*.8F);

        float alpha=Math.clamp(prefs.opacity,.4F,1);
        float life=HEALTH.target;
        // Low life: the heart beats faster the less there is; each beat is seen (the orb, its glow, the corners) and
        // quietly heard. The option "low life warning" switches the corners and the sound off.
        boolean low=life<=.3F&&life>0;
        if(low){
            pulse+=dt*(1.1F+Math.max(0,.3F-life)*3);
            if(pulse>=1){pulse-=(float)Math.floor(pulse);if(prefs.lowHealthVignette&&!mc.isPaused())mc.getSoundManager().play(net.minecraft.client.sound.PositionedSoundInstance.master(net.minecraft.sound.SoundEvents.ENTITY_WARDEN_HEARTBEAT,1.15F,.3F));}
        }else pulse=.2F;
        float wave=MathHelper.sin(pulse*MathHelper.TAU);
        float danger=!low?0:motion?.45F+.55F*(.5F+.5F*wave):.7F;
        float beat=low&&motion?(float)Math.pow(Math.max(0,wave),6):0;
        var b=BATCH;b.begin(c);
        if(danger>0&&prefs.lowHealthVignette)b.stretch(VIGNETTE,0,0,plan.width(),plan.height(),HudBatch.alpha(0xff5a0408,(.3F+.25F*danger)*(1-life/.3F*.5F)));
        float shakeX=motion&&shake>0?MathHelper.sin(clock*70)*2*shake/.3F:0;
        var m=c.getMatrices();
        switch(plan.preset()){
            case HudLayout.CANTOS->corner(b,font,p,r,plan,alpha,danger,beat,shakeX,air,mount,prefs.numbers,motion);
            case HudLayout.MINIMO->lines(b,font,p,r,plan,alpha,danger,air,mount,prefs.numbers);
            default->crest(b,font,p,r,plan,alpha,danger,beat,shakeX,air,mount,prefs.numbers,motion);
        }
        if(prefs.skillBar&&ClientCharacter.chosen())skills(b,c,font,mc,r,plan,alpha);
        b.finish();
        lastQuads=b.quads();costMicros+=(System.nanoTime()-started)/1000D;costFrames++;
    }

    // ------------------------------------------------------------------------------------------- the crest
    private static void crest(HudBatch b,TextRenderer font,net.minecraft.client.network.ClientPlayerEntity p,com.aetheria.network.ResourcesSyncPayload r,HudLayout.Plan plan,
                              float alpha,float danger,float beat,float shakeX,boolean air,LivingEntity mount,boolean numbers,boolean motion){
        var c=MinecraftClient.getInstance();
        float s=plan.scale(),x=plan.orbX()+shakeX*s,y=plan.orbY();int tone=HudBatch.alpha(WHITE,alpha);
        boolean hasMana=r.maxMana()>0,hasVigor=r.maxVigor()>0;
        // the two wings: mana on the left fills from the bottom up, vigor on the right likewise
        b.draw(WING_TRACK_L,x,y,s,HudBatch.alpha(tone,hasMana?1:.5F));b.draw(WING_TRACK_R,x,y,s,HudBatch.alpha(tone,hasVigor?1:.5F));
        if(hasMana){
            float to=200+140*MANA.shown;
            b.sweep(WING_MANA,x,y,s,200,to,20,30,tone,false);
            if(MANA.ghost>MANA.shown)b.sweep(WING_WHITE_L,x,y,s,to,200+140*MANA.ghost,20,30,ghost(MANA,MANA_TINT,alpha),false);
            head(b,x,y,s,to,MANA,MANA_TINT,alpha);
        }
        if(hasVigor){
            float from=160-140*VIGOR.shown;
            b.sweep(WING_VIGOR,x,y,s,from,160,20,30,tone,false);
            if(VIGOR.ghost>VIGOR.shown)b.sweep(WING_WHITE_R,x,y,s,160-140*VIGOR.ghost,from,20,30,ghost(VIGOR,VIGOR_TINT,alpha),false);
            head(b,x,y,s,from,VIGOR,VIGOR_TINT,alpha);
        }
        if(air){
            b.draw(AIR_TRACK,x,y,s,tone);b.sweep(AIR_FILL,x,y,s,-38,-38+76*AIR.shown,28,35,tone,false);
            b.draw(ICON_AIR,x,y-36.5F*s,.55F*s,HudBatch.alpha(AIR.target<.3F?HudBatch.mix(WHITE,DANGER,.5F+.5F*MathHelper.sin(clock*9)):WHITE,alpha));
        }
        orb(b,p,x,y,s*(1+.05F*beat),alpha,danger,motion);
        b.draw(CARTOUCHE,x,y-22.5F*s,s,tone);
        if(hasMana)b.draw(ICON_MANA,x-24.5F*s,y+22.5F*s,.7F*s,tone);
        if(hasVigor)b.draw(ICON_VIGOR,x+24.5F*s,y+22.5F*s,.7F*s,tone);
        float gy=plan.base()-6.5F*s;
        if(mount!=null)measure(b,plan.centre()-57*s,gy,s,ICON_HEALTH,MOUNT,MOUNT_TINT,false,0,alpha);
        else measure(b,plan.centre()-57*s,gy,s,ICON_HUNGER,HUNGER,p.hasStatusEffect(StatusEffects.HUNGER)?0xff9fb850:HUNGER_TINT,false,p.getHungerManager().getFoodLevel()<=6?1:0,alpha);
        int armor=p.getArmor();
        if(armor>0)measure(b,plan.centre()+57*s,gy,s,ICON_ARMOR,null,ARMOR_TINT,true,Math.min(1,armor/20F),alpha);
        // ---- text, over all the art
        int level=ClientStats.get().level();
        b.text(font,Integer.toString(level),x+.5F*s,y-26.5F*s,s,1,HudBatch.alpha(0xffffe9b0,alpha),true);
        orbText(b,font,p,x,y,s,alpha,danger,numbers);
        if(numbers){
            if(hasMana)b.text(font,Integer.toString((int)Math.ceil(r.mana())),x-21*s,y-27.5F*s,.75F*s,2,HudBatch.alpha(MANA_TEXT,alpha),true);
            if(hasVigor)b.text(font,Integer.toString((int)Math.ceil(r.vigor())),x+22*s,y-27.5F*s,.75F*s,0,HudBatch.alpha(VIGOR_TEXT,alpha),true);
        }
        pop(b,font,x+15*s,y-30*s,s,alpha);
    }
    /** The pale part a loss leaves behind: warm white while it is held, cooling to a tint of the measure as it drains. */
    private static int ghost(Meter meter,int tint,float alpha){return HudBatch.alpha(HudBatch.mix(PALE,HudBatch.mix(tint,WHITE,.45F),meter.cooled()*.8F),alpha*(.95F-.25F*meter.cooled()));}
    /** A point of light at the head of a wing's filling, brighter for a moment after a change. */
    private static void head(HudBatch b,float x,float y,float s,float degrees,Meter meter,int tint,float alpha){
        if(meter.shown<=.01F||meter.shown>=.995F)return;
        float a=degrees*MathHelper.RADIANS_PER_DEGREE;
        // plain blending, not added light: a change of blending in the middle of the art costs a draw call each time
        b.draw(SPARK,x+24.6F*MathHelper.sin(a)*s,y-24.6F*MathHelper.cos(a)*s,s*(.8F+.5F*meter.flash),HudBatch.alpha(HudBatch.mix(tint,WHITE,.7F),alpha*(.6F+.4F*meter.flash)));
    }

    private static void orb(HudBatch b,net.minecraft.client.network.ClientPlayerEntity p,float x,float y,float s,float alpha,float danger,boolean motion){
        int tone=HudBatch.alpha(WHITE,alpha);
        if(danger>0)b.glow(ORB_GLOW,x,y,s,HudBatch.alpha(DANGER,alpha*danger*.55F));
        b.draw(ORB_BACK,x,y,s,tone);
        int kind=p.hasStatusEffect(StatusEffects.WITHER)?2:p.hasStatusEffect(StatusEffects.POISON)?1:p.getFrozenTicks()>0&&p.isFrozen()?3:0;
        var frames=LIQUID[kind];float at=motion?clock*4.5F%frames.length:0;int f0=(int)at;float blend=at-f0;
        Sprite a=frames[f0],next=frames[(f0+1)%frames.length];
        float level=HEALTH.shown,old=Math.max(HEALTH.ghost,level),amp=motion&&level>.02F&&level<.985F?.3F+1.5F*slosh:0;
        float width=32F/STRIPS;
        for(int i=0;i<STRIPS;i++){
            float l=-16+i*width,right=l+width;
            float wave=amp*(MathHelper.sin(clock*2.3F+i*.55F)+.5F*MathHelper.sin(clock*3.9F-i*.95F)*(1+slosh));
            float top=ORB-2*ORB*level+wave,ghostTop=ORB-2*ORB*old+wave;
            b.window(a,x,y,s,l,top,right,16,tone,false);
            if(blend>.02F)b.window(next,x,y,s,l,top,right,16,HudBatch.alpha(tone,blend),false);
            if(old>level+.004F)b.window(ORB_WHITE,x,y,s,l,ghostTop,right,top,ghost(HEALTH,HEALTH_TINT,alpha),false);
            if(level>.01F&&level<.995F)b.window(ORB_WHITE,x,y,s,l,top,right,top+.7F,HudBatch.alpha(WHITE,alpha*.42F),false);
        }
        b.draw(ORB_SHADE,x,y,s,tone);
        // The class, engraved low in the glass under the number of life (front F6); faint while the "+N" of absorption
        // sits there instead.
        var emblem=classEmblem();
        if(emblem!=null)b.draw(emblem,x+.5F*s,y+10.5F*s,.55F*s,HudBatch.alpha(WHITE,alpha*(p.getAbsorptionAmount()>0?.3F:.9F)));
        b.draw(ORB_GLASS,x,y,s,tone);
        if(HEALTH.flash>0)b.draw(ORB_WHITE,x,y,s,HudBatch.alpha(WHITE,alpha*HEALTH.flash*.4F));
        // the thread of the mod's own level, from the bottom round, and the ring over everything
        var stats=ClientStats.get();int lv=stats.level(),base=LevelCurve.totalXpForLevel(lv),need=LevelCurve.xpToNextLevel(lv);
        float xp=need==0?1:Math.clamp((stats.xp()-base)/(float)need,0,1);
        b.draw(THREAD_TRACK,x,y,s,tone);b.sweep(THREAD_FILL,x,y,s,180,180+360*xp,19,22,tone,false);
        b.draw(ORB_RING,x,y,s,danger>0?HudBatch.alpha(HudBatch.mix(WHITE,0xffffb0a0,danger*.6F),alpha):tone);
        float absorb=p.getMaxHealth()<=0?0:Math.min(1,p.getAbsorptionAmount()/p.getMaxHealth());
        if(absorb>0)b.sweep(ORB_ABSORB,x,y,s,0,360*absorb,13.5F,21,tone,false);
    }
    private static final java.util.Map<String,Sprite> EMBLEMS=new java.util.HashMap<>();
    /** The emblem of the class the player chose (class_<id> in the HUD atlas), or none before the choice. */
    private static Sprite classEmblem(){
        if(!ClientCharacter.chosen())return null;
        return EMBLEMS.computeIfAbsent(ClientCharacter.get().vocation(),id->HudAtlas.has("class_"+id)?HudAtlas.get("class_"+id):null);
    }
    private static void orbText(HudBatch b,TextRenderer font,net.minecraft.client.network.ClientPlayerEntity p,float x,float y,float s,float alpha,float danger,boolean numbers){
        int colour=HudBatch.mix(0xfffffaf0,0xffff6a5a,danger);if(HEALTH.flash>0)colour=HudBatch.mix(colour,WHITE,HEALTH.flash);
        int absorb=(int)Math.ceil(p.getAbsorptionAmount());
        b.text(font,Integer.toString((int)Math.ceil(p.getHealth())),x+.5F*s,y-(numbers||absorb>0?6:4)*s,s,1,HudBatch.alpha(colour,alpha),true);
        if(absorb>0)b.text(font,"+"+absorb,x+.5F*s,y+3.5F*s,.75F*s,1,HudBatch.alpha(0xffffe08a,alpha),true);
        else if(numbers)b.text(font,"/"+(int)Math.ceil(p.getMaxHealth()),x+.5F*s,y+3.5F*s,.75F*s,1,HudBatch.alpha(0xffe8d8c8,alpha),true);
    }
    /** The number of a hit, rising from the orb. */
    private static void pop(HudBatch b,TextRenderer font,float x,float y,float s,float alpha){
        float age=HEALTH.popAge/Meter.POP_LIFE;long amount=Math.round(HEALTH.popAmount);
        if(age<1&&amount>=1)b.text(font,"-"+amount,x,y-10*HEALTH.popAge*s,s,0,HudBatch.alpha(0xffff6a5a,alpha*(1-age*age)),true);
    }
    /** A small measure with its icon: the icon on the outer side, the filling growing away from it. */
    private static void measure(HudBatch b,float x,float y,float s,Sprite icon,Meter meter,int tint,boolean flip,float value,float alpha){
        float frac=meter==null?value:meter.shown;int tone=HudBatch.alpha(WHITE,alpha);
        float warn=meter!=null&&value>0?.5F+.5F*MathHelper.sin(clock*5):0;
        b.draw(PILL_TRACK,x,y,s,tone);
        if(meter!=null&&meter.ghost>meter.shown)b.window(PILL_FILL,x,y,s,flip?21-42*meter.ghost:-21+42*meter.shown,-6,flip?21-42*meter.shown:-21+42*meter.ghost,6,ghost(meter,tint,alpha),false);
        int fill=HudBatch.alpha(HudBatch.mix(tint,DANGER,warn*.7F),alpha);
        if(flip)b.window(PILL_FILL,x,y,s,21-42*frac,-6,26,6,fill,false);else b.window(PILL_FILL,x,y,s,-26,-6,-21+42*frac,6,fill,false);
        b.draw(icon,x+(flip?27:-27)*s,y,.8F*s*(1+.12F*warn),tone);
    }

    // ------------------------------------------------------------------------------------------- the corner
    private static void corner(HudBatch b,TextRenderer font,net.minecraft.client.network.ClientPlayerEntity p,com.aetheria.network.ResourcesSyncPayload r,HudLayout.Plan plan,
                               float alpha,float danger,float beat,float shakeX,boolean air,LivingEntity mount,boolean numbers,boolean motion){
        float s=plan.corner(),x=plan.orbX()+shakeX*s,y=plan.orbY();int tone=HudBatch.alpha(WHITE,alpha);
        Meter[] meters={MANA,VIGOR};Sprite[] fills={TUBE_MANA,TUBE_VIGOR},icons={ICON_MANA,ICON_VIGOR};int[] tints={MANA_TINT,VIGOR_TINT};double[] max={r.maxMana(),r.maxVigor()};
        for(int i=0;i<2;i++){
            float ty=y+(-8+i*15)*s,tx=x+66*s;boolean has=max[i]>0;var meter=meters[i];
            b.draw(TUBE_TRACK,tx,ty,s,HudBatch.alpha(tone,has?1:.5F));
            if(has){
                // the tube is 96 long from -48: its filling is cut where the measure stands
                float cut=-48+97*meter.shown;
                b.window(fills[i],tx,ty,s,-54,-8,cut,8,tone,false);
                if(meter.ghost>meter.shown)b.window(TUBE_WHITE,tx,ty,s,cut,-8,-48+97*meter.ghost,8,ghost(meter,tints[i],alpha),false);
                b.draw(icons[i],x+26*s,ty,.8F*s,tone);
            }
        }
        orb(b,p,x,y,s*(1+.05F*beat),alpha,danger,motion);
        b.draw(CARTOUCHE,x,y+21.5F*s,s,tone);
        float gy=y+24*s;
        if(mount!=null)measure(b,x+60*s,gy,s,ICON_HEALTH,MOUNT,MOUNT_TINT,false,0,alpha);
        else measure(b,x+60*s,gy,s,ICON_HUNGER,HUNGER,p.hasStatusEffect(StatusEffects.HUNGER)?0xff9fb850:HUNGER_TINT,false,p.getHungerManager().getFoodLevel()<=6?1:0,alpha);
        if(air)measure(b,x+118*s,gy,s,ICON_AIR,AIR,0xff8fe0f6,false,AIR.target<.3F?1:0,alpha);
        else if(p.getArmor()>0)measure(b,x+118*s,gy,s,ICON_ARMOR,null,ARMOR_TINT,false,Math.min(1,p.getArmor()/20F),alpha);
        b.text(font,Integer.toString(ClientStats.get().level()),x+.5F*s,y+17.5F*s,s,1,HudBatch.alpha(0xffffe9b0,alpha),true);
        orbText(b,font,p,x,y,s,alpha,danger,numbers);
        if(numbers){
            if(max[0]>0)b.text(font,(int)Math.ceil(r.mana())+"/"+(int)Math.ceil(r.maxMana()),x+116*s,y-19.5F*s,.75F*s,2,HudBatch.alpha(MANA_TEXT,alpha),true);
            if(max[1]>0)b.text(font,(int)Math.ceil(r.vigor())+"/"+(int)Math.ceil(r.maxVigor()),x+116*s,y+11.5F*s,.75F*s,2,HudBatch.alpha(VIGOR_TEXT,alpha),true);
        }
        pop(b,font,x+24*s,y-24*s,s,alpha);
    }

    // ------------------------------------------------------------------------------------------- the lines
    private static void lines(HudBatch b,TextRenderer font,net.minecraft.client.network.ClientPlayerEntity p,com.aetheria.network.ResourcesSyncPayload r,HudLayout.Plan plan,
                              float alpha,float danger,boolean air,LivingEntity mount,boolean numbers){
        float s=plan.scale(),cx=plan.centre(),y=plan.base()-4*s;
        // life and hunger to the left of the middle, vigor and mana to the right; each fills away from its icon
        line(b,cx-47*s,y,s,ICON_HEALTH,HEALTH,HudBatch.mix(HEALTH_TINT,DANGER,danger),false,alpha,1);
        if(mount!=null)line(b,cx-47*s,y-6.5F*s,s,ICON_HEALTH,MOUNT,MOUNT_TINT,false,alpha,rest(MOUNT));
        else line(b,cx-47*s,y-6.5F*s,s,ICON_HUNGER,HUNGER,HUNGER_TINT,false,alpha,rest(HUNGER));
        if(r.maxVigor()>0)line(b,cx+47*s,y,s,ICON_VIGOR,VIGOR,VIGOR_TINT,true,alpha,rest(VIGOR));
        if(air)line(b,cx+47*s,y-6.5F*s,s,ICON_AIR,AIR,0xff8fe0f6,true,alpha,1);
        else if(r.maxMana()>0)line(b,cx+47*s,y-6.5F*s,s,ICON_MANA,MANA,MANA_TINT,true,alpha,rest(MANA));
        int colour=HudBatch.mix(0xfffffaf0,0xffff6a5a,danger);
        if(numbers||danger>0)b.text(font,Integer.toString((int)Math.ceil(p.getHealth())),cx-103*s,y-3*s,.75F*s,2,HudBatch.alpha(colour,alpha),true);
        pop(b,font,cx-100*s,y-14*s,s,alpha);
    }
    /** A full measure that has not moved for a while fades back: the minimal layout shows what matters now. */
    private static float rest(Meter meter){return meter.target>=.999F?MathHelper.clamp(1.5F-(meter.calm-3)*.5F,.4F,1):1;}
    private static void line(HudBatch b,float x,float y,float s,Sprite icon,Meter meter,int tint,boolean flip,float alpha,float rest){
        alpha*=rest;int tone=HudBatch.alpha(WHITE,alpha);
        b.draw(LINE_TRACK,x,y,s,tone);
        float f=meter.shown,g=Math.max(meter.ghost,f);
        if(g>f)b.window(LINE_FILL,x,y,s,flip?44-88*g:-44+88*f,-5,flip?44-88*f:-44+88*g,5,ghost(meter,tint,alpha),false);
        if(flip)b.window(LINE_FILL,x,y,s,44-88*f,-5,48,5,HudBatch.alpha(tint,alpha),false);else b.window(LINE_FILL,x,y,s,-48,-5,-44+88*f,5,HudBatch.alpha(tint,alpha),false);
        b.draw(icon,x+(flip?49:-49)*s,y,.6F*s,tone);
    }

    // ------------------------------------------------------------------------------------------- the abilities
    private static void skills(HudBatch b,DrawContext c,TextRenderer font,MinecraftClient mc,com.aetheria.network.ResourcesSyncPayload res,HudLayout.Plan plan,float alpha){
        if(mc.world==null||mc.currentScreen instanceof com.aetheria.client.ui.AetheriaScreen)return;
        long now=mc.world.getTime();float y=plan.skillY(),s=plan.slotScale();int tone=HudBatch.alpha(WHITE,alpha);
        int set=ClientCharacter.set(),other=1-set;boolean pair=set==1||ClientCharacter.secondSetUsed();
        var m=c.getMatrices();
        // pass one, the art; pass two, the icons; pass three, the veils and the text over them
        for(int i=0;i<CharacterProfile.SET;i++){
            float x=plan.slotX(i);int slot=set*CharacterProfile.SET+i;var a=CharacterCatalog.ability(ClientCharacter.slot(slot));
            int col=a==null?0xff8a93a3:0xff000000|CharacterCatalog.vocation(a.owner()).color();
            int cd=a==null?0:ClientCharacter.cooldown(a.id(),now);
            long ready=READY.getOrDefault(slot,0L);
            if(a!=null){if(cd>0)READY.put(slot,now+1);else if(ready>0&&now-ready<10)b.glow(SLOT_GLOW,x,y,s,HudBatch.alpha(col,alpha*(1-(now-ready)/10F)));}
            b.draw(SLOT,x,y,s,tone);
            if(a==null)b.draw(ICON_EMPTY,x,y,1.2F*s,HudBatch.alpha(0xff8a93a3,alpha*.7F));
            else if(cd==0)b.draw(SLOT_RIM,x,y,s,HudBatch.alpha(col,alpha*.9F));
            var twin=pair?CharacterCatalog.ability(ClientCharacter.slot(other*CharacterProfile.SET+i)):null;
            if(twin!=null)b.draw(ClientCharacter.cooldown(twin.id(),now)==0?PIP_ON:PIP_OFF,x,y+13.5F*s,s,tone);
        }
        float chip=plan.chipX(-1),dodge=plan.chipX(1);
        if(pair){
            long since=now-ClientCharacter.swappedAt();
            b.draw(CHIP,chip,y,s,tone);
            if(since>=0&&since<8)b.draw(CHIP_RIM,chip,y,s,HudBatch.alpha(GOLD,alpha*(1-since/8F)));
        }
        if(AetheriaClient.dodgeBound()){
            float back=AetheriaClient.dodgeRecovered(now);boolean poor=res.vigor()<com.aetheria.util.DodgeRules.COST;boolean ok=back>=1&&!poor;
            b.draw(CHIP,dodge,y,s,tone);
            if(back<1)b.fill(dodge-4.2F*s,y-10.6F*s,dodge+4.2F*s,y-10.6F*s+21.2F*s*(1-back),HudBatch.alpha(0xff050a12,alpha*.7F));
            if(ok)b.draw(CHIP_RIM,dodge,y,s,HudBatch.alpha(0xff7be8b0,alpha*.9F));
            b.draw(ICON_DODGE,dodge,y-4*s,.8F*s,HudBatch.alpha(ok?0xff7be8b0:0xff5f6b7a,alpha));
        }
        b.flush();
        // the emblems come from an atlas of their own: dimmed while the ability recovers, greyed when it cannot be paid
        AbilityIcons.begin(c);
        for(int i=0;i<CharacterProfile.SET;i++){
            var a=CharacterCatalog.ability(ClientCharacter.slot(set*CharacterProfile.SET+i));if(a==null)continue;
            boolean cooling=ClientCharacter.cooldown(a.id(),now)>0,poor=(a.mana()?res.mana():res.vigor())<a.cost()*.9;
            AbilityIcons.add(a,plan.slotX(i),y,s,HudBatch.alpha(cooling?0xFF8C8C8C:poor?0xFFA8A8B8:WHITE,alpha));
        }
        AbilityIcons.end();
        for(int i=0;i<CharacterProfile.SET;i++){
            float x=plan.slotX(i);var a=CharacterCatalog.ability(ClientCharacter.slot(set*CharacterProfile.SET+i));
            if(a!=null){
                int cd=ClientCharacter.cooldown(a.id(),now);boolean poor=(a.mana()?res.mana():res.vigor())<a.cost()*.9;
                if(cd>0)b.veil(x,y,10.2F*s,ClientCharacter.cooldownFraction(a.id(),now),HudBatch.alpha(0xff04080f,alpha*.74F));
                else if(poor)b.draw(SLOT_FIELD,x,y,s,HudBatch.alpha(a.mana()?0xff2040b0:0xffa06018,alpha*.42F));
            }
            b.plate(TAG,x,y-12.5F*s,font.getWidth(AetheriaClient.skillKeyLabel(i))*.75F-4.5F,s,tone);
        }
        for(int i=0;i<CharacterProfile.SET;i++){
            float x=plan.slotX(i);var a=CharacterCatalog.ability(ClientCharacter.slot(set*CharacterProfile.SET+i));
            if(a!=null){
                int cd=ClientCharacter.cooldown(a.id(),now);
                if(cd>0)b.text(font,cd>=200?Integer.toString((cd+19)/20):String.format(java.util.Locale.ROOT,"%.1f",cd/20F),x+.5F*s,y-3.5F*s,s,1,HudBatch.alpha(0xfff0f4fa,alpha),true);
            }
            b.text(font,AetheriaClient.skillKeyLabel(i),x+.5F*s,y-15.3F*s,.75F*s,1,HudBatch.alpha(0xfffff6dc,alpha),true);
        }
        if(pair){
            b.text(font,set==0?"I":"II",chip+.5F*s,y-9*s,s,1,HudBatch.alpha(GOLD,alpha),true);
            b.text(font,AetheriaClient.setKeyLabel(),chip+.5F*s,y+2.5F*s,.6F*s,1,HudBatch.alpha(0xff93a3b9,alpha),false);
        }
        if(AetheriaClient.dodgeBound())b.text(font,AetheriaClient.dodgeKeyLabel(),dodge+.5F*s,y+3.5F*s,.6F*s,1,HudBatch.alpha(0xff93a3b9,alpha),false);
    }
    private ResourceHud(){}
}
