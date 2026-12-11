package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.client.hud.HudAtlas;
import com.aetheria.client.hud.HudBatch;
import com.aetheria.client.ui.StateGlyphs;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector4f;
import org.lwjgl.glfw.GLFW;

/**
 * Trava de mira (estilo "Z-targeting"): uma tecla prende a camera no mob ou chefe mais proximo da mira; a mesma tecla
 * solta. Enquanto travada, a camera segue o alvo a cada quadro e WASD circula ao redor dele. Puramente cliente: so
 * gira a camera do proprio jogador, o servidor continua validando cada golpe.
 *
 * <p>Versao 2: nunca prende em aliados (o proprio jogador, companheiros de cla, mascotes e invocacoes deles, dragoes
 * domados, a montaria) nem em moradores, viajantes e personagens da historia; um movimento rapido do mouse para um
 * lado, ou a tecla de proximo alvo, passa a trava para o inimigo daquele lado; quando o alvo cai, a trava passa
 * sozinha para o proximo monstro por perto; e o quadro do alvo mostra a vida (com o trecho recem-perdido) e os estados
 * elementais que estao sobre ele.</p>
 */
@Environment(EnvType.CLIENT)
public final class LockOn {
    private static final double RANGE=24,BREAK_RANGE=32,SUCCESSOR_RANGE=14;
    private static final float MAX_ANGLE=70;
    /** Graus de giro do mouse, acumulados em cerca de um décimo de segundo, que contam como um movimento rápido para o lado. */
    private static final float FLICK=11;
    private static KeyBinding key,nextKey;
    private static LivingEntity target;
    private static int age,hidden;
    private static long lastFrame,switched;
    // O que o mouse fez desde que a câmera foi ajustada pela última vez: a própria trava gira a vista, então só o resto é a mão do jogador.
    private static float lastYaw,flick,lag=1;
    private static boolean haveYaw;
    // Posições na tela do ponto de mira e do marcador acima do alvo, projetadas com o último frame renderizado.
    private static float sx,sy,ax,ay;
    private static boolean onScreen,arrowOnScreen;
    /** The target's frame (name, bar, numbers, states) as last drawn, {x0, y0, x1, y1} in GUI pixels, or null. */
    private static float[] frame;
    public static float[] frame(){return frame;}

    public static void init(){
        key=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.lock_on",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_Z,"category.aetheria"));
        nextKey=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.lock_on_next",InputUtil.Type.MOUSE,GLFW.GLFW_MOUSE_BUTTON_5,"category.aetheria"));
        ClientTickEvents.END_CLIENT_TICK.register(LockOn::tick);
        WorldRenderEvents.START.register(LockOn::turn);
        WorldRenderEvents.LAST.register(LockOn::project);
        HudRenderCallback.EVENT.register(LockOn::hud);
    }

    public static LivingEntity target(){return target;}
    /** The locked foe as the server knows it, or -1: sent with every cast so the cast is aimed at that foe. */
    public static int targetId(){return target!=null&&target.isAlive()?target.getId():-1;}

    public static void reset(){target=null;haveYaw=false;flick=0;}

