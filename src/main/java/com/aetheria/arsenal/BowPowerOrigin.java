package com.aetheria.arsenal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/** Exact shot origin is saved on the arrow, so range remains correct after a world reload. */
public record BowPowerOrigin(double x,double y,double z,String dimension){
    public static final Codec<BowPowerOrigin> CODEC=RecordCodecBuilder.create(i->i.group(Codec.DOUBLE.fieldOf("x").forGetter(BowPowerOrigin::x),Codec.DOUBLE.fieldOf("y").forGetter(BowPowerOrigin::y),Codec.DOUBLE.fieldOf("z").forGetter(BowPowerOrigin::z),Codec.STRING.fieldOf("dimension").forGetter(BowPowerOrigin::dimension)).apply(i,BowPowerOrigin::new));
    public static final AttachmentType<BowPowerOrigin> ORIGIN=AttachmentRegistry.create(Arsenal.id("bow_power_origin"),b->b.persistent(CODEC));
    public static void init() { }
    public static void capture(Entity projectile){var v=projectile.getPos();projectile.setAttached(ORIGIN,new BowPowerOrigin(v.x,v.y,v.z,projectile.getWorld().getRegistryKey().getValue().toString()));}
    public Vec3d position(){return new Vec3d(x,y,z);}
}
