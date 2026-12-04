package com.aetheria.exploration;
import com.aetheria.exploration.ContractBoard.*;
import com.aetheria.stats.*;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.text.Text;
import net.minecraft.world.World;
import java.util.*;

/**
 * Os quadros de contratos da guilda: três ofertas de vila por jogador por dia do Minecraft, sorteadas de {@link ContractBoard},
 * mais três ofertas mais difíceis da capital, aceitas e entregues só dentro de Valcoroa. Um contrato fica ativo por vez;
 * a entrega consome as mercadorias, com um registro de resgates autoritativo.
 */
public final class VillageContracts {
    /** kills: progresso do contrato de abate ativo; total: contratos já concluídos (mantido entre os dias). */
    public record Data(long day,String active,int kills,List<String> claimed,int total){
        public static final Codec<Data> CODEC=RecordCodecBuilder.create(i->i.group(Codec.LONG.optionalFieldOf("day",-1L).forGetter(Data::day),Codec.STRING.optionalFieldOf("active","").forGetter(Data::active),Codec.INT.optionalFieldOf("kills",0).forGetter(Data::kills),Codec.STRING.listOf().optionalFieldOf("claimed",List.<String>of()).forGetter(Data::claimed),Codec.INT.optionalFieldOf("total",0).forGetter(Data::total)).apply(i,Data::new));
        public Data {claimed=List.copyOf(claimed);}
        Data with(String active,int kills,List<String> claimed){return new Data(day,active,kills,claimed,total);}
    }
    private static final AttachmentType<Data> DATA=AttachmentRegistry.create(Identifier.of("aetheria","village_contracts"),b->b.persistent(Data.CODEC).copyOnDeath().initializer(()->new Data(-1,"",0,List.of(),0)));
    public static Data data(ServerPlayerEntity p){long day=p.getServerWorld().getTime()/24000;var d=p.getAttachedOrCreate(DATA);if(day!=d.day()){d=new Data(day,"",0,List.of(),d.total());p.setAttached(DATA,d);}return d;}
    public static Offer offer(String id){return ContractBoard.offer(id);}
    public static List<Offer> today(ServerPlayerEntity p,Board b){return ContractBoard.daily(b,p.getServerWorld().getSeed(),data(p).day(),p.getUuid());}
    /** Estar dentro de Valcoroa (só no overworld; false enquanto a capital não tiver sido posicionada). */
    public static boolean inCapital(ServerPlayerEntity p){var w=p.getServerWorld();if(w.getRegistryKey()!=World.OVERWORLD)return false;var r=com.aetheria.city.CapitalCity.region(w);return r!=null&&ContractBoard.inside(p.getX(),p.getZ(),r.x(),r.z(),r.radius());}
    public static int progress(ServerPlayerEntity p,Offer o,Data d){return o.kill()?Math.min(o.count(),d.kills()):Math.min(o.count(),p.getInventory().count(Registries.ITEM.get(Identifier.of(o.target()))));}
    public static boolean accept(ServerPlayerEntity p,String id){var o=offer(id);if(o==null||!today(p,o.board()).contains(o))return false;if(o.board()==Board.CAPITAL&&!inCapital(p)){p.sendMessage(Text.translatable("message.aetheria.contract.capital_accept"),true);return false;}return acceptAny(p,id);}
    /** Aceita qualquer contrato conhecido, ignorando o sorteio de hoje (só para QA de desenvolvimento). */
    public static boolean acceptAny(ServerPlayerEntity p,String id){var d=data(p);var o=offer(id);if(o==null||d.claimed().contains(id)||!d.active().isEmpty())return false;p.setAttached(DATA,d.with(id,0,d.claimed()));sync(p);
        if(o.defence())p.sendMessage(Text.translatable(o.board()==Board.CAPITAL?"message.aetheria.contract.defence_capital":"message.aetheria.contract.defence").styled(s->s.withColor(0xF0B040)),false);
        return true;}
    /** Um contrato de defesa ativo ainda por fazer, e esta cidade conta para ele (o da coroa só para Valcoroa): uma horda vem na próxima noite. */
    public static boolean wantsDefence(ServerPlayerEntity p,String city){var d=data(p);var o=offer(d.active());return o!=null&&o.defence()&&d.kills()<o.count()&&(o.board()!=Board.CAPITAL||city.equals(com.aetheria.city.CapitalCity.ID));}
    /** Uma cidade mantida até a última onda (city/CityRaids): um contrato DEFEND ativo para ela está concluído. */
    public static void defended(ServerPlayerEntity p,String city){var d=data(p);var o=offer(d.active());
        if(o==null||o.kind()!=Kind.DEFEND||d.kills()>=o.count()||o.board()==Board.CAPITAL&&!city.equals(com.aetheria.city.CapitalCity.ID))return;
        p.setAttached(DATA,d.with(d.active(),o.count(),d.claimed()));sync(p);
        p.sendMessage(Text.translatable("message.aetheria.contract.defended",Text.translatableWithFallback("contract.aetheria."+o.id()+".title",o.title())).styled(s->s.withColor(0x9ED36A)),false);}
    public static boolean cancel(ServerPlayerEntity p,String id){var d=data(p);if(id.isEmpty()||!d.active().equals(id))return false;p.setAttached(DATA,d.with("",0,d.claimed()));sync(p);return true;}
    public static boolean claim(ServerPlayerEntity p,String id){var d=data(p);var o=offer(id);if(o==null||!id.equals(d.active())||d.claimed().contains(id)||progress(p,o,d)<o.count())return false;
        if(o.board()==Board.CAPITAL&&!inCapital(p)){p.sendMessage(Text.translatable("message.aetheria.contract.capital_deliver"),true);return false;}
        if(!o.kill()){var item=Registries.ITEM.get(Identifier.of(o.target()));int remaining=o.count();for(int i=0;i<p.getInventory().size()&&remaining>0;i++){var stack=p.getInventory().getStack(i);if(stack.isOf(item)){int n=Math.min(remaining,stack.getCount());stack.decrement(n);remaining-=n;}}}
        var claimed=new ArrayList<>(d.claimed());claimed.add(id);p.setAttached(DATA,new Data(d.day(),"",0,claimed,d.total()+1));
        int xp=com.aetheria.city.CityServices.applyXpBonus(p,o.xp());
        StatsService.set(p,StatsAttachment.get(p).gainXp(xp));var stack=new ItemStack(Registries.ITEM.get(Identifier.of(o.reward())),o.rewardCount());p.giveItemStack(stack);if(!stack.isEmpty())p.dropItem(stack,false);sync(p);p.sendMessage(Text.translatable("message.aetheria.contract.completed",xp),false);
        String city=com.aetheria.city.CityDiscovery.cityAt(p.getServerWorld(),p.getBlockPos());
        if(city!=null)com.aetheria.city.CityReputation.award(p.getServerWorld(),city,p,o.board()==Board.CAPITAL?15:o.defence()?12:8);
        return true;
    }
    /** Abre um quadro no cliente (a partir do diálogo de um cidadão da capital); o quadro da capital só dentro de Valcoroa. */
    public static boolean openBoard(ServerPlayerEntity p,String board){boolean capital=board.equals("capital");if(capital&&!inCapital(p))return false;var payload=payload(p);ServerPlayNetworking.send(p,payload.opening(capital?"capital":"village"));SENT.put(p,payload);return true;}
    public static void sync(ServerPlayerEntity p){SENT.put(p,send(p));}
    private static com.aetheria.network.ContractSyncPayload payload(ServerPlayerEntity p){var d=data(p);var o=offer(d.active());int progress=o==null?0:progress(p,o,d);return new com.aetheria.network.ContractSyncPayload(d.day(),d.active(),progress,d.claimed(),ContractBoard.ids(today(p,Board.VILLAGE)),ContractBoard.ids(today(p,Board.CAPITAL)),inCapital(p),d.total(),"");}
    private static com.aetheria.network.ContractSyncPayload send(ServerPlayerEntity p){var payload=payload(p);ServerPlayNetworking.send(p,payload);return payload;}
    /** A verificação periódica só envia quando o quadro realmente mudou (novo dia, itens coletados, entrada ou saída da capital). */
    private static final Map<ServerPlayerEntity,com.aetheria.network.ContractSyncPayload> SENT=new WeakHashMap<>();
    private static void syncIfChanged(ServerPlayerEntity p){var payload=payload(p);if(!payload.equals(SENT.get(p))){ServerPlayNetworking.send(p,payload);SENT.put(p,payload);}}
    public static void init(){
        PayloadTypeRegistry.playC2S().register(com.aetheria.network.ContractActionPayload.ID,com.aetheria.network.ContractActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(com.aetheria.network.ContractSyncPayload.ID,com.aetheria.network.ContractSyncPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(com.aetheria.network.ContractActionPayload.ID,(q,c)->c.server().execute(()->{var p=c.player();if(!p.isAlive()||p.isSpectator())return;boolean ok=switch(q.action()){case "accept"->accept(p,q.id());case "claim"->claim(p,q.id());case "cancel"->cancel(p,q.id());case "refresh"->true;default->false;};sync(p);if(!ok)p.sendMessage(Text.translatable("message.aetheria.contract.unavailable"),true);}));
        ServerTickEvents.END_SERVER_TICK.register(s->{if(s.getTicks()%40==0)for(var p:s.getPlayerManager().getPlayerList())syncIfChanged(p);});
        // Só os abates do próprio jogador contam (corpo a corpo, ou seus projéteis, cujo atacante é o atirador); abates de companheiros não.
        ServerLivingEntityEvents.AFTER_DEATH.register((entity,source)->{if(!(source.getAttacker() instanceof ServerPlayerEntity p))return;var d=data(p);var o=offer(d.active());if(o==null||!o.kill()||d.kills()>=o.count())return;
            var spec=com.aetheria.wildlife.CreatureCatalog.spec(entity.getType());boolean hostile=entity instanceof net.minecraft.entity.mob.HostileEntity||spec!=null&&spec.hostile();
            // Um marchador de horda conta para os contratos de invasão; os da coroa só quando a horda estava em Valcoroa.
            boolean raider=entity.getCommandTags().contains(com.aetheria.city.CityRaids.TAG)&&(o.board()!=Board.CAPITAL||entity.getCommandTags().contains(com.aetheria.city.CityRaids.TAG+"_"+com.aetheria.city.CapitalCity.ID));
            if(!ContractBoard.credits(o,Registries.ENTITY_TYPE.getId(entity.getType()).toString(),spec==null?"":spec.role(),hostile,raider))return;
            p.setAttached(DATA,d.with(d.active(),Math.min(o.count(),d.kills()+1),d.claimed()));sync(p);});
    }
    private VillageContracts(){}
}
