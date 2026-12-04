package com.aetheria.network;
import net.minecraft.network.*;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
/** Linha do tempo cosmética finita. Nenhuma criação de entidade ou dano é aceita vinda dos clientes.
 *  Formas (mantenha os números estáveis; prefira os auxiliares de BossEffects): malhas de exibição 0 anel, 1 linha, 2 explosão, 3 orbe
 *  de->para, 4 meteoro, 5 casca de guarda, 6-12 malhas de conjuração do jogador (paletas 0-3); 13 laser (LaserBeams); SpellFx renderizado
 *  por frame (paletas 0-7: arcano, fogo, maré, seiva, vazio, gelo, tempestade, osso): 14 sigilo (raio), 15 faixa (raio =
 *  meia largura), 16 nova (raio), 17 cone (raio = meia largura no fundo, jato que pode ser remirado), 18 vórtice, 19 pilar (to = topo),
 *  20 cometa (cai de->para depois do aviso), 21 cunha (to = ponto de alcance, raio = meio ângulo em radianos), 22 refúgio,
 *  23 ondulação (a frente corre até o raio ao longo da vida - aviso). */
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
