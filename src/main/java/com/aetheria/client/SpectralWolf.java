package com.aetheria.client;

import net.fabricmc.api.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.model.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.*;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;

/**
 * The wolf of the druid's Wolf Aspect (F2): the game's own wolf, pale and see-through, running beside whoever wears the
 * aspect for as long as it lasts. It throws its head back for the howl, then keeps the wearer's stride. Only drawn: there
 * is no creature in the world, so nothing can hit it, be blocked by it or count it.
 */
@Environment(EnvType.CLIENT)
final class SpectralWolf {
    private static final Identifier PELT=Identifier.ofVanilla("textures/entity/wolf/wolf.png");
    /** How long the opening howl lasts, in ticks. */
    private static final float HOWL=26;
    /** To the wearer's left and a step ahead: in the corner of the eye in first person, never under the crosshair. */
    private static final double SIDE=1.5,AHEAD=1.5;
    private static WolfEntityModel<WolfEntity> model;
    private static WolfEntity wolf;
    private SpectralWolf(){}
    private static int dim(int rgb,float k){return 0xFF000000|(int)(((rgb>>16)&255)*k)<<16|(int)(((rgb>>8)&255)*k)<<8|(int)((rgb&255)*k);}
    static void draw(Entity wearer,Vec3d at,Vec3d cam,int rgb,float alpha,double age,float delta,VertexConsumerProvider buffers){
        var c=MinecraftClient.getInstance();if(alpha<=.02F||c.world==null)return;
        if(model==null)model=new WolfEntityModel<>(c.getEntityModelLoader().getModelPart(EntityModelLayers.WOLF));
        if(wolf==null||wolf.getWorld()!=c.world)wolf=new WolfEntity(EntityType.WOLF,c.world);
        float yaw=wearer instanceof LivingEntity l?MathHelper.lerpAngleDegrees(delta,l.prevBodyYaw,l.bodyYaw):wearer.getYaw(delta);
        float stride=wearer instanceof LivingEntity l?l.limbAnimator.getPos(delta):0,pace=wearer instanceof LivingEntity l?Math.min(1,l.limbAnimator.getSpeed(delta)):0;
        double r=Math.toRadians(yaw);Vec3d ahead=new Vec3d(-Math.sin(r),0,Math.cos(r)),left=new Vec3d(Math.cos(r),0,Math.sin(r));
        Vec3d o=at.add(left.multiply(SIDE)).add(ahead.multiply(AHEAD)).subtract(cam);
        // The head goes up, holds through the howl and comes down again.
        float howl=(float)(age<HOWL?Math.min(1,Math.min(age/5,(HOWL-age)/6)):0);
        var m=new MatrixStack();m.translate(o.x,o.y,o.z);m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180-yaw));m.scale(-1,-1,1);m.translate(0,-1.501F,0);
        model.child=false;model.handSwingProgress=0;model.animateModel(wolf,stride,pace,delta);model.setAngles(wolf,stride,pace,(float)age,0,-48*howl);
        model.setColorMultiplier(-1);
        model.render(m,buffers.getBuffer(RenderLayer.getEntityTranslucentEmissive(PELT)),LightmapTextureManager.MAX_LIGHT_COORDINATE,OverlayTexture.DEFAULT_UV,ColorHelper.Argb.withAlpha(Math.clamp((int)(alpha*255),0,255),rgb));
        // The same shape once more as added light (that layer ignores alpha, so the colour itself is dimmed): the grey pelt alone read as a common wolf, not as a spirit.
        model.render(m,buffers.getBuffer(RenderLayer.getEyes(PELT)),LightmapTextureManager.MAX_LIGHT_COORDINATE,OverlayTexture.DEFAULT_UV,dim(rgb,alpha*.45F));
    }
}
