package com.aetheria.exploration;
import java.util.*;

/**
 * O acervo de contratos da guilda e os quadros diários sorteados dele. Regras puras (sem acesso ao mundo): o servidor e o
 * cliente leem as ofertas daqui, e o sorteio diário depende só de (semente do mundo, dia, jogador), então um quadro fica
 * estável durante todo o dia do Minecraft e idêntico dos dois lados.
 */
public final class ContractBoard {
    public enum Board{VILLAGE,CAPITAL}
    /**
     * HUNT: qualquer hostil; SLAY: um id de entidade (vanilla ou aetheria:creature); ROLE: um papel de criatura do mod (elite); DELIVER:
     * itens entregues; RAID: marchadores de uma horda atacando uma cidade (city/CityRaids); DEFEND: uma cidade mantida até a última onda.
     */
    public enum Kind{HUNT,SLAY,ROLE,DELIVER,RAID,DEFEND}
    public record Offer(String id,Board board,Kind kind,String title,String description,String target,int count,int xp,String reward,int rewardCount){
        public boolean kill(){return kind!=Kind.DELIVER;}
        /** O item desenhado no cartão: as mercadorias, o ovo de spawn da presa ou uma arma para caçadas abertas. */
        public String icon(){return switch(kind){case DELIVER->target;case SLAY->target+"_spawn_egg";case ROLE->"minecraft:netherite_sword";case HUNT->board==Board.CAPITAL?"minecraft:diamond_sword":"minecraft:iron_sword";case RAID->"minecraft:bow";case DEFEND->"minecraft:bell";};}
        /** Defesa de uma cidade: o guarda traz uma horda até as muralhas na próxima noite em que o jogador estiver perto delas. */
        public boolean defence(){return kind==Kind.RAID||kind==Kind.DEFEND;}
    }
    public static final int SIZE=3;
    private static Offer v(String id,Kind k,String title,String desc,String target,int count,int xp,String reward,int n){return new Offer(id,Board.VILLAGE,k,title,desc,target,count,xp,reward,n);}
    private static Offer c(String id,Kind k,String title,String desc,String target,int count,int xp,String reward,int n){return new Offer(id,Board.CAPITAL,k,title,desc,target,count,xp,reward,n);}
    public static final List<Offer> VILLAGE=List.of(
        v("watch",Kind.HUNT,"Vigília dos caminhos","Derrote cinco hostis para proteger os viajantes.","",5,180,"aetheria:aetherite_ingot",2),
        v("night_patrol",Kind.HUNT,"Ronda noturna","Derrote doze hostis antes que cheguem às cercas da vila.","",12,320,"minecraft:emerald",8),
        v("graveyard",Kind.SLAY,"Descanso dos mortos","Derrote oito zumbis que rondam os campos à noite.","minecraft:zombie",8,200,"minecraft:emerald",5),
        v("bone_rattle",Kind.SLAY,"Ossos que chacoalham","Derrote seis esqueletos que flecham os pastores.","minecraft:skeleton",6,200,"minecraft:emerald",5),
        v("web_clearing",Kind.SLAY,"Teias no celeiro","Derrote seis aranhas que infestam os celeiros.","minecraft:spider",6,190,"minecraft:emerald",4),
        v("powder_keg",Kind.SLAY,"Barril de pólvora","Derrote quatro creepers antes que derrubem as casas.","minecraft:creeper",4,240,"aetheria:topaz",1),
        v("crypt_ghouls",Kind.SLAY,"Criptas inquietas","Derrote três Carniçais das Criptas nas cavernas.","aetheria:crypt_ghoul",3,260,"aetheria:sapphire",1),
        v("root_scuttlers",Kind.SLAY,"Raízes venenosas","Derrote quatro Rastejantes das Raízes nos pântanos.","aetheria:root_scuttler",4,240,"aetheria:herbal_antidote",2),
        v("cockatrices",Kind.SLAY,"Olhar de pedra","Derrote três Cocatrizes dos Espinhos na savana.","aetheria:thorn_cockatrice",3,260,"aetheria:ruby",1),
        v("frost_beasts",Kind.SLAY,"Fome do inverno","Derrote três Feras da Geada nas terras nevadas.","aetheria:frost_beast",3,260,"aetheria:embersteel_ingot",1),
        v("moss_trolls",Kind.SLAY,"Ponte do troll","Derrote dois Trolls Musgosos que cobram pedágio na floresta.","aetheria:moss_troll",2,280,"aetheria:aetherite_ingot",3),
        v("supplies",Kind.DELIVER,"Suprimentos da vila","Entregue 24 trigos para abastecer a hospedaria.","minecraft:wheat",24,130,"minecraft:emerald",4),
        v("coast",Kind.DELIVER,"Estudos costeiros","Entregue 16 algas para os estudos do cartógrafo.","minecraft:kelp",16,120,"minecraft:prismarine_shard",8),
        v("lumber",Kind.DELIVER,"Madeira para o inverno","Entregue 32 toras de carvalho para a carpintaria.","minecraft:oak_log",32,110,"minecraft:emerald",4),
        v("smithy",Kind.DELIVER,"Encomenda do ferreiro","Entregue 12 barras de ferro para a forja da vila.","minecraft:iron_ingot",12,180,"aetheria:aetherite_ingot",2),
        v("raw_aetherite",Kind.DELIVER,"Veio de aetherita","Entregue seis aetheritas brutas para o fundidor.","aetheria:raw_aetherite",6,160,"minecraft:emerald",6),
        v("herbalist",Kind.DELIVER,"Cesto da curandeira","Entregue 16 bagas doces para os unguentos da curandeira.","minecraft:sweet_berries",16,120,"aetheria:herbal_antidote",2),
        v("tannery",Kind.DELIVER,"Couro para o curtume","Entregue dez couros para as selas da estrebaria.","minecraft:leather",10,140,"minecraft:emerald",4),
        v("wall_archers",Kind.RAID,"Flechas na muralha","Derrote seis atacantes de uma horda que marche contra a cidade. Fique perto das muralhas ao anoitecer: eles virão.","",6,300,"aetheria:topaz",1),
        v("hold_the_gate",Kind.DEFEND,"Segurar o portão","Ajude uma cidade a resistir a um ataque noturno até a última onda cair.","",1,420,"aetheria:ruby",1));
    public static final List<Offer> CAPITAL=List.of(
        c("royal_hunt",Kind.ROLE,"Caçada real","A coroa paga por um troféu: derrote uma criatura de elite.","elite",1,900,"aetheria:ruby",4),
        c("cyclops",Kind.SLAY,"O olho da montanha","Derrote um Ciclope Rúnico nas montanhas.","aetheria:runic_cyclops",1,800,"aetheria:sapphire_pickaxe",1),
        c("ember_drake",Kind.SLAY,"Brasas nas planícies","Derrote um Draco de Brasa nas terras áridas.","aetheria:ember_drake",1,950,"aetheria:ruby_sword",1),
        c("wraiths",Kind.SLAY,"Lanternas apagadas","Derrote cinco Espectros da Lanterna nas cavernas.","aetheria:lantern_wraith",5,600,"aetheria:sapphire",3),
        c("tide_serpents",Kind.SLAY,"Rotas marítimas","Derrote três Serpentes das Marés que afundam os navios da coroa.","aetheria:tide_serpent",3,650,"aetheria:sapphire",2),
        c("legion",Kind.HUNT,"Muralha da capital","Derrote trinta hostis para a Guarda de Valcoroa.","",30,700,"aetheria:topaz",4),
        c("armory",Kind.DELIVER,"Arsenal real","Entregue 24 barras de ferro para o arsenal da Guarda.","minecraft:iron_ingot",24,500,"aetheria:embersteel_ingot",4),
        c("jeweler",Kind.DELIVER,"Encomenda do joalheiro","Entregue quatro diamantes ao joalheiro da coroa.","minecraft:diamond",4,600,"aetheria:ruby",3),
        c("treasury",Kind.DELIVER,"Tesouro da coroa","Entregue quatro blocos de ouro ao tesoureiro.","minecraft:gold_block",4,550,"aetheria:topaz_bow",1),
        c("foundry",Kind.DELIVER,"Fundição real","Entregue oito aços de brasa brutos à fundição real.","aetheria:raw_embersteel",8,500,"aetheria:topaz",3),
        c("crown_walls",Kind.DEFEND,"Muralhas da coroa","Defenda Valcoroa de um ataque noturno até a última onda cair.","",1,1000,"aetheria:sapphire",3),
        c("royal_archers",Kind.RAID,"Arqueiros do rei","Derrote dezesseis atacantes das hordas que sitiam Valcoroa.","",16,800,"aetheria:ruby",2));
    public static final List<Offer> ALL;
    private static final Map<String,Offer> BY_ID=new LinkedHashMap<>();
    static{var all=new ArrayList<Offer>(VILLAGE);all.addAll(CAPITAL);ALL=List.copyOf(all);for(var o:ALL)if(BY_ID.put(o.id(),o)!=null)throw new IllegalStateException("duplicate contract "+o.id());}
    public static Offer offer(String id){return id==null?null:BY_ID.get(id);}
    public static List<Offer> pool(Board b){return b==Board.CAPITAL?CAPITAL:VILLAGE;}

