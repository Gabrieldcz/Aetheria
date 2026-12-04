package com.aetheria.client.model;

import com.aetheria.wildlife.AetherCreatureEntity;
import com.google.gson.*;
import net.minecraft.client.model.ModelPart;
import net.minecraft.util.math.MathHelper;
import java.util.*;

/** Conversão só de dados de rigs licenciados. Nenhum código de origem nem biblioteca de renderização é executado. */
final class EcologyAnimations {
    private static final int WALK=0,SWING=1,FLAP=2,BOB=3,DRIVE_WALK=0,DRIVE_FLY=1,DRIVE_TIME=2;
    /** Tipo e acionamento viram ints no carregamento; o loop de frames nunca compara strings. */
    private record Cycle(String bone,int kind,float speed,float degree,boolean invert,float phase,float weight,int drive,boolean leg){}
    /** Papéis por nome de osso, memorizados: os nomes são um conjunto pequeno e fixo, e String guarda o próprio hash em cache. */
    private record Bone(boolean head,boolean wing,boolean leg,float side){}
    private static final Map<String,Bone> BONES=new java.util.concurrent.ConcurrentHashMap<>();
    private static Bone bone(String n){return BONES.computeIfAbsent(n,k->new Bone(k.equals("head")||k.equals("headbase"),primaryWing(k),isLeg(k),k.contains("right")||k.endsWith("r")?-1:1));}
    private record Pose(float x,float y,float z,float pitch,float yaw,float roll){
        static final Pose ZERO=new Pose(0,0,0,0,0,0);
        void add(ModelPart p){p.pivotX+=x;p.pivotY+=y;p.pivotZ+=z;p.pitch+=pitch;p.yaw+=yaw;p.roll+=roll;}
        /** Soma blend(this,b,t) sem alocar a pose misturada. */
        void addBlend(Pose b,float t,ModelPart p){p.pivotX+=mix(x,b.x,t);p.pivotY+=mix(y,b.y,t);p.pivotZ+=mix(z,b.z,t);p.pitch+=mix(pitch,b.pitch,t);p.yaw+=mix(yaw,b.yaw,t);p.roll+=mix(roll,b.roll,t);}
    }
    private record Frame(float ticks,Map<String,Pose> pose){}
    private record Clip(float ticks,List<Frame> frames){}
    private record Rig(List<Cycle> cycles,Map<String,Clip> clips,Map<String,Map<String,Pose>> states,Set<String> flyBones,Clip feeding){}
    private static final Map<String,Rig> RIGS=new java.util.concurrent.ConcurrentHashMap<>();
    static void load(String id,JsonObject json){
        if(!json.has("cycles")){RIGS.remove(id);return;}
        var cycles=new ArrayList<Cycle>();
        for(var element:json.getAsJsonArray("cycles")){
            var c=element.getAsJsonObject();String bone=key(c.get("bone").getAsString()),kind=c.get("kind").getAsString(),drive=c.get("drive").getAsString();
            int k=switch(kind){case "walk"->WALK;case "swing"->SWING;case "flap"->FLAP;case "bob"->BOB;default->throw new IllegalStateException("Unknown ecology cycle "+kind);};
            cycles.add(new Cycle(bone,k,f(c,"speed"),f(c,"degree"),c.get("invert").getAsBoolean(),f(c,"phase"),f(c,"weight"),drive.equals("walk")?DRIVE_WALK:drive.equals("fly")?DRIVE_FLY:DRIVE_TIME,isLeg(bone)));
        }
        var clips=new LinkedHashMap<String,Clip>();
        for(var entry:json.getAsJsonObject("animations").entrySet()){
            var frames=new ArrayList<Frame>();var clip=entry.getValue().getAsJsonObject();
            for(var element:clip.getAsJsonArray("frames")){
                var frame=element.getAsJsonObject();var poses=new LinkedHashMap<String,Pose>();
                for(var bone:frame.getAsJsonObject("pose").entrySet()){
                    poses.put(key(bone.getKey()),readPose(bone.getValue().getAsJsonObject()));
                }
                frames.add(new Frame(f(frame,"ticks"),Map.copyOf(poses)));
            }
            clips.put(entry.getKey(),new Clip(f(clip,"ticks"),List.copyOf(frames)));
        }
        var states=new HashMap<String,Map<String,Pose>>();
        if(json.has("statePoses"))for(var state:json.getAsJsonObject("statePoses").entrySet()){
            var poses=new HashMap<String,Pose>();for(var bone:state.getValue().getAsJsonObject().entrySet())poses.put(key(bone.getKey()),readPose(bone.getValue().getAsJsonObject()));states.put(state.getKey(),Map.copyOf(poses));
        }
        var flyBones=new HashSet<String>();for(var c:cycles)if(c.drive()==DRIVE_FLY)flyBones.add(c.bone());
        Clip feeding=clips.entrySet().stream().filter(a->FEEDING.contains(a.getKey())).map(Map.Entry::getValue).findFirst().orElse(null);
        RIGS.put(id,new Rig(List.copyOf(cycles),Map.copyOf(clips),Map.copyOf(states),Set.copyOf(flyBones),feeding));
    }
    static boolean hasRig(String id){return RIGS.containsKey(id);}
    static boolean pose(String id,Map<String,ModelPart> parts,AetherCreatureEntity e,float limb,float amount,float age,float yaw,float pitch){
        var rig=RIGS.get(id);if(rig==null)return false;
        boolean resting=e.resting();float movement=resting?0:Math.clamp(amount,0,1);boolean fly=e.spec().flying()&&!resting&&!e.isOnGround();
        var state=rig.states().get(resting?"rest":fly?"fly":e.isTouchingWater()?"swim":"none");
        if(state!=null)for(var entry:state.entrySet()){var p=parts.get(entry.getKey());if(p!=null)entry.getValue().add(p);}
        if(id.equals("guster"))for(var entry:parts.entrySet()){
            String n=entry.getKey();var p=entry.getValue();
            if(n.startsWith("tornado")){float rate=n.equals("tornado")?-.45F:n.equals("tornado2")?.3F:n.equals("tornado3")?.2F:n.equals("tornado4")?.34F:.25F;p.yaw+=age*rate;p.pivotX+=(float)Math.cos(age*.15+n.length())*.3F;p.roll+=(float)Math.sin(age*.1+n.length())*.025F;}
            if(n.equals("eyes"))p.pivotY+=(float)Math.sin(age*.1)*.6F;
        }
        // As asas precisam de movimento contínuo mesmo quando uma ave paira; as pernas ficam recolhidas em voo.
        for(var c:rig.cycles()){
            var p=parts.get(c.bone());if(p==null)continue;
            if(fly&&c.leg())continue;
            boolean walk=c.drive()==DRIVE_WALK;if(c.drive()==DRIVE_FLY&&!fly)continue;
            float t=walk?limb:age,amplitude=walk?movement:resting?.2F:1;
            float value=(float)Math.cos(t*c.speed()+c.phase())*c.degree()*amplitude+c.weight()*amplitude;
            if(c.invert())value=-value;
            switch(c.kind()){
                case WALK->p.pitch+=value;case SWING->p.yaw+=value;case FLAP->p.roll+=value;
                default->{float bob=(float)Math.sin(t*c.speed())*c.degree()*amplitude;p.pivotY+=c.invert()?-Math.abs(bob):bob;}
            }
        }
        float headYaw=MathHelper.clamp(yaw,-30,30)*MathHelper.RADIANS_PER_DEGREE,headPitch=MathHelper.clamp(pitch,-18,18)*MathHelper.RADIANS_PER_DEGREE+(resting?.18F:0),flap=(float)Math.sin(age*.65F)*.6F;
        for(var entry:parts.entrySet()){
            String n=entry.getKey();var p=entry.getValue();var b=bone(n);
            if(b.head()){p.yaw+=headYaw;p.pitch+=headPitch;}
            if(fly&&b.wing()&&!rig.flyBones().contains(n))p.roll+=b.side()*flap;
            if(fly&&b.leg())p.pitch+=.35F;
        }
        if(rig.cycles().isEmpty())fallback(id,parts,e,limb,movement,age);
        if(e.action()==1){
            var clip=rig.clips().get(e.ecology().attackClip());
            if(clip!=null)sample(clip,parts,e.actionAge(age-e.age)/Math.max(1,e.actionDuration())*clip.ticks());
            else strike(parts,e,age);
        }else if(e.action()==2){
            float t=Math.clamp(e.actionAge(age-e.age)/Math.max(1,e.actionDuration()),0,1);float envelope=(float)Math.sin(Math.PI*t);
            for(var entry:parts.entrySet()){
                String n=entry.getKey();var p=entry.getValue();
                if(n.contains("jaw"))p.pitch+=envelope*.4F;
                if(n.contains("arm")&&!n.contains("forearm"))p.pitch-=envelope*.7F;
                if(n.equals("body"))p.pitch-=envelope*.12F;
            }
        }else if(e.action()==3){
            var clip=rig.feeding();
            if(clip!=null)sample(clip,parts,e.actionAge(age-e.age)/Math.max(1,e.actionDuration())*clip.ticks());
            else {var head=parts.get("head");if(head!=null)head.pitch+=(float)Math.sin(Math.PI*Math.clamp(e.actionAge(age-e.age)/Math.max(1,e.actionDuration()),0,1))*.5F;}
        }
        return true;
    }
    private static void sample(Clip clip,Map<String,ModelPart> parts,float time){
        Map<String,Pose> previous=Map.of();float elapsed=0;
        for(var frame:clip.frames()){
            if(time<=elapsed+frame.ticks()){
                float t=frame.ticks()<=0?1:Math.clamp((time-elapsed)/frame.ticks(),0,1);t=t*t*(3-2*t);
                for(var entry:parts.entrySet())previous.getOrDefault(entry.getKey(),Pose.ZERO).addBlend(frame.pose().getOrDefault(entry.getKey(),Pose.ZERO),t,entry.getValue());
                return;
            }
            elapsed+=frame.ticks();previous=frame.pose();
        }
        for(var entry:parts.entrySet())previous.getOrDefault(entry.getKey(),Pose.ZERO).add(entry.getValue());
    }
    private static void strike(Map<String,ModelPart> parts,AetherCreatureEntity e,float age){
        float time=e.actionAge(age-e.age),windup=e.ecology().windup();
        float value=time<windup?-.2F*time/windup:.4F*(1-Math.clamp((time-windup)/(Math.max(1,e.actionDuration()-windup)),0,1));
        for(var entry:parts.entrySet()){
            String n=entry.getKey();var p=entry.getValue();if(n.equals("head"))p.pitch+=value;if(n.contains("jaw"))p.pitch+=Math.max(0,value)*1.5F;
            if(n.equals("body"))p.pitch-=value*.25F;
        }
    }
    private static void fallback(String id,Map<String,ModelPart> parts,AetherCreatureEntity e,float limb,float amount,float age){
        // A criatura é escolhida uma vez por chamada, não uma vez por osso.
        int kind=switch(id){case "comb_jelly"->1;case "farseer"->2;case "mimic_octopus"->3;case "rattlesnake"->4;case "mudskipper"->5;case "flutter"->6;default->0;};
        for(var entry:parts.entrySet()){
            String n=entry.getKey();var p=entry.getValue();
            if(kind==1&&n.equals("body")){float pulse=1+(float)Math.sin(age*.12)*.035F;p.xScale=pulse;p.zScale=pulse;p.yScale=2-pulse;}
            else if(kind==2){if(n.contains("arm"))p.roll+=(float)Math.sin(age*.07+n.hashCode()%7)*.07F;if(n.equals("body"))p.pivotY+=(float)Math.sin(age*.06)*.5F;}
            else if(kind==3&&n.contains("arm")){p.pitch+=(float)Math.sin(age*.09+n.hashCode()%5)*.14F;p.roll+=(float)Math.sin(age*.07+n.hashCode()%5)*.08F;}
            else if(kind==4&&(n.contains("tail")||n.contains("neck")||n.equals("body")))p.yaw+=(float)Math.sin(limb*.8+n.hashCode()%5)*amount*.24F;
            else if(kind==5){if(n.contains("fin"))p.roll+=(n.startsWith("left")?1:-1)*(float)Math.sin(limb*.8)*amount*.4F;if(n.equals("tail"))p.yaw+=(float)Math.sin(limb*.8)*amount*.3F;}
            else if(kind==6){if(n.contains("petal"))p.pitch+=(float)Math.sin(age*.15+n.hashCode()%4)*.08F;if(n.equals("body"))p.pivotY+=(float)Math.sin(age*.1)*.4F;}
            else {if(isLeg(n)||n.contains("arm"))p.pitch+=(float)Math.cos(limb*.8+(n.contains("left")||n.endsWith("l")?Math.PI:0))*amount*.45F;if(n.contains("tail"))p.yaw+=(float)Math.sin(limb*.65)*amount*.2F;}
        }
    }
    private static boolean isLeg(String n){return n.contains("leg")||n.contains("foot");}
    private static final java.util.regex.Pattern WING=java.util.regex.Pattern.compile("wing_?(?:left|right|l|r)|(?:left|right)_?wing|wing");
    private static final Set<String> FEEDING=Set.of("eat","eat_grass","groom","sniff");
    private static boolean primaryWing(String n){return WING.matcher(n).matches();}
    private static Pose readPose(JsonObject p){var v=p.getAsJsonArray("position");var r=p.getAsJsonArray("rotation");return new Pose(v.get(0).getAsFloat(),v.get(1).getAsFloat(),v.get(2).getAsFloat(),r.get(0).getAsFloat(),r.get(1).getAsFloat(),r.get(2).getAsFloat());}
    private static String key(String n){return n.toLowerCase(Locale.ROOT);}
    private static float f(JsonObject o,String k){return o.get(k).getAsFloat();}
    private static float mix(float a,float b,float t){return a+(b-a)*t;}
    private EcologyAnimations(){}
}
