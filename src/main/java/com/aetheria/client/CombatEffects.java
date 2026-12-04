package com.aetheria.client;

import com.aetheria.network.CombatEffectPayload;
import com.aetheria.client.config.ClientPreferences;
import com.aetheria.util.BossEncounterRules;
import com.aetheria.worldcontent.WorldContent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.*;
import org.joml.Vector3f;
import org.joml.Quaternionf;
import java.util.*;

/** Exibições finitas locais do cliente com malhas de feitiço planas, translúcidas e originais. */
public final class CombatEffects {
    private static final int LIMIT=192;
    private static final List<Effect> ACTIVE=new ArrayList<>();
    private static net.minecraft.client.world.ClientWorld world;
    private static int nextId=-1000000,shake;
    private static long received,created,removed;
    private record Effect(CombatEffectPayload p,long start,List<ItemDisplayEntity> models){}
    /** Malhas de exibição mais feitiços renderizados por frame (SpellFx), para que os contadores de QA vejam todo efeito ativo. */
    public static int activeDisplays(){return ACTIVE.stream().mapToInt(e->e.models.size()).sum()+SpellFx.active();}
    private static int displayCount(){return ACTIVE.stream().mapToInt(e->e.models.size()).sum();}
    public static long received(){return received;}
    public static long created(){return created;}
    public static long removed(){return removed;}
    static float intensity(){return switch(MinecraftClient.getInstance().options.getParticles().getValue()){case MINIMAL->.35F;case DECREASED->.65F;default->1F;};}
    private static int mesh(CombatEffectPayload p){if(p.shape()==12)return 10;if(p.shape()==11)return 9;if(p.shape()==10)return 8;if(p.shape()==9)return 7;if(p.shape()==8)return 6;if(p.shape()==7)return 5;if(p.shape()==6)return 4;return p.shape()==1?1:p.shape()==3||p.shape()==4?2:p.shape()==2?3:0;}
    private static int mesh(CombatEffectPayload p,int layer,int count){
        if(p.shape()==11)return layer==0?9:layer==1?3:2;
        if(p.shape()==1&&layer==count-1)return 2;
        if(p.shape()==3||p.shape()==4)return layer==0?2:layer==1?0:3;
        return mesh(p);
    }
    public static ItemStack spellStack(int shape,int color,int fade){
        var s=new ItemStack(WorldContent.AETHERITE_INGOT);
        s.set(DataComponentTypes.CUSTOM_MODEL_DATA,new CustomModelDataComponent(91000+shape*32+Math.clamp(color,0,3)*8+Math.clamp(fade,0,7)));
        return s;
    }
    public static void receive(CombatEffectPayload p){
        var c=MinecraftClient.getInstance();if(c.world==null||p.lifetime()<1||p.lifetime()>240||!Float.isFinite(p.radius())||p.radius()<0||p.radius()>48)return;
        if(world!=c.world){reset();world=c.world;}
        received++;
        if(p.shape()==13){LaserBeams.receive(p);return;}
        if(p.shape()>=SpellFx.SIGIL){SpellFx.receive(p);return;}
        if(p.warning()>0&&ACTIVE.stream().anyMatch(e->e.p.shape()==p.shape()&&e.p.from().squaredDistanceTo(p.from())<.04&&e.p.to().squaredDistanceTo(p.to())<.04&&e.p.color()==p.color()&&Math.abs(e.p.radius()-p.radius())<.05&&c.world.getTime()-e.start<e.p.warning()))return;
        int count=intensity()<.5?2:3;
        while(!ACTIVE.isEmpty()&&(displayCount()+count>LIMIT||ACTIVE.size()>=16))dispose(ACTIVE.removeFirst());
        var models=new ArrayList<ItemDisplayEntity>();
        for(int i=0;i<count;i++){
            var d=new ItemDisplayEntity(EntityType.ITEM_DISPLAY,c.world);d.setId(nextId--);
            d.setItemStack(spellStack(mesh(p,i,count),p.color(),0));
            d.setBrightness(new Brightness(15,15));d.setDisplayWidth(64);d.setDisplayHeight(32);d.setShadowRadius(0);d.setInvulnerable(true);d.noClip=true;
            // Atualizado uma vez por tick, desenhado a cada frame: o cliente interpola a forma e a posição ao longo do tick.
            d.setInterpolationDuration(1);d.setTeleportDuration(1);
            if(p.shape()==3||p.shape()==4||p.shape()==5||p.shape()==11||p.shape()==1&&i==count-1)d.setBillboardMode(DisplayEntity.BillboardMode.CENTER);
            d.setTransformation(new AffineTransformation(new Vector3f(),new Quaternionf(),new Vector3f(),new Quaternionf()));d.setPosition(p.from());c.world.addEntity(d);models.add(d);created++;
        }
        ACTIVE.add(new Effect(p,c.world.getTime(),models));
        if(p.shape()==2&&c.player!=null&&c.player.squaredDistanceTo(p.from())<144&&shakes()){shake=6;shakeScale=1;}
    }
    private static void dispose(Effect e){for(var d:e.models){d.discard();removed++;}}
    /** Um tremor de câmera mais longo, para um chefe aterrissando; respeita o movimento reduzido como qualquer outro tremor. */
    public static void quake(int ticks){quake(ticks,1);}
    /** Um tremor contínuo é uma sequência de abalos curtos; a força escala a oscilação. */
    public static void quake(int ticks,float strength){if(shakes()){shake=Math.max(shake,ticks);shakeScale=strength;}}
    /** O tremor de câmera tem opção própria, e o movimento reduzido também o silencia. */
    private static boolean shakes(){var prefs=ClientPreferences.get();return prefs.cameraShake&&!prefs.reducedMotion;}
    private static float shakeScale=1;
    public static void reset(){ACTIVE.forEach(CombatEffects::dispose);ACTIVE.clear();world=null;shake=0;}
    public static void tick(MinecraftClient c){
        if(c.world==null||c.world!=world||c.player==null||!c.player.isAlive()){reset();return;}
        if(c.isPaused())return;
        if(shake>0)shake--;
        // Só altera a coleção de entidades do cliente no tick, nunca num renderer.
        // Projéteis de chefe só existem durante um encontro, então a varredura ampla espera por um.
        if(BossMusic.engaged())for(var orb:c.world.getEntitiesByClass(com.aetheria.entity.EchoBoltEntity.class,c.player.getBoundingBox().expand(64),e->e.isAlive()&&e.getOwner() instanceof com.aetheria.expansion.RealmBossEntity)){
            var r=c.world.random;
            c.world.addParticle(SpellFx.SPARK[orb.palette()],orb.getX()+(r.nextDouble()-.5)*.25,orb.getY()+(r.nextDouble()-.5)*.25,orb.getZ()+(r.nextDouble()-.5)*.25,0,.01,0);
        }
        for(var it=ACTIVE.iterator();it.hasNext();){
            var e=it.next();int age=(int)(world.getTime()-e.start);
            if(BossEncounterRules.expired(age,e.p.lifetime(),true)){dispose(e);it.remove();continue;}
            var p=e.p;boolean reduced=ClientPreferences.get().reducedMotion;
            float envelope=Math.min(1,(age+1)/Math.min(4,p.lifetime()/3F))*Math.min(1,(p.lifetime()-age)/Math.min(6,p.lifetime()/3F));
            if((p.shape()==3||p.shape()==11)&&p.lifetime()<=4)envelope=age==0?.45F:age>=p.lifetime()-1?.3F:1F;
            if((p.shape()>=6&&p.shape()<=10||p.shape()==12)&&age<p.warning())envelope=.2F+.35F*age/Math.max(1,p.warning());
            double progress=Math.clamp((age-p.warning())/(double)Math.max(1,p.lifetime()-p.warning()),0,1);
            float turn=reduced?0:age*.035F;
            for(int i=0;i<e.models.size();i++){
                Vec3d pos=p.from();float sx,sy;Quaternionf rotation;
                if(p.shape()==12){
                    Vec3d direction=p.to().subtract(p.from()).normalize();pos=p.to().add(0,.95+i*.04,0);
                    sx=sy=2.6F*(1-i*.16F)*(reduced?1:.8F+.2F*envelope);
                    rotation=new Quaternionf().rotationTo(new Vector3f(0,0,1),direction.toVector3f()).rotateZ(turn*(i%2==0?1:-1));
                }else if(p.shape()==10){
                    Vec3d direction=p.to().subtract(p.from()).normalize();pos=p.to().add(0,1+i*.03,0);
                    sx=sy=2.8F*(1-i*.13F)*(reduced?1:.85F+.15F*envelope);
                    rotation=new Quaternionf().rotationTo(new Vector3f(0,0,1),direction.toVector3f());
                }else if(p.shape()==9){
                    pos=p.from().add(0,.12+i*.20,0);
                    sx=sy=2*Math.min(2,p.radius())*(1-i*.18F)*(reduced?1:.75F+.25F*envelope);
                    rotation=new Quaternionf().rotationX(-(float)Math.PI/2).rotateZ(turn*(i%2==0?1:-1));
                }else if(p.shape()==8){
                    Vec3d direction=p.to().subtract(p.from()).normalize();pos=p.to().add(0,.9+i*.04,0);
                    sx=sy=2.8F*(1-i*.17F)*(reduced?1:.8F+.2F*envelope);
                    rotation=new Quaternionf().rotationTo(new Vector3f(0,0,1),direction.toVector3f()).rotateZ(reduced?0:turn*(i%2==0?1:-1)*.3F);
                }else if(p.shape()==7){
                    pos=p.from().add(0,.12+i*.045,0);
                    sx=sy=2*p.radius()*(1-i*.16F)*(reduced?1:age<p.warning()?.6F:.6F+.4F*(float)progress);
                    rotation=new Quaternionf().rotationX(-(float)Math.PI/2).rotateZ(turn*(i%2==0?1:-1));
                }else if(p.shape()==6){
                    Vec3d direction=p.to().subtract(p.from()).normalize();pos=p.to().add(0,.95+i*.04,0);
                    sx=sy=Math.min(3.4F,2*p.radius())*(1-i*.14F)*(reduced?1:.8F+.2F*envelope);
                    rotation=new Quaternionf().rotationTo(new Vector3f(0,0,1),direction.toVector3f()).rotateZ((i-1)*.25F+turn);
                }else if(p.shape()==1){
                    Vec3d direction=p.to().subtract(p.from());float length=(float)direction.length();
                    if(length<.01)continue;
                    double offset=Math.min(1.2,length*.25);
                    pos=p.from().lerp(p.to(),.5+offset/(2*length));
                    sx=(float)(length-offset);sy=(p.warning()>age?.8F:3F)*(i==2?.38F:1);
                    rotation=new Quaternionf().rotationTo(new Vector3f(1,0,0),direction.toVector3f().normalize()).rotateX(i*(float)Math.PI/2);
                    if(i==e.models.size()-1){pos=p.from().add(direction.normalize().multiply(offset));sx=sy=p.warning()>age?.4F:.85F;rotation=new Quaternionf().rotateZ(turn);}
                }else if(p.shape()==3||p.shape()==4||p.shape()==5||p.shape()==11){
                    pos=p.from().lerp(p.to(),reduced?1:Math.clamp(age/(double)p.lifetime(),0,1));
                    sx=sy=(p.shape()==11?.65F:p.shape()==5?(p.radius()<2?1.4F*p.radius():3.2F):p.shape()==4?2.5F:p.radius()>=1?1.8F:1F)*(1+i*(p.shape()==5?.08F:p.shape()==11?.15F:.25F))*(reduced&&p.shape()==11?1:.7F+.3F*envelope);
                    rotation=new Quaternionf().rotateZ(turn*(i%2==0?1:-1)).rotateX(p.shape()!=5&&i==1?.9F:0).rotateY(p.shape()!=5&&i==2?1.1F:0);
                }else{
                    double radius=p.shape()==2&&!reduced?p.radius()*(.2+.8*progress):p.radius();
                    pos=pos.add(0,.10+i*.035,0);
                    sx=sy=(float)(2*radius)*(i==0?1:i==1?.82F:1.06F);
                    if(p.shape()==2)sx=sy=(float)(2*radius)*(1-i*.09F);
                    rotation=new Quaternionf().rotationX(-(float)Math.PI/2).rotateZ(turn*(i%2==0?1:-1));
                }
                var d=e.models.get(i);if(d.getPos().squaredDistanceTo(pos)>1e-8)d.updateTrackedPositionAndAngles(pos.x,pos.y,pos.z,0,0,1);
                float near=(p.shape()==3||p.shape()==4||p.shape()==11||p.shape()==5&&p.radius()<2)&&c.player.getEyePos().squaredDistanceTo(pos)<(p.shape()==11?9:2.25)?.4F:1F;
                int fade=Math.clamp((int)(7*envelope*near*intensity()*(i==0?1:.7F)),0,7);
                int id=91000+mesh(p,i,e.models.size())*32+Math.clamp(p.color(),0,3)*8+fade;
                var component=d.getItemStack().get(DataComponentTypes.CUSTOM_MODEL_DATA);
                if(component==null||component.value()!=id)d.setItemStack(spellStack(mesh(p,i,e.models.size()),p.color(),fade));
                d.setTransformation(new AffineTransformation(new Vector3f(),rotation,new Vector3f(sx,sy,1),new Quaternionf()));d.setStartInterpolation(0);
            }
        }
    }
    public static String rotationFingerprint(){return ACTIVE.stream().flatMap(e->e.models.stream()).map(d->DisplayEntity.getTransformation(d.getDataTracker()).getLeftRotation().toString()).toList().toString();}
    public static float cameraOffset(){return shake>0&&shakes()?(float)Math.sin(shake*2.4)*.16F*(shake/6F)*shakeScale*intensity():0;}
    private CombatEffects(){}
}
