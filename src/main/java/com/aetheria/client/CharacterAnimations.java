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
    /** Whether the ability sockets are drawn (client/ResourceHud draws them with the vitals). */
    public static boolean skillBarShown(MinecraftClient client){return client.player!=null&&client.world!=null&&!client.player.isSpectator()&&!client.options.hudHidden&&ClientCharacter.chosen()&&com.aetheria.client.config.ClientPreferences.get().skillBar&&!(client.currentScreen instanceof com.aetheria.client.ui.AetheriaScreen);}
    private CharacterAnimations(){}
}