    /** As três ofertas de hoje para este jogador: uma de abate, uma de entrega e mais uma de qualquer tipo, todas distintas. */
    public static List<Offer> daily(Board b,long worldSeed,long day,UUID player){
        var rng=new Random(mix(worldSeed,day,player,b.ordinal()));var pool=new ArrayList<>(pool(b));Collections.shuffle(pool,rng);
        var out=new ArrayList<Offer>(SIZE);
        pool.stream().filter(Offer::kill).findFirst().ifPresent(out::add);
        pool.stream().filter(o->!o.kill()).findFirst().ifPresent(out::add);
        for(var o:pool){if(out.size()>=SIZE)break;if(!out.contains(o))out.add(o);}
        Collections.shuffle(out,rng);return List.copyOf(out);
    }
    public static List<String> ids(List<Offer> offers){return offers.stream().map(Offer::id).toList();}
    private static long mix(long seed,long day,UUID p,int salt){
        long h=seed*0x9E3779B97F4A7C15L+day*0xC2B2AE3D27D4EB4FL+salt*0x165667B19E3779F9L;
        h^=p.getMostSignificantBits()*0xD6E8FEB86659FD93L;h^=Long.rotateLeft(p.getLeastSignificantBits(),29);
        h^=h>>>33;h*=0xFF51AFD7ED558CCDL;h^=h>>>33;return h;
    }

    /** Se um abate conta para o contrato ativo: id da entidade como registrado, papel de criatura do mod ("" para vanilla). */
    public static boolean credits(Offer o,String entityId,String role,boolean hostile){return credits(o,entityId,role,hostile,false);}
    /** `raider`: o abate foi de alguém de uma horda atacando uma cidade (city/CityRaids); um contrato DEFEND nunca é creditado por abate. */
    public static boolean credits(Offer o,String entityId,String role,boolean hostile,boolean raider){
        if(o==null)return false;
        return switch(o.kind()){case HUNT->hostile;case SLAY->o.target().equals(entityId);case ROLE->o.target().equals(role);case RAID->raider;case DELIVER,DEFEND->false;};
    }
    /** Dentro das muralhas de uma cidade no mapa (com uma pequena folga além do raio para que os guardas junto ao portão ainda contem). */
    public static boolean inside(double x,double z,int cx,int cz,int radius){double dx=x-cx,dz=z-cz;double r=radius+16;return dx*dx+dz*dz<=r*r;}
    private ContractBoard(){}
}
