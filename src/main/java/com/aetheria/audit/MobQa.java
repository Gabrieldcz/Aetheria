package com.aetheria.audit;

import com.aetheria.Aetheria;
import com.aetheria.util.AiActivation;
import com.aetheria.util.HazardZones;
import com.aetheria.util.MobSense;
import com.aetheria.worldcontent.ElementalTerrainService;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.*;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * {@code /aetheria mobqa [raio]} (operadores): observa todo mob em volta de quem chamou por três segundos e informa os
 * que queriam ir a algum lugar e não foram a lugar nenhum, com o que a própria IA do mob lê do local: o obstáculo à
 * frente, se o caminho chega ao alvo, uma parede conjurada ou uma poça de perigo por perto, se ele estava rodando
 * em ticks reduzidos (dormentes). Mobs presos brilham por dez segundos para serem encontrados. As mesmas linhas vão para o log.
 */
public final class MobQa {
    private record Watch(UUID player,RegistryKey<World> world,long end,Map<Integer,Vec3d> start,int radius){}
    private static final List<Watch> WATCHES=new ArrayList<>();
    private static final int TICKS=60;
    public static void init(){
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2)).then(literal("mobqa")
            .executes(c->start(c.getSource().getPlayerOrThrow(),32))
            .then(argument("raio",IntegerArgumentType.integer(4,96)).executes(c->start(c.getSource().getPlayerOrThrow(),IntegerArgumentType.getInteger(c,"raio")))))));
        ServerTickEvents.END_SERVER_TICK.register(MobQa::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(s->WATCHES.clear());
    }
    private static int start(ServerPlayerEntity p,int radius){
        var w=p.getServerWorld();var start=new HashMap<Integer,Vec3d>();
        for(var m:w.getEntitiesByClass(MobEntity.class,p.getBoundingBox().expand(radius),MobEntity::isAlive))start.put(m.getId(),m.getPos());
        WATCHES.removeIf(x->x.player().equals(p.getUuid()));
        WATCHES.add(new Watch(p.getUuid(),w.getRegistryKey(),w.getTime()+TICKS,start,radius));
        p.sendMessage(Text.literal("[mobqa] observando "+start.size()+" mobs em "+radius+" blocos por "+TICKS/20+" s..."),false);
        return start.size();
    }
    private static void tick(MinecraftServer server){
        if(WATCHES.isEmpty())return;
        for(var it=WATCHES.iterator();it.hasNext();){
            var watch=it.next();var p=server.getPlayerManager().getPlayer(watch.player());
            if(p==null||p.getWorld().getRegistryKey()!=watch.world()){it.remove();continue;}
            if(p.getServerWorld().getTime()<watch.end())continue;
            it.remove();report(p,watch);
        }
    }
    private static void report(ServerPlayerEntity p,Watch watch){
        var w=p.getServerWorld();int seen=0,busy=0,stuck=0;var lines=new ArrayList<String>();
        for(var e:watch.start().entrySet()){
            if(!(w.getEntityById(e.getKey()) instanceof MobEntity m)||!m.isAlive())continue;
            seen++;
            var target=m.getTarget();var nav=m.getNavigation();var path=nav.getCurrentPath();
            boolean wants=target!=null||!nav.isIdle();if(!wants)continue;
            busy++;
            double moved=m.getPos().distanceTo(e.getValue());
            // Ao alcance do alvo, um mob está lutando, não preso.
            boolean engaged=target!=null&&m.squaredDistanceTo(target)<Math.pow(m.getWidth()+target.getWidth()+2.5,2);
            if(moved>=.6||engaged)continue;
            stuck++;
            Vec3d dir=target!=null?target.getPos().subtract(m.getPos()):Vec3d.fromPolar(0,m.getYaw());
            var zone=HazardZones.at(w,m.getX(),m.getY(),m.getZ(),m.getWidth()/2);
            var wall=target==null?null:MobSense.conjuredBetween(m,target.getPos(),4);
            String line=String.format(Locale.ROOT,"%s #%d em (%.1f, %.1f, %.1f): andou %.2f em %d ticks; alvo=%s%s; rota=%s; à frente=%s%s%s; chão=%s água=%s lava=%s; ia_reduzida=%s",
                Registries.ENTITY_TYPE.getId(m.getType()),m.getId(),m.getX(),m.getY(),m.getZ(),moved,TICKS,
                target==null?"nenhum":Registries.ENTITY_TYPE.getId(target.getType()).getPath(),
                target==null?"":String.format(Locale.ROOT," a %.1f (dy %.1f, vê=%s)",m.distanceTo(target),target.getY()-m.getY(),m.getVisibilityCache().canSee(target)),
                path==null?"nenhuma":path.getLength()+" nós, chega="+path.reachesTarget(),
                MobSense.ahead(m,dir.x,dir.z),wall==null?"":" muro conjurado em "+wall.toShortString(),zone==null?"":" zona de perigo r="+zone.radius(),
                m.isOnGround(),m.isTouchingWater(),m.isInLava(),AiActivation.dormant(m));
            lines.add(line);
            m.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING,200,0,false,false));
        }
        String summary="[mobqa] "+seen+" mobs, "+busy+" com alvo ou rota, "+stuck+" TRAVADO(S). Muros/blocos elementais ativos: "+ElementalTerrainService.active()+"; zonas de perigo: "+HazardZones.size()+".";
        p.sendMessage(Text.literal(summary).formatted(stuck==0?Formatting.GREEN:Formatting.YELLOW),false);Aetheria.LOGGER.info(summary);
        for(int i=0;i<lines.size();i++){
            Aetheria.LOGGER.info("[mobqa] {}",lines.get(i));
            if(i<8)p.sendMessage(Text.literal(" • "+lines.get(i)).formatted(Formatting.GRAY),false);
        }
        if(lines.size()>8)p.sendMessage(Text.literal(" … e mais "+(lines.size()-8)+" no log do servidor."),false);
    }
    private MobQa(){}
}