    private static void lock(MinecraftClient c,LivingEntity to,boolean chime){
        target=to;age=hidden=0;flick=0;lag=to==null?1:MathHelper.clamp(to.getHealth()/Math.max(1,to.getMaxHealth()),0,1);
        if(to!=null&&chime)c.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(),1.6F,.6F));
    }

    private static void tick(MinecraftClient c){
        while(key.wasPressed()){
            if(c.player==null||c.currentScreen!=null)continue;
            toggle(c);
        }
        while(nextKey.wasPressed()){
            if(c.player==null||c.currentScreen!=null)continue;
            if(target==null){lock(c,pick(c,RANGE,MAX_ANGLE,false,null),true);if(target==null)c.player.sendMessage(Text.translatable("message.aetheria.lock_on.none"),true);}
            else cycle(c,1,true);
        }
        if(target==null)return;
        var p=c.player;
        if(p==null||!p.isAlive()||target.getWorld()!=p.getWorld()||p.squaredDistanceTo(target)>BREAK_RANGE*BREAK_RANGE){release(c,false);return;}
        if(target.isRemoved()||!target.isAlive()){
            // A presa caiu: a trava passa para o monstro mais próximo que ainda estiver por perto, ou se solta.
            var next=pick(c,SUCCESSOR_RANGE,110,true,target);
            if(next==null)release(c,false);else lock(c,next,true);
            return;
        }
        // Um dragão domado no meio da luta, um inimigo que entrou no clã: não é mais alvo.
        if(ClientAllies.friendly(p,target)){release(c,false);return;}
        hidden=p.canSee(target)?0:hidden+1;
        if(hidden>40){release(c,false);return;}
        age++;
    }

    /** O que a tecla de trava faz: solta o alvo atual, ou pega o melhor que estiver à vista. */
    private static void toggle(MinecraftClient c){
        if(target!=null)release(c,true);
        else{
            lock(c,pick(c,RANGE,MAX_ANGLE,false,null),true);
            if(target==null)c.player.sendMessage(Text.translatable("message.aetheria.lock_on.none"),true);
        }
    }
    /** Para o driver de QA isolado: exatamente o código da tecla de trava e da tecla de próximo alvo, sem teclado. */
    public static void debugToggle(MinecraftClient c){if(c.player!=null)toggle(c);}
    public static void debugCycle(MinecraftClient c,int side){if(c.player!=null)cycle(c,side,false);}

    private static void release(MinecraftClient c,boolean sound){
        target=null;flick=0;
        if(sound)c.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(),.9F,.45F));
    }

    /** Prefere o que a mira já toca, depois o hostil mais perto do centro da vista. */
    private static LivingEntity pick(MinecraftClient c,double range,float maxAngle,boolean monstersOnly,LivingEntity except){
        var p=c.player;
        if(!monstersOnly&&c.targetedEntity instanceof LivingEntity l&&l!=except&&valid(p,l))return l;
        Vec3d eye=p.getEyePos(),look=p.getRotationVec(1);
        LivingEntity best=null;double bestScore=Double.MAX_VALUE;
        for(Entity e:c.world.getOtherEntities(p,p.getBoundingBox().expand(range))){
            if(!(e instanceof LivingEntity l)||l==except||monstersOnly&&!(l instanceof Monster)||!valid(p,l))continue;
            Vec3d to=aim(l,1).subtract(eye);double dist=to.length();
            if(dist>range)continue;
            double angle=Math.toDegrees(Math.acos(MathHelper.clamp(to.normalize().dotProduct(look),-1,1)));
            if(angle>maxAngle)continue;
            double score=angle+dist*1.5-(l instanceof Monster?20:0)-(l.getMaxHealth()>=100?25:0);
            if(score<bestScore){bestScore=score;best=l;}
        }
        return best;
    }

    /**
     * Passa a trava para o alvo válido mais próximo de um lado do atual (lado +1 = para a direita, conforme o mouse
     * se move). Com {@code wrap}, quando acabam os alvos daquele lado, recomeça pela ponta mais distante do outro.
     */
    private static void cycle(MinecraftClient c,int side,boolean wrap){
        var p=c.player;if(p==null||target==null)return;
        Vec3d eye=p.getEyePos();double base=yawTo(aim(target,1).subtract(eye));
        LivingEntity best=null,far=null;double bestScore=Double.MAX_VALUE,farDelta=0;
        for(Entity e:c.world.getOtherEntities(p,p.getBoundingBox().expand(RANGE))){
            if(!(e instanceof LivingEntity l)||l==target||!valid(p,l))continue;
            Vec3d to=aim(l,1).subtract(eye);double dist=to.length();if(dist>RANGE)continue;
            double delta=MathHelper.wrapDegrees(yawTo(to)-base)*side;
            if(delta>1&&delta<=120){double score=delta+dist*.6;if(score<bestScore){bestScore=score;best=l;}}
            else if(wrap&&delta<farDelta){farDelta=delta;far=l;}
        }
        if(best==null)best=far;
        if(best==null)return;
        lock(c,best,false);
        c.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(),1.9F,.4F));
    }
    private static double yawTo(Vec3d to){return Math.toDegrees(MathHelper.atan2(to.z,to.x))-90;}

    /** Um inimigo que vale a trava: vivo, visível, à vista, e que não seja aliado, montaria nem um dos transeuntes do mundo. */
    private static boolean valid(net.minecraft.entity.player.PlayerEntity p,LivingEntity l){
        return l.isAlive()&&!l.isInvisible()&&!(l instanceof ArmorStandEntity)&&!l.isSpectator()&&l!=p.getVehicle()
            &&!ClientAllies.friendly(p,l)&&!ClientAllies.bystander(l)&&p.canSee(l);
    }

    /** Mira no meio do corpo: os olhos de chefes altos jogariam a vista para o céu de perto. */
    private static Vec3d aim(LivingEntity l,float delta){
        return l.getLerpedPos(delta).add(0,l.getHeight()*.55,0);
    }

    private static void turn(WorldRenderContext ctx){
        long now=Util.getMeasuringTimeNano();
        float dt=lastFrame==0?0:Math.min(.1F,(now-lastFrame)/1e9F);
        lastFrame=now;
        var c=MinecraftClient.getInstance();var p=c.player;
        if(target==null||p==null||c.currentScreen!=null||c.isPaused()){haveYaw=false;return;}
        // A mão do próprio jogador no mouse desde o último frame: uma varrida rápida para um lado pede o inimigo daquele lado.
        if(haveYaw&&ClientPreferences.get().lockOnFlick){
            flick=flick*(float)Math.exp(-dt*9)+MathHelper.wrapDegrees(p.getYaw()-lastYaw);
            if(Math.abs(flick)>FLICK&&now-switched>350_000_000L){int side=flick>0?1:-1;flick=0;switched=now;cycle(c,side,false);}
        }
        float delta=ctx.tickCounter().getTickDelta(true);
        Vec3d to=aim(target,delta).subtract(p.getCameraPosVec(delta));
        double flat=Math.sqrt(to.x*to.x+to.z*to.z);
        // Em terceira pessoa a câmera fica na mesma linha atrás do jogador, então o corpo esconderia o alvo: olhar
        // um pouco para baixo para erguer a vista por cima do ombro (a retícula segue a projeção real).
        float over=c.options.getPerspective().isFirstPerson()?0:12;
        float yaw=(float)Math.toDegrees(MathHelper.atan2(to.z,to.x))-90,pitch=MathHelper.clamp((float)-Math.toDegrees(MathHelper.atan2(to.y,flat))+over,-70,70);
        // Aproximar suavemente do alvo; rápido o bastante para manter no quadro um chefe que avança, suave o bastante para parecer movimento de câmera.
        float k=1-(float)Math.exp(-dt*(age<6?9:14));
        float dYaw=MathHelper.wrapDegrees(yaw-p.getYaw())*k,dPitch=(pitch-p.getPitch())*k;
        // changeLookDirection move também a rotação anterior, então o giro não se espalha pela interpolação do tick.
        p.changeLookDirection(dYaw/.15,dPitch/.15);
        lastYaw=p.getYaw();haveYaw=true;
        // O trecho pálido da barra de vida que fica para trás depois de um golpe.
        float hp=MathHelper.clamp(target.getHealth()/Math.max(1,target.getMaxHealth()),0,1);
        lag=lag<hp?hp:Math.max(hp,lag-dt*.45F);
    }

    private static void project(WorldRenderContext ctx){
        onScreen=arrowOnScreen=false;
        if(target==null)return;
        var c=MinecraftClient.getInstance();
        float delta=ctx.tickCounter().getTickDelta(true);
        Vec3d cam=ctx.camera().getPos(),mid=aim(target,delta).subtract(cam);
        Vec3d top=target.getLerpedPos(delta).add(0,target.getHeight()+.45+.12*MathHelper.sin((age+delta)*.25F),0).subtract(cam);
        float w=c.getWindow().getScaledWidth(),h=c.getWindow().getScaledHeight();
        float[] s=screen(ctx,mid,w,h);
        if(s!=null){onScreen=true;sx=s[0];sy=s[1];}
        s=screen(ctx,top,w,h);
        if(s!=null){arrowOnScreen=true;ax=s[0];ay=s[1];}
    }

    private static float[] screen(WorldRenderContext ctx,Vec3d rel,float w,float h){
        var v=new Vector4f((float)rel.x,(float)rel.y,(float)rel.z,1);
        ctx.positionMatrix().transform(v);
        ctx.projectionMatrix().transform(v);
        if(v.w<=.05F)return null;
        return new float[]{(v.x/v.w+1)*.5F*w,(1-v.y/v.w)*.5F*h};
    }

    private static final HudAtlas.Sprite RETICLE=HudAtlas.get("reticle"),MARKER=HudAtlas.get("marker"),BAR_TRACK=HudAtlas.get("bar_track"),BAR_FILL=HudAtlas.get("bar_fill"),STATE_BACK=HudAtlas.get("state_back");
    private static void hud(DrawContext g,RenderTickCounter counter){
        var c=MinecraftClient.getInstance();frame=null;
        if(target==null||c.options.hudHidden||c.world==null)return;
        float delta=counter.getTickDelta(true),t=age+delta;
        boolean boss=target.getMaxHealth()>=100;
        int color=boss?0xFFFF5A3C:0xFFFFD24A;
        float alpha=Math.clamp(ClientPreferences.get().opacity,.4F,1);int tone=HudBatch.alpha(0xFFFFFFFF,alpha),tint=HudBatch.alpha(color,alpha);
        var b=HudBatch.shared();b.begin(g);var font=c.textRenderer;
        if(onScreen){
            // Four corners close in on lock, then turn slowly around the aim point.
            float in=Math.min(1,t/5);in=1-(1-in)*(1-in);
            float r=MathHelper.lerp(in,30,boss?15:12)+(ClientPreferences.get().reducedMotion?0:MathHelper.sin(t*.3F)*.8F),turn=ClientPreferences.get().reducedMotion?0:t*2.5F;
            for(int i=0;i<4;i++){
                float a=(turn+i*90)*MathHelper.RADIANS_PER_DEGREE,cos=MathHelper.cos(a),sin=MathHelper.sin(a),d=(r-6.4F)*.7071F;
                b.turned(RETICLE,sx+d*(-cos+sin),sy+d*(-sin-cos),boss?1.15F:1,turn+i*90,tint);
            }
        }
        if(arrowOnScreen||onScreen){
            // O quadro do alvo fica acima do marcador da cabeça, longe do corpo; a retícula pode sair da tela por um instante.
            var states=ComboStateMarkers.active(target.getId(),c.world.getTime());
            float x=Math.round(arrowOnScreen?ax:sx),y=arrowOnScreen?Math.round(ay)-(states.isEmpty()?39:53):Math.round(sy)+24;
            b.text(font,target.getDisplayName().asOrderedText(),x,y,1,1,tint,true);
            float hp=MathHelper.clamp(target.getHealth()/Math.max(1,target.getMaxHealth()),0,1);
            float length=boss?92:68;
            // O que os últimos golpes tiraram, ainda pálido por um momento, e depois a vida que resta.
            b.bar(BAR_TRACK,BAR_FILL,x,y+13.5F,length,1,hp,Math.max(hp,lag),tint,HudBatch.alpha(0xFFF2E6C4,alpha),tone);
            if(boss)for(int q=1;q<4;q++){float qx=x-(length/2-1.3F)+(length-2.6F)*q/4;b.fill(qx-.5F,y+11.75F,qx+.5F,y+15.25F,HudBatch.alpha(0xFF000000,alpha*.45F));}
            boolean numbers=ClientPreferences.get().numbers;
            float half=Math.max(length,font.getWidth(target.getDisplayName()))/2+3;
            frame=new float[]{x-half,y-3,x+half,y+(states.isEmpty()?(numbers?27:18):(numbers?33:26)+8)};
            if(numbers)b.text(font,Math.round(target.getHealth())+" / "+Math.round(target.getMaxHealth()),x,y+19,.65F,1,HudBatch.alpha(0xFFE8E2D4,alpha),true);
            // One emblem per elemental state on it, ringed by the time it has left.
            if(!states.isEmpty()){
                float row=y+(numbers?33:26),gx=x-(states.size()-1)*6.5F;
                for(var st:states){
                    int rgb=HudBatch.alpha(0xFF000000|st.state().color,alpha);
                    b.draw(STATE_BACK,gx,row,1,HudBatch.alpha(0xFF707070,alpha));
                    b.sweep(STATE_BACK,gx,row,1,0,360*MathHelper.clamp(st.ticksLeft()/100F,0,1),4.5F,6.2F,rgb,false);
                    b.draw(com.aetheria.client.ui.StateGlyphs.sprite(st.state()),gx,row,.72F,tone);
                    gx+=13;
                }
            }
        }
        // A small marker floating above the target, like a fairy pointing the way.
        if(arrowOnScreen)b.draw(MARKER,Math.round(ax),Math.round(ay)-5,1,tint);
        b.finish();
    }

    private LockOn(){}
}
