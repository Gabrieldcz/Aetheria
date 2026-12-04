package com.aetheria.comfort;

import com.aetheria.Aetheria;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Onde o jogador caiu pela última vez. Ao renascer depois de uma morte o chat diz "Você caiu em X, Y, Z (dimensão)" e, por cinco
 * minutos de tempo de jogo ou até o jogador chegar a 4 blocos do lugar, uma pequena dica no HUD mostra a distância e uma
 * seta (client/comfort/DeathPointHud). Salvo no jogador, então a dica volta depois de reconectar.
 */
public final class DeathPoint {
    public record Point(String dimension,int x,int y,int z,long until){
        public static final Codec<Point> CODEC=RecordCodecBuilder.create(i->i.group(
            Codec.STRING.fieldOf("dimension").forGetter(Point::dimension),Codec.INT.fieldOf("x").forGetter(Point::x),
            Codec.INT.fieldOf("y").forGetter(Point::y),Codec.INT.fieldOf("z").forGetter(Point::z),Codec.LONG.fieldOf("until").forGetter(Point::until)
        ).apply(i,Point::new));
    }
    public static final AttachmentType<Point> POINT=AttachmentRegistry.<Point>create(Identifier.of(Aetheria.MOD_ID,"death_point"),b->b.persistent(Point.CODEC));

    /** Servidor para cliente: o ponto a mostrar, com {@code ticks} ticks de jogo restantes; ticks 0 apaga a dica. */
    public record HintPayload(String dimension,int x,int y,int z,int ticks) implements CustomPayload {
        public static final Id<HintPayload> ID=new Id<>(Identifier.of(Aetheria.MOD_ID,"death_point"));
        public static final PacketCodec<RegistryByteBuf,HintPayload> CODEC=PacketCodec.tuple(PacketCodecs.STRING,HintPayload::dimension,
            PacketCodecs.VAR_INT,HintPayload::x,PacketCodecs.VAR_INT,HintPayload::y,PacketCodecs.VAR_INT,HintPayload::z,PacketCodecs.VAR_INT,HintPayload::ticks,HintPayload::new);
        @Override public Id<? extends CustomPayload> getId(){return ID;}
    }
    /** A última mensagem de morte enviada a cada jogador, como texto puro (QA). */
    static final Map<UUID,String> LAST_MESSAGE=new HashMap<>();

    public static void init(){
        PayloadTypeRegistry.playS2C().register(HintPayload.ID,HintPayload.CODEC);
        ServerPlayerEvents.AFTER_RESPAWN.register((old,now,alive)->{if(!alive)fell(old,now);});
        ServerPlayerEvents.JOIN.register(p->{var pt=p.getAttached(POINT);if(pt!=null)resend(p,pt);});
        ServerTickEvents.END_SERVER_TICK.register(DeathPoint::tick);
    }

    static long now(MinecraftServer s){return s.getOverworld().getTime();}

    private static void fell(ServerPlayerEntity old,ServerPlayerEntity now){
        var at=old.getLastDeathPos();
        String dim;BlockPos pos;
        if(at.isPresent()){dim=at.get().dimension().getValue().toString();pos=at.get().pos();}
        else{dim=old.getWorld().getRegistryKey().getValue().toString();pos=old.getBlockPos();}
        record(now,dim,pos);
    }
    /** Registra uma morte em {@code pos} na {@code dim} para {@code p}, avisa o jogador e inicia a dica. */
    public static void record(ServerPlayerEntity p,String dim,BlockPos pos){
        var pt=new Point(dim,pos.getX(),pos.getY(),pos.getZ(),now(p.server)+ComfortRules.DEATH_HINT_TICKS);
        p.setAttached(POINT,pt);
        var msg=Text.translatable("death.aetheria.point",pt.x(),pt.y(),pt.z(),dimensionName(dim)).formatted(Formatting.GRAY);
        p.sendMessage(msg,false);LAST_MESSAGE.put(p.getUuid(),msg.getString());
        resend(p,pt);
    }
    public static Text dimensionName(String dim){
        return switch(dim){
            case "minecraft:overworld","minecraft:the_nether","minecraft:the_end"->Text.translatable("death.aetheria.dim."+dim.substring(dim.indexOf(':')+1));
            default->Text.literal(dim);
        };
    }
    private static void resend(ServerPlayerEntity p,Point pt){
        int left=ComfortRules.ticksLeft(now(p.server),pt.until());
        if(left<=0){p.removeAttached(POINT);return;}
        if(ServerPlayNetworking.canSend(p,HintPayload.ID))ServerPlayNetworking.send(p,new HintPayload(pt.dimension(),pt.x(),pt.y(),pt.z(),left));
    }
    private static void clear(ServerPlayerEntity p){
        p.removeAttached(POINT);
        if(ServerPlayNetworking.canSend(p,HintPayload.ID))ServerPlayNetworking.send(p,new HintPayload("",0,0,0,0));
    }

    private static void tick(MinecraftServer s){
        if(s.getTicks()%10!=0)return;
        long t=now(s);
        for(var p:s.getPlayerManager().getPlayerList()){
            var pt=p.getAttached(POINT);if(pt==null||!p.isAlive())continue;
            boolean here=p.getWorld().getRegistryKey().getValue().toString().equals(pt.dimension());
            if(ComfortRules.expired(t,pt.until())||here&&ComfortRules.near(p.getX()-(pt.x()+.5),p.getY()-pt.y(),p.getZ()-(pt.z()+.5)))clear(p);
        }
    }
    private DeathPoint(){}
}
