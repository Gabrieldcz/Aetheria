package com.aetheria.util;

/** Coreografia de uso independente do modelo. A liberação cai no tick de execução do servidor. */
public final class CastMotion {
    public enum Style { SLASH, HEAVY, BOW, BOLT, RITUAL, GUARD, RESTORE, SUMMON, MOBILITY, MARTIAL }
    /** Linguagem corporal mais fina que um Style: mesmo som e mesma família no servidor, uma silhueta diferente. */
    public enum Gesture { NONE, THROW, CONDUCT, CHANNEL, SHOUT, LEAP, SPIN, THRUST, REWIND, HURL, RAISE, FLOW, CUT, STOMP }
    public record Rotation(float pitch, float yaw, float roll) {
        private Rotation mix(Rotation to, float amount) {
            return new Rotation(lerp(pitch,to.pitch,amount),lerp(yaw,to.yaw,amount),lerp(roll,to.roll,amount));
        }
    }
    /**
     * Os braços são principal/apoio, independentemente da mão dominante do jogador. As rotações do tronco são aditivas. Pernas: pitch é a
     * perna direita, yaw a perna esquerda (ambas como pitch aditivo), roll as afasta.
     */
    public record Pose(Rotation main, Rotation support, Rotation torso, Rotation legs, float weight) {
        public Pose(Rotation main,Rotation support,Rotation torso,float weight){this(main,support,torso,new Rotation(0,0,0),weight);}
    }
    public record View(float x,float y,float z,Rotation rotation) { }
    private record Key(Rotation main, Rotation support, Rotation torso, Rotation legs) {
        private Key mix(Key to,float amount) { return new Key(main.mix(to.main,amount),support.mix(to.support,amount),torso.mix(to.torso,amount),legs.mix(to.legs,amount)); }
        private Key legs(float right,float left,float spread){return new Key(main,support,torso,r(right,left,spread));}
    }
    private static Rotation r(float pitch,float yaw,float roll) { return new Rotation(pitch,yaw,roll); }
    private static Key key(float mp,float my,float mr,float sp,float sy,float sr,float bp,float by,float br) {
        return new Key(r(mp,my,mr),r(sp,sy,sr),r(bp,by,br),r(0,0,0));
    }
    public static Style style(String effect) {
        return switch(effect) {
            case "strike","sweep","smite","execute","impale","riftslash","voidrend" -> Style.SLASH;
            case "smash","fury","rally","aspect","dissonance","updraft",
                 "rockthrow","fissure","earthquake","gustdeflect","stormeye","drainblade" -> Style.HEAVY;
            case "arrow","pierce","volley","harpoon" -> Style.BOW;
            case "bolt","firebolt","frostbolt","poisonbolt","holybolt","drainbolt","thornbolt","sparkbolt","chain","mark","curse","drain",
                 "stormbolt","notebolt","chronobolt","echonote","delayedblast","flask","firepool","acidflask","frostflask","bigbomb",
                 "emberlance","flametorrent","waterwhip","iceshard","icelance" -> Style.BOLT;
            case "meteor","nova","wave","holywave","runeburst","curseburst","harvest","roots","trap","runetrap","thorns","poisoncloud",
                 "thunder","tempest","staticfield","cyclone","balllightning","crescendo","lullaby","stasis","spearrain",
                 "earthwall","pillar","rockprison","magmaeruption","chaincombust","supernova","tidalwave","geyser","glacialprison","maelstrom",
                 "tornado","vacuum","gravitywell","silenceveil","frostspikes","blizzard","frozentomb","absolutezero" -> Style.RITUAL;
            case "guard","counter","basaltskin","ashmantle","crystalarmor" -> Style.GUARD;
            case "heal","secondwind","meditate","ward","aura","enchant","anthem","ballad","elixir","haste","catalyst","recast","restoringtide" -> Style.RESTORE;
            case "familiar","companion","procession","turret","shadowecho" -> Style.SUMMON;
            case "dash","lunge","leap","blink","stormdash","rewind","paradox","jumpslam","skydive","firedash","tidesurf","zephyrstep","voidstep" -> Style.MOBILITY;
            case "palm","flurry","whirl","windblade","galebarrage" -> Style.MARTIAL;
            default -> throw new IllegalArgumentException("Missing cast choreography: "+effect);
        };
    }
    public static Gesture gesture(String effect){
        return switch(effect){
            case "flask","firepool","acidflask","frostflask","bigbomb","harpoon","icelance" -> Gesture.THROW;
            case "thunder","tempest","staticfield","spearrain","tornado","blizzard","supernova" -> Gesture.CONDUCT;
            case "anthem","ballad","lullaby","crescendo","elixir","restoringtide" -> Gesture.CHANNEL;
            case "dissonance","cyclone","gustdeflect","chaincombust" -> Gesture.SHOUT;
            case "jumpslam","skydive","updraft","zephyrstep" -> Gesture.LEAP;
            case "whirl","stormeye","voidrend" -> Gesture.SPIN;
            case "impale" -> Gesture.THRUST;
            case "rewind","recast","paradox","haste","voidstep","gravitywell","vacuum" -> Gesture.REWIND;
            // A linguagem corporal própria dos dobradores: arrancar uma rocha e arremessá-la, erguer o chão com as duas palmas,
            // um empurrão fluido com as duas mãos, um corte de mão aberta no ar, os dois punhos cravados na terra.
            case "rockthrow" -> Gesture.HURL;
            case "earthwall","pillar","rockprison","geyser","magmaeruption","glacialprison","frostspikes","frozentomb" -> Gesture.RAISE;
            case "flametorrent","tidalwave","waterwhip","maelstrom" -> Gesture.FLOW;
            case "windblade","galebarrage","riftslash" -> Gesture.CUT;
            case "earthquake","fissure","absolutezero" -> Gesture.STOMP;
            default -> Gesture.NONE;
        };
    }
    private static final Key SLASH_READY=key(-1.8F,-.65F,.35F,-.65F,.25F,-.2F,0,-.22F,0).legs(.2F,-.2F,0),SLASH_RELEASE=key(-.65F,.65F,-.18F,-.85F,.1F,-.18F,.08F,.28F,0).legs(-.3F,.2F,0);
    /** Chaves de preparação e de liberação de um efeito. */
    private static Key[] keys(String effect){
        Key ready,release;
        switch(gesture(effect)){
            case THROW -> {ready=key(-2.6F,.35F,.3F,-1.1F,.4F,-.2F,-.12F,-.35F,0).legs(-.3F,.4F,0);release=key(-.9F,-.3F,-.1F,-.4F,.1F,-.1F,.22F,.3F,0).legs(.35F,-.3F,0);return new Key[]{ready,release};}
            case CONDUCT -> {ready=key(-2.7F,.1F,.3F,-.6F,.3F,-.5F,-.15F,0,0).legs(0,0,.2F);release=key(-2.0F,0,.1F,-.5F,.35F,-.4F,.15F,.05F,0).legs(-.15F,.1F,.2F);return new Key[]{ready,release};}
            case CHANNEL -> {ready=key(-1.3F,-.2F,.7F,-1.3F,.2F,-.7F,-.08F,0,0);release=key(-2.2F,-.3F,.45F,-2.2F,.3F,-.45F,-.12F,0,0).legs(0,0,.12F);return new Key[]{ready,release};}
            case SHOUT -> {ready=key(-.5F,-.6F,.2F,-.5F,.6F,-.2F,-.2F,0,0).legs(.15F,-.15F,.15F);release=key(-1.6F,-.15F,0,-1.6F,.15F,0,.25F,0,0).legs(-.25F,.25F,.3F);return new Key[]{ready,release};}
            case LEAP -> {ready=key(.5F,.2F,.25F,.5F,-.2F,-.25F,.25F,0,0).legs(-.5F,-.5F,.2F);release=key(-2.75F,-.1F,.2F,-2.75F,.1F,-.2F,-.15F,0,0).legs(-.7F,-.4F,.1F);return new Key[]{ready,release};}
            case SPIN -> {ready=key(-1.45F,-1.1F,.2F,-1.2F,.8F,-.2F,0,-.7F,0).legs(0,0,.3F);release=key(-1.45F,1.1F,-.2F,-1.1F,-.6F,.2F,.05F,.75F,0).legs(0,0,.3F);return new Key[]{ready,release};}
            case THRUST -> {ready=key(-1.2F,-.3F,.1F,-1.3F,.5F,-.1F,-.05F,-.35F,0).legs(.2F,-.2F,0);release=key(-1.55F,.05F,0,-1.4F,.3F,-.1F,.25F,.3F,0).legs(-.55F,.35F,0);return new Key[]{ready,release};}
            case REWIND -> {ready=key(-1.4F,.9F,.2F,-1.4F,-.9F,-.2F,-.05F,0,0);release=key(-1.0F,-.6F,.5F,-1.0F,.6F,-.5F,-.1F,0,0).legs(0,0,.15F);return new Key[]{ready,release};}
            case HURL -> {ready=key(-.45F,-.15F,.1F,-.55F,.2F,-.15F,.38F,-.15F,0).legs(.35F,-.25F,.2F);release=key(-2.0F,.25F,-.1F,.25F,.3F,-.25F,-.12F,.3F,0).legs(-.45F,.35F,.1F);return new Key[]{ready,release};}
            case RAISE -> {ready=key(-.3F,-.25F,.3F,-.3F,.25F,-.3F,.3F,0,0).legs(.25F,-.25F,.3F);release=key(-2.4F,-.15F,.35F,-2.4F,.15F,-.35F,-.15F,0,0).legs(-.1F,.1F,.3F);return new Key[]{ready,release};}
            case FLOW -> {ready=key(-.6F,-.75F,.3F,-1.0F,.5F,-.3F,0,-.45F,0).legs(.25F,-.2F,.15F);release=key(-1.5F,.25F,-.1F,-1.35F,-.25F,.1F,.1F,.38F,0).legs(-.3F,.25F,.15F);return new Key[]{ready,release};}
            case CUT -> {ready=key(-2.2F,.9F,-.3F,-.9F,.4F,-.2F,-.05F,.4F,0).legs(.2F,-.2F,.1F);release=key(-.55F,-.8F,.4F,-.6F,.5F,-.3F,.1F,-.4F,0).legs(-.3F,.3F,.1F);return new Key[]{ready,release};}
            case STOMP -> {ready=key(-2.7F,-.2F,.25F,-2.7F,.2F,-.25F,-.2F,0,0).legs(-.2F,-.2F,.2F);release=key(-.25F,-.15F,.2F,-.25F,.15F,-.2F,.45F,0,0).legs(.45F,.45F,.35F);return new Key[]{ready,release};}
            default -> {}
        }
        switch(style(effect)) {
            case SLASH -> {ready=SLASH_READY;release=SLASH_RELEASE;}
            case HEAVY -> {ready=key(-2.55F,-.18F,.22F,-1.9F,.25F,-.24F,-.12F,-.12F,0).legs(.15F,-.1F,.25F);release=key(-.9F,.1F,-.05F,-.75F,.05F,-.15F,.2F,.12F,0).legs(-.25F,.15F,.25F);}
            case BOW -> {ready=key(-1.57F,-.1F,.04F,-1.57F,.5F,-.08F,0,-.12F,0).legs(.3F,-.1F,0);release=key(-1.4F,-.2F,.08F,-1.57F,.5F,-.08F,0,-.08F,0).legs(.3F,-.1F,0);}
            case BOLT -> {ready=key(-1.05F,-.4F,.25F,-.85F,.3F,-.4F,0,-.1F,0);release=key(-1.65F,.04F,.04F,-.9F,.35F,-.3F,.05F,.06F,0).legs(-.2F,.15F,0);}
            case RITUAL -> {ready=key(-2.35F,-.2F,.48F,-2.35F,.2F,-.48F,-.05F,0,0).legs(0,0,.15F);release=key(-1.05F,-.2F,.65F,-1.05F,.2F,-.65F,.12F,0,0).legs(0,0,.15F);}
            case GUARD -> {ready=key(-.9F,-.35F,.2F,-1.3F,.7F,-.25F,.04F,-.1F,0).legs(.35F,-.2F,.1F);release=ready;}
            case RESTORE -> {ready=key(-.85F,-.5F,.2F,-.85F,.5F,-.2F,-.04F,0,0);release=key(-1.25F,-.25F,.38F,-1.25F,.25F,-.38F,-.06F,0,0);}
            case SUMMON -> {ready=key(-.9F,-.1F,.22F,-1.1F,.2F,-.3F,0,-.08F,0);release=key(-1.8F,-.35F,.48F,-1.35F,.4F,-.5F,-.04F,.08F,0).legs(0,0,.12F);}
            case MOBILITY -> {ready=key(-.6F,-.3F,.12F,-.9F,.25F,-.12F,.12F,-.12F,0).legs(.3F,-.3F,0);release=key(.4F,-.2F,.18F,-1.3F,.15F,-.18F,.18F,.1F,0).legs(-.6F,.5F,0);}
            case MARTIAL -> {ready=key(-1.1F,-.65F,.12F,-1.2F,.55F,-.12F,0,-.18F,0).legs(.4F,-.3F,0);release=key(-1.6F,.05F,.02F,-.85F,.5F,-.2F,.08F,.2F,0).legs(-.4F,.3F,0);}
            default -> throw new IllegalStateException();
        }
        return new Key[]{ready,release};
    }
    public static Pose sample(String effect,float elapsed) {
        float windup=AbilityMath.windupTicks(effect),end=AbilityMath.visualTicks(effect);
        if(!Float.isFinite(elapsed)||elapsed<=0||elapsed>=end)return new Pose(r(0,0,0),r(0,0,0),r(0,0,0),r(0,0,0),0);
        var k=keys(effect);Key ready=k[0],release=k[1];
        float weight=smooth(Math.min(1,elapsed/Math.max(1,windup*.6F)));
        Key pose=ready.mix(release,smooth((elapsed-windup*.6F)/(windup*.4F)));
        // Cargas longas tremem enquanto a energia se acumula, sumindo por completo exatamente no tick da liberação.
        if(windup>=8&&elapsed<windup){float shake=MathTremble.of(elapsed)*.06F*(1-elapsed/windup);pose=new Key(r(pose.main.pitch+shake,pose.main.yaw,pose.main.roll),r(pose.support.pitch-shake,pose.support.yaw,pose.support.roll),pose.torso,pose.legs);}
        float lastHit=windup;Key previous=release;int index=0;
        boolean repeats=gesture(effect)!=Gesture.NONE;
        for(int offset:AbilityMath.followUpTicks(effect)) {
            index++;float nextHit=windup+offset;
            Key nextReady=effect.equals("flurry")?ready:repeats?(index%2==1?release:ready):SLASH_READY;
            Key nextRelease=effect.equals("flurry")?(index%2==1?swap(release):release):repeats?(index%2==1?ready:release):SLASH_RELEASE;
            if(elapsed>lastHit&&elapsed<=nextHit) {
                float segment=(elapsed-lastHit)/(nextHit-lastHit);
                pose=segment<.6F?previous.mix(nextReady,smooth(segment/.6F)):nextReady.mix(nextRelease,smooth((segment-.6F)/.4F));
            }
            previous=nextRelease;lastHit=nextHit;
        }
        if(elapsed>lastHit){pose=previous;weight*=1-smooth((elapsed-lastHit)/AbilityMath.recoveryTicks());}
        return new Pose(pose.main,pose.support,pose.torso,pose.legs,weight);
    }
    /** Tremor determinístico e suave (dois senos incomensuráveis). */
    private static final class MathTremble{static float of(float t){return (float)(Math.sin(t*2.3)*.6+Math.sin(t*3.7+1)*.4);}}
    private static Rotation mirror(Rotation rotation) { return r(rotation.pitch,-rotation.yaw,-rotation.roll); }
    private static Key swap(Key key) { return new Key(mirror(key.support),mirror(key.main),mirror(key.torso),r(key.legs.yaw,key.legs.pitch,key.legs.roll)); }
    /** Apenas pequenos deslocamentos de mão/item: nunca transforma a câmera, a mira ou o HUD. */
    public static View view(String effect,float elapsed,boolean main) {
        var pose=sample(effect,elapsed);var arm=main?pose.main:pose.support;float w=pose.weight;
        float x=arm.yaw*.065F*w,y=-arm.pitch*.04F*w,z=-.1F*w;
        return new View(x,y,z,r(arm.pitch*.14F*w,arm.yaw*.25F*w,(arm.roll*.6F+pose.torso.yaw*.35F)*w));
    }
    private static float smooth(float value) { float t=Math.clamp(value,0,1);return t*t*(3-2*t); }
    private static float lerp(float from,float to,float amount) { return from+(to-from)*amount; }
    private CastMotion() { }
}
