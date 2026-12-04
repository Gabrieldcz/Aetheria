package com.aetheria.expansion;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import java.util.List;

/**
 * A lâmina do próprio Herobrine, deixada para trás quando ele cai. Clique direito: o Passo Sombrio dele, um salto curto rumo a onde o portador
 * olha (nunca através de uma parede, nunca para dentro de uma), com a fumaça que ele deixa. Seus golpes escurecem a vista do inimigo por um momento.
 */
public final class UnwrittenBlade extends SwordItem {
    public static final int COOLDOWN=120;
    public static final double REACH=9;
    public UnwrittenBlade(){
        super(ToolMaterials.NETHERITE,new Item.Settings().fireproof().rarity(Rarity.EPIC)
            .attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.NETHERITE,5,-2.4F)));
    }
    @Override public TypedActionResult<ItemStack> use(World w,PlayerEntity p,Hand hand){
        var stack=p.getStackInHand(hand);
        if(w.isClient)return TypedActionResult.success(stack);
        Vec3d to=destination((ServerWorld)w,p);
        if(to==null){p.sendMessage(Text.translatable("item.aetheria.unwritten_blade.blocked").formatted(Formatting.DARK_GRAY),true);return TypedActionResult.fail(stack);}
        var sw=(ServerWorld)w;Vec3d from=p.getPos();
        sw.spawnParticles(ParticleTypes.LARGE_SMOKE,from.x,from.y+1,from.z,18,.3,.7,.3,.02);
        sw.spawnParticles(ParticleTypes.REVERSE_PORTAL,from.x,from.y+1,from.z,24,.3,.6,.3,.2);
        for(int i=1;i<8;i++){Vec3d at=from.lerp(to,i/8.0);sw.spawnParticles(ParticleTypes.SMOKE,at.x,at.y+1,at.z,2,.1,.3,.1,0);}
        p.requestTeleport(to.x,to.y,to.z);p.fallDistance=0;
        sw.spawnParticles(ParticleTypes.LARGE_SMOKE,to.x,to.y+.6,to.z,12,.3,.5,.3,.01);
        sw.spawnParticles(ParticleTypes.END_ROD,to.x,to.y+1,to.z,10,.3,.6,.3,.05);
        com.aetheria.registry.ModSounds.play(sw,to,"boss_blink",SoundCategory.PLAYERS,1,1.15F);
        p.getItemCooldownManager().set(this,p.isCreative()?10:COOLDOWN);
        stack.damage(1,p,LivingEntity.getSlotForHand(hand));
        return TypedActionResult.consume(stack);
    }
    /** O ponto seguro mais distante na direção do olhar, parando antes das paredes; com os pés no chão quando há chão embaixo. */
    static Vec3d destination(ServerWorld w,PlayerEntity p){
        Vec3d eye=p.getEyePos(),look=p.getRotationVec(1).multiply(1,.35,1).normalize();
        var hit=w.raycast(new RaycastContext(eye,eye.add(look.multiply(REACH)),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p));
        double reach=hit.getType()==HitResult.Type.MISS?REACH:Math.max(0,eye.distanceTo(hit.getPos())-.8);
        for(double d=reach;d>=2;d-=.5){
            Vec3d eyeAt=eye.add(look.multiply(d)),feet=eyeAt.subtract(0,p.getStandingEyeHeight(),0);
            var box=p.getBoundingBox().offset(feet.subtract(p.getPos()));
            if(!w.isSpaceEmpty(p,box))continue;
            // Assenta no chão se ele estiver perto, logo abaixo, para o passo pousar em vez de deixá-lo no ar.
            for(int drop=0;drop<3;drop++){var lower=box.offset(0,-1,0);if(!w.isSpaceEmpty(p,lower))break;box=lower;feet=feet.subtract(0,1,0);}
            return feet;
        }
        return null;
    }
    @Override public boolean postHit(ItemStack stack,LivingEntity target,LivingEntity attacker){
        if(!attacker.getWorld().isClient)target.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS,40,0),attacker);
        return super.postHit(stack,target,attacker);
    }
    @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){
        super.appendTooltip(s,c,t,type);
        t.add(Text.translatable("item.aetheria.unwritten_blade.desc").formatted(Formatting.GRAY));
        t.add(Text.translatable("item.aetheria.unwritten_blade.step",(int)REACH,COOLDOWN/20).formatted(Formatting.DARK_PURPLE));
    }
}
