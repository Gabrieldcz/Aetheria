package com.aetheria.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Transforma dentro do par push/pop vanilla, para que a câmera e a outra mão fiquem intactas. */
@Mixin(HeldItemRenderer.class)
public abstract class FirstPersonCastMixin {
    @Inject(method="renderFirstPersonItem",at=@At("HEAD"))
    private void aetheria$begin(AbstractClientPlayerEntity player,float tickDelta,float pitch,Hand hand,float swing,ItemStack item,float equip,MatrixStack matrices,VertexConsumerProvider consumers,int light,CallbackInfo ci){com.aetheria.client.CharacterAnimations.beginFirstPerson();}
    @Inject(method="renderFirstPersonItem",at=@At("RETURN"))
    private void aetheria$end(AbstractClientPlayerEntity player,float tickDelta,float pitch,Hand hand,float swing,ItemStack item,float equip,MatrixStack matrices,VertexConsumerProvider consumers,int light,CallbackInfo ci){com.aetheria.client.CharacterAnimations.endFirstPerson();}
    @Shadow private void renderArmHoldingItem(MatrixStack matrices,VertexConsumerProvider consumers,int light,float equip,float swing,net.minecraft.util.Arm arm){throw new AssertionError();}
    @Inject(method="renderFirstPersonItem",at=@At(value="INVOKE",target="Lnet/minecraft/client/util/math/MatrixStack;push()V",shift=At.Shift.AFTER,ordinal=0))
    private void aetheria$cast(AbstractClientPlayerEntity player,float tickDelta,float pitch,Hand hand,float swing,ItemStack item,float equip,MatrixStack matrices,VertexConsumerProvider consumers,int light,CallbackInfo ci){
        com.aetheria.client.CharacterAnimations.firstPerson(player,hand,item,tickDelta,matrices);
        if(hand==Hand.OFF_HAND&&item.isEmpty()&&!player.isInvisible()&&com.aetheria.client.CharacterAnimations.supportVisible(player,tickDelta))renderArmHoldingItem(matrices,consumers,light,equip,swing,player.getMainArm().getOpposite());
    }
}
