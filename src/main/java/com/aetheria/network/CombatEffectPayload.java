package com.aetheria.network;
import net.minecraft.network.*;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
/** Finite cosmetic timeline. No entity creation or damage is accepted from clients.
 *  Shapes (keep the numbers stable; prefer the BossEffects helpers): display meshes 0 ring, 1 line, 2 burst, 3 orb
 *  from->to, 4 meteor, 5 guard shell, 6-12 player cast meshes (palettes 0-3); 13 laser (LaserBeams); frame-rendered
 *  SpellFx (palettes 0-7: arcane, fire, tide, sap, void, frost, storm, bone): 14 sigil (radius), 15 lane (radius =
 *  half width), 16 nova (radius), 17 cone (radius = far half width, re-aimable stream), 18 vortex, 19 pillar (to = top),
 *  20 comet (falls from->to after warning), 21 wedge (to = reach point, radius = half angle in radians), 22 refuge,
 *  23 ripple (front runs out to radius over lifetime - warning). */
public record CombatEffectPayload(int shape,Vec3d from,Vec3d to,float radius,int color,int warning,int lifetime) implements CustomPayload {
    public static final Id<CombatEffectPayload> ID=new Id<>(Identifier.of("aetheria","combat_effect"));
    public static final PacketCodec<RegistryByteBuf,CombatEffectPayload> CODEC=PacketCodec.of((p,b)->{
        b.writeVarInt(p.shape);b.writeDouble(p.from.x);b.writeDouble(p.from.y);b.writeDouble(p.from.z);b.writeDouble(p.to.x);b.writeDouble(p.to.y);b.writeDouble(p.to.z);b.writeFloat(p.radius);b.writeInt(p.color);b.writeVarInt(p.warning);b.writeVarInt(p.lifetime);
    },b->new CombatEffectPayload(b.readVarInt(),new Vec3d(b.readDouble(),b.readDouble(),b.readDouble()),new Vec3d(b.readDouble(),b.readDouble(),b.readDouble()),b.readFloat(),b.readInt(),b.readVarInt(),b.readVarInt()));
    public static void send(net.minecraft.server.world.ServerWorld w,int shape,Vec3d a,Vec3d b,double radius,int color,int warning,int lifetime){
        var packet=new CombatEffectPayload(shape,a,b,(float)radius,color,warning,lifetime);
        for(var p:w.getPlayers(p->p.squaredDistanceTo(a)<64*64))if(net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p,ID))net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p,packet);
    }
    @Override public Id<? extends CustomPayload> getId(){return ID;}
}
