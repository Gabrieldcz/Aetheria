package com.aetheria.client;
import com.aetheria.character.CharacterCatalog;
import com.aetheria.character.CharacterProfile;
import com.aetheria.network.SkillCastVisualPayload;
import net.fabricmc.api.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import java.util.*;
@Environment(EnvType.CLIENT)
public final class CharacterAnimations {
    private static final Map<UUID,SkillCastVisualPayload> CASTS=new HashMap<>();
    private static long firstPersonFrames;
    private static int firstPersonDepth;
    public static void beginFirstPerson(){firstPersonDepth++;}
    public static void endFirstPerson(){firstPersonDepth=Math.max(0,firstPersonDepth-1);}
    public static long debugFirstPersonFrames(){return firstPersonFrames;}
    public static SkillCastVisualPayload debugCast(UUID player){return CASTS.get(player);}
    public static void cast(SkillCastVisualPayload p){CASTS.put(p.player(),p);}
    public static void reset(){CASTS.clear();firstPersonFrames=0;firstPersonDepth=0;}
    private record Frame(CharacterCatalog.Ability ability,float elapsed) { }
    private static Frame frame(LivingEntity e,float partial){
        var cast=CASTS.get(e.getUuid());if(cast==null)return null;float time=e.getWorld().getTime()-cast.started()+partial;
        if(time>cast.duration()||!e.isAlive()){CASTS.remove(e.getUuid());return null;}
        if(com.aetheria.client.config.ClientPreferences.get().reducedMotion||e.hasVehicle()||e.isSleeping()||e.isFallFlying()||e.isInSwimmingPose()||e.isUsingItem())return null;
        var ability=CharacterCatalog.ability(cast.ability());return ability==null?null:new Frame(ability,time);
    }
    public static boolean supportVisible(LivingEntity e,float partial){
        if(e.getMainHandStack().isOf(net.minecraft.item.Items.FILLED_MAP)||e.getOffHandStack().isOf(net.minecraft.item.Items.FILLED_MAP))return false;
        var frame=frame(e,partial);if(frame==null||com.aetheria.util.CastMotion.sample(frame.ability.effect(),frame.elapsed).weight()<=0)return false;
        return switch(com.aetheria.util.CastMotion.style(frame.ability.effect())){case MARTIAL,RITUAL,RESTORE,SUMMON,GUARD->true;default->false;};
    }
    public static void firstPerson(LivingEntity e,net.minecraft.util.Hand hand,net.minecraft.item.ItemStack held,float partial,net.minecraft.client.util.math.MatrixStack matrices){
        if(e.getMainHandStack().isOf(net.minecraft.item.Items.FILLED_MAP)||e.getOffHandStack().isOf(net.minecraft.item.Items.FILLED_MAP)||hand==net.minecraft.util.Hand.OFF_HAND&&held.isEmpty()&&!supportVisible(e,partial))return;
        var frame=frame(e,partial);if(frame==null)return;
        var pose=com.aetheria.util.CastMotion.sample(frame.ability.effect(),frame.elapsed);if(pose.weight()<=0)return;
        var view=com.aetheria.util.CastMotion.view(frame.ability.effect(),frame.elapsed,hand==net.minecraft.util.Hand.MAIN_HAND);
        var arm=hand==net.minecraft.util.Hand.MAIN_HAND?e.getMainArm():e.getMainArm().getOpposite();float mirror=arm==net.minecraft.util.Arm.LEFT?-1:1;
        matrices.translate(view.x()*mirror,view.y(),view.z());
        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotation(view.rotation().pitch()));
        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotation(view.rotation().yaw()*mirror));
        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotation(view.rotation().roll()*mirror));
        if(net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment())firstPersonFrames++;
    }
    public static void pose(LivingEntity e,PlayerEntityModel<?> m,float age){
        if(firstPersonDepth>0)return;
        var frame=frame(e,age-e.age);if(frame==null)return;var a=frame.ability;
        var pose=com.aetheria.util.CastMotion.sample(a.effect(),frame.elapsed);float weight=pose.weight();if(weight<=0)return;
        boolean left=e.getMainArm()==net.minecraft.util.Arm.LEFT;
        var main=left?m.leftArm:m.rightArm;var support=left?m.rightArm:m.leftArm;
        float mirror=left?-1:1;
        boolean aimed=com.aetheria.util.CastMotion.style(a.effect())==com.aetheria.util.CastMotion.Style.BOLT||com.aetheria.util.CastMotion.style(a.effect())==com.aetheria.util.CastMotion.Style.BOW;
        float aim=aimed?MathHelper.clamp(m.head.pitch,-.8F,.8F)*.65F:0;
        arm(main,pose.main(),mirror,weight,aim);arm(support,pose.support(),mirror,weight,aim);
        float lean=pose.torso().pitch()*weight,twist=pose.torso().yaw()*weight*mirror;
        m.body.pitch+=lean;m.body.yaw+=twist;m.body.roll+=pose.torso().roll()*weight*mirror;
        shoulder(m.rightArm,m.body,lean,twist);shoulder(m.leftArm,m.body,lean,twist);
        // Pernas: postura, investidas e o salto encolhido, somados ao ciclo de caminhada.
        var legs=pose.legs();float right=left?legs.yaw():legs.pitch(),other=left?legs.pitch():legs.yaw();
        m.rightLeg.pitch+=right*weight;m.leftLeg.pitch+=other*weight;m.rightLeg.roll+=legs.roll()*weight;m.leftLeg.roll-=legs.roll()*weight;
        // O PlayerEntityModel copia as roupas antes desta injeção no fim; mantenha cada camada sobre o seu membro.
        m.rightSleeve.copyTransform(m.rightArm);m.leftSleeve.copyTransform(m.leftArm);m.jacket.copyTransform(m.body);m.rightPants.copyTransform(m.rightLeg);m.leftPants.copyTransform(m.leftLeg);
    }
    private static void arm(net.minecraft.client.model.ModelPart arm,com.aetheria.util.CastMotion.Rotation target,float mirror,float weight,float aim){
        arm.pitch=MathHelper.lerp(weight,arm.pitch,target.pitch()+aim);arm.yaw=MathHelper.lerp(weight,arm.yaw,target.yaw()*mirror);arm.roll=MathHelper.lerp(weight,arm.roll,target.roll()*mirror);
    }
    private static void shoulder(net.minecraft.client.model.ModelPart arm,net.minecraft.client.model.ModelPart body,float lean,float twist){
        float x=arm.pivotX-body.pivotX,y=arm.pivotY-body.pivotY,z=arm.pivotZ-body.pivotZ;
        float rotatedX=MathHelper.cos(twist)*x+MathHelper.sin(twist)*z;
        float rotatedZ=-MathHelper.sin(twist)*x+MathHelper.cos(twist)*z;
        arm.pivotX=body.pivotX+rotatedX;
        arm.pivotY=body.pivotY+MathHelper.cos(lean)*y-MathHelper.sin(lean)*rotatedZ;
        arm.pivotZ=body.pivotZ+MathHelper.sin(lean)*y+MathHelper.cos(lean)*rotatedZ;
    }
    /** Ícones de habilidade, um stack por id de ícone, em vez de um novo stack e um parse de identificador por slot por frame. */
    private static final String[] SLOT_KEYS={"R","F","V","G"};
    private static final java.util.Map<String,net.minecraft.item.ItemStack> ICONS=new java.util.HashMap<>();
    /** Se os slots de habilidade são desenhados acima da hotbar (a mensagem da barra de ação então sobe por cima deles: OverlayMessageMixin). */
    public static boolean skillBarShown(MinecraftClient client){return client.player!=null&&client.world!=null&&!client.player.isSpectator()&&!client.options.hudHidden&&ClientCharacter.chosen()&&com.aetheria.client.config.ClientPreferences.get().skillBar&&!(client.currentScreen instanceof com.aetheria.client.ui.AetheriaScreen);}
    public static void hud(net.minecraft.client.gui.DrawContext c,net.minecraft.client.render.RenderTickCounter counter){
        var client=MinecraftClient.getInstance();if(!skillBarShown(client))return;int left=c.getScaledWindowWidth()/2-86,y=c.getScaledWindowHeight()-76;
        long now=client.world.getTime();var res=ClientResources.get();
        int set=ClientCharacter.set(),other=1-set;boolean pair=set==1||ClientCharacter.secondSetUsed();
        for(int i=0;i<CharacterProfile.SET;i++){int x=left+i*44,slot=set*CharacterProfile.SET+i;var a=CharacterCatalog.ability(ClientCharacter.slot(slot));int col=a==null?0xff435063:0xff000000|CharacterCatalog.vocation(a.owner()).color();
            c.fill(x,y,x+40,y+24,0xc9101721);
            if(a!=null){
                int cd=ClientCharacter.cooldown(a.id(),now);float frac=ClientCharacter.cooldownFraction(a.id(),now);
                boolean poor=(a.mana()?res.mana():res.vigor())<a.cost()*.9;
                c.drawItem(ICONS.computeIfAbsent(a.icon(),icon->new net.minecraft.item.ItemStack(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of(icon)))),x+3,y+4);
                // Varredura do cooldown: uma cortina escura que escoa para cima conforme a habilidade se recupera.
                if(cd>0){int h=Math.round(24*frac);c.fill(x,y+24-h,x+40,y+24,0xb0050a12);c.drawText(client.textRenderer,cd>=200?Integer.toString((cd+19)/20):String.format(java.util.Locale.ROOT,"%.1f",cd/20F),x+21,y+13,0xffdadfe6,true);}
                else if(poor)c.fill(x+1,y+1,x+39,y+23,a.mana()?0x553050c0:0x5530a070);
                int ready=READY.getOrDefault(slot,0L).intValue();if(cd>0)READY.put(slot,now+1);else if(ready>0&&now-ready<8){int alpha=(int)(200*(1-(now-ready)/8F));c.fill(x,y,x+40,y+24,(alpha<<24)|(col&0xffffff));}
            }
            c.drawBorder(x,y,40,24,a!=null&&ClientCharacter.cooldown(a.id(),now)==0?col:0xff435063);
            String key=AetheriaClient.skillKeyLabel(i);c.drawText(client.textRenderer,key,x+38-client.textRenderer.getWidth(key),y+3,0xffdec591,true);
            // A mesma tecla no outro conjunto: um pontinho fino sobre o slot, aceso enquanto aquela habilidade está pronta.
            var b=pair?CharacterCatalog.ability(ClientCharacter.slot(other*CharacterProfile.SET+i)):null;
            if(b!=null)c.fill(x+13,y-3,x+27,y-1,ClientCharacter.cooldown(b.id(),now)==0?0xff000000|CharacterCatalog.vocation(b.owner()).color():0xff39424f);
        }
        if(AetheriaClient.dodgeBound()){
            // Esquiva: um slot estreito que volta a encher conforme o cooldown corre, apagado quando falta vigor.
            int dx=left+176;float back=AetheriaClient.dodgeRecovered(now);boolean poor=res.vigor()<com.aetheria.util.DodgeRules.COST;
            c.fill(dx,y,dx+13,y+24,0xc9101721);
            if(back<1){int h=Math.round(22*(1-back));c.fill(dx+1,y+1,dx+12,y+1+h,0xb0050a12);}
            c.drawBorder(dx,y,13,24,back>=1&&!poor?0xff7be8b0:0xff435063);
            int tint=back>=1&&!poor?0xff7be8b0:0xff5f6b7a;
            // Duas setas: o deslize.
            for(int i=0;i<2;i++){int cx=dx+3+i*4,cy=y+5;c.fill(cx,cy,cx+1,cy+1,tint);c.fill(cx+1,cy+1,cx+2,cy+2,tint);c.fill(cx+2,cy+2,cx+3,cy+3,tint);c.fill(cx+1,cy+3,cx+2,cy+4,tint);c.fill(cx,cy+4,cx+1,cy+5,tint);}
            var m=c.getMatrices();String key=AetheriaClient.dodgeKeyLabel();m.push();m.translate(dx+6.5F,y+15,0);m.scale(.6F,.6F,1);c.drawText(client.textRenderer,key,-client.textRenderer.getWidth(key)/2,0,0xff93a3b9,false);m.pop();
        }
        if(pair){
            // Etiqueta do conjunto: qual conjunto as quatro teclas lançam e a tecla que o troca. Pisca por um instante depois de uma troca.
            int tx=left-17;long since=now-ClientCharacter.swappedAt();
            c.fill(tx,y,tx+13,y+24,0xc9101721);c.drawBorder(tx,y,13,24,since>=0&&since<8?0xffe8c46a:0xff435063);
            if(since>=0&&since<8)c.fill(tx+1,y+1,tx+12,y+23,((int)(120*(1-since/8F))<<24)|0xe8c46a);
            String tag=set==0?"I":"II";c.drawText(client.textRenderer,tag,tx+7-client.textRenderer.getWidth(tag)/2,y+3,0xffe8c46a,true);
            var m=c.getMatrices();String key=AetheriaClient.setKeyLabel();m.push();m.translate(tx+6.5F,y+15,0);m.scale(.6F,.6F,1);c.drawText(client.textRenderer,key,-client.textRenderer.getWidth(key)/2,0,0xff93a3b9,false);m.pop();
        }
    }
    private static final java.util.Map<Integer,Long> READY=new java.util.HashMap<>();
    private CharacterAnimations(){}
}
