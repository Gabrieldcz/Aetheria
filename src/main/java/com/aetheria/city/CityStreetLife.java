package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.dialogue.DialogueService;
import com.aetheria.dialogue.DialogueService.Choice;
import com.aetheria.dialogue.DialogueService.Node;
import com.aetheria.entity.CitizenEntity;
import com.aetheria.entity.ModEntities;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import com.aetheria.city.CitizenSchedule.Activity;
import com.aetheria.city.CitizenSchedule.Duty;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.text.Text;
import net.minecraft.util.math.Direction;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.Heightmap;
import java.util.*;

/**
 * Mantém cada cidade pronta povoada enquanto um jogador está por perto: guardas em suas rondas, mercadores nas bancas ao lado da
 * praça (e no mercado externo depois que a cidade cresce, CityOutskirts), moradores em seus ofícios - seis, três e
 * catorze dentro da primeira muralha, dez, oito e vinte e oito numa cidade crescida, alguns rostos novos por passada. As rotas vêm da malha de ruas da cidade (cities/<id>.json).
 * Cada portão tem um sino na muralha: à noite, quando monstros se aproximam de um portão, ele toca e os guardas correm para lá.
 * Para onde cada um vai depende da hora (CitizenSchedule): o turno de um guarda, o dia de um morador; a cidade também mantém
 * um registro dos jogadores que agridem sua gente, e os guardas anunciam as horas ao anoitecer, à meia-noite e ao amanhecer.
 */
public final class CityStreetLife {
    // Guardas, mercadores, moradores: dentro da primeira muralha, e depois que os distritos externos estão de pé (CityOutskirts).
    private static final int[] TARGET={6,3,14},TARGET_GROWN={10,8,28};
    /** No máximo esse tanto de gente nova por passada, para que a cidade se encha ao longo de um minuto em vez de dar spawn em todos num tick só. */
    private static final int SPAWNS_PER_PASS=8;
    private static final Map<String,List<int[]>> CROSSINGS=new HashMap<>();
    /** Id da cidade -> o portão cujo sino está tocando (deslocamento a partir do centro) e o tick em que o alarme termina. */
    private static final Map<String,int[]> ALARM=new HashMap<>();
    /** Os quatro portões da primeira muralha, depois os quatro da muralha externa (só numa cidade crescida). */
    private static final int[][] GATES={{0,-64},{64,0},{0,64},{-64,0},{0,-CityOutskirts.E},{CityOutskirts.E,0},{0,CityOutskirts.E},{-CityOutskirts.E,0}};
    static final String[] GATE_NAMES={"norte","leste","sul","oeste","norte de fora","leste de fora","sul de fora","oeste de fora"};
    private static int gates(CityRegion r){return CityOutskirts.expanded(r)?8:4;}
    private static final List<String> MEN=List.of("Bento","Rufino","Heitor","Amadeu","Josias","Otávio","Raimundo","Tomé","Ulisses","Caetano","Anselmo","Gaspar","Inácio","Leandro","Martim","Nuno","Quirino","Simão","Teobaldo","Vicente");
    private static final List<String> WOMEN=List.of("Aurora","Dalva","Ximena","Zuleica","Celina","Marta","Lúcia","Clara","Benedita","Filomena","Adélia","Brites","Constança","Eulália","Guiomar","Isaura","Leonor","Mafalda","Olívia","Teodora");

    public static void init(){
        ServerTickEvents.END_SERVER_TICK.register(CityStreetLife::tick);
    }

    public static String name(UUID id,int kind,boolean female){var pool=female?WOMEN:MEN;return pool.get(Math.floorMod(id.hashCode()+kind*7,pool.size()));}
    public static String title(int kind,String city,boolean female){return title(kind,city,female,null);}
    /** Os moradores seguem seu ofício (pela aparência); o título de todos ainda termina com o nome da cidade. */
    public static String title(int kind,String city,boolean female,String trade){
        String n=cityName(city);
        if(kind>=2&&trade!=null){String t=switch(trade){
            case "farmer"->female?"Lavradora":"Lavrador";case "baker"->female?"Padeira":"Padeiro";case "smith"->female?"Ferreira":"Ferreiro";
            case "fisher"->female?"Pescadora":"Pescador";case "scholar"->female?"Erudita":"Erudito";case "washer"->female?"Lavadeira":"Lavadeiro";
            case "herbalist"->"Herbalista";case "burgher"->female?"Burguesa":"Burguês";case "laborer"->female?"Carregadora":"Carregador";
            case "weaver"->female?"Tecelã":"Tecelão";case "lamplighter"->female?"Acendedora de lampiões":"Acendedor de lampiões";
            case "glassblower"->female?"Vidreira":"Vidreiro";case "foundryman"->female?"Fundidora":"Fundidor";case "sailor"->female?"Marinheira":"Marinheiro";
            case "priest"->female?"Sacerdotisa":"Sacerdote";default->null;};
            if(t!=null)return t+" de "+n;}
        return kind==0?"Guarda de "+n:kind==1?(female?"Mercadora de ":"Mercador de ")+n:(female?"Moradora de ":"Morador de ")+n;
    }
    public static String cityName(String id){return switch(id){case "valcoroa"->"Valcoroa";case "limiar"->"Limiar";case "vidral"->"Vidral";case "forjaluto"->"Forjaluto";case "mare_vela"->"Maré-Vela";default->"Aetheria";};}

    private static void tick(MinecraftServer s){
        if(s.getTicks()%200!=37)return;
        var w=s.getOverworld();
        forgive(w);
        for(var r:CityWorldState.get(w).cities.values()){
            // A capital cuida da própria gente (CapitalCity).
            if(!r.built()||r.id().equals(CapitalCity.ID)||w.getClosestPlayer(r.x(),r.y(),r.z(),r.radius()+64,false)==null)continue;
            // Cidades calçadas com as primeiras ruas recebem o calçamento novo uma vez, quando alguém passa por lá pela primeira vez.
            if(CityWorldState.get(w).streets.getOrDefault(r.id(),0)<CityStreets.VERSION)CityStreets.pave(w,r,CityBlueprint.load(w,r.id()));
            // Depois os sobrados, torres e estandartes, uma vez (CityQuarters).
            if(CityWorldState.get(w).quarters.getOrDefault(r.id(),0)<CityQuarters.VERSION)CityQuarters.build(w,r,CityBlueprint.load(w,r.id()));
            // Marcos exclusivos da cidade, quadro de contratos, waystone e campo de treino dos guardas (idempotente, versionado).
            CityEmbellishment.ensure(w,r);
            CityCatacombs.ensureLoreStele(w,r);
            bells(w,r);watch(w,r);
            // As torres de vigia: suas plataformas uma vez (CityDefense), depois um arqueiro em cada uma guarnecida.
            CityDefense.prepare(w,r);CityDefense.staff(w,r,box(w,r));
            var people=w.getEntitiesByClass(CitizenEntity.class,box(w,r),e->e.isAlive()&&e.city().equals(r.id())&&!e.sentinel());
            int[] count=new int[3];int mIdx=0;
            for(var c:people){
                if(CityServices.INNKEEPER_SHOP.equals(c.shop())||CityServices.BLACKSMITH_SHOP.equals(c.shop()))continue;
                if(c.merchant()&&c.shop()==null){var rk=RegionalShops.Kind.pickForCity(r.id(),mIdx);if(rk!=null)c.keepShop(rk.id);}
                if(c.merchant())mIdx++;
                count[Math.min(c.kind(),2)]++;
            }
            var target=CityOutskirts.expanded(r)?TARGET_GROWN:TARGET;int budget=SPAWNS_PER_PASS;
            for(int role=0;role<3;role++)for(int n=count[role];n<target[role]&&budget>0;n++,budget--)spawn(w,r,role,n);
        }
    }
    private static Box box(ServerWorld w,CityRegion r){int e=r.radius()+16;return new Box(r.x()-e,r.y()-20,r.z()-e,r.x()+e+1,r.y()+40,r.z()+e+1);}
    /** Esquece as rotas de caminhada em cache de uma cidade (as ruas dela cresceram). */
    static void forget(String id){CROSSINGS.remove(id);INNER.remove(id);OUTER.remove(id);}
    /** Verdadeiro quando uma entidade está dentro das muralhas da cidade do guarda. */
    public static boolean inside(CitizenEntity guard,Entity e){
        var w=(ServerWorld)guard.getWorld();var r=CityWorldState.get(w).cities.get(guard.city());
        if(r==null)return false;
        // Enquanto o sino de um portão toca, o chão logo do lado de fora desse portão também conta.
        var gate=alarmGate(w,r);
        if(gate!=null&&e.squaredDistanceTo(gate.getX()+.5,gate.getY(),gate.getZ()+.5)<24*24)return true;
        return Math.abs(e.getX()-r.x())<=r.radius()+2&&Math.abs(e.getZ()-r.z())<=r.radius()+2&&e.getY()>r.y()-10;
    }

    // ---------------------------------------------------------------- sinos dos portões

    // No alto da muralha: a primeira muralha tem quatro blocos de altura, a externa, cinco.
    private static BlockPos bellAt(CityRegion r,int g){var o=GATES[g];return new BlockPos(r.x()+o[0]+(o[0]==0?5:0),r.y()+(g<4?5:6),r.z()+o[1]+(o[1]==0?5:0));}
    /** Pendura os quatro sinos de portão no alto da muralha uma vez (também em cidades construídas antes de os sinos existirem); a cada 10 s à noite, vigia os portões. */
    private static void bells(ServerWorld w,CityRegion r){
        for(int g=0;g<gates(r);g++){var at=bellAt(r,g);if(!w.isChunkLoaded(at))continue;
            if(w.getBlockState(at).isAir()&&w.getBlockState(at.down()).isSideSolidFullSquare(w,at.down(),net.minecraft.util.math.Direction.UP))
                w.setBlockState(at,net.minecraft.block.Blocks.BELL.getDefaultState().with(net.minecraft.block.BellBlock.FACING,GATES[g][0]==0?net.minecraft.util.math.Direction.EAST:net.minecraft.util.math.Direction.NORTH));}
        long time=w.getTimeOfDay()%24000;
        var alarm=ALARM.get(r.id());if(alarm!=null&&w.getTime()>alarm[2])ALARM.remove(r.id());
        if(time<13000||time>23000)return;
        for(int g=0;g<gates(r);g++){
            var gate=new BlockPos(r.x()+GATES[g][0],r.y()+1,r.z()+GATES[g][1]);
            var near=w.getEntitiesByClass(net.minecraft.entity.mob.HostileEntity.class,new Box(gate).expand(20,8,20),e->e.isAlive());
            if(near.isEmpty())continue;
            var bell=bellAt(r,g);
            if(w.getBlockState(bell).getBlock() instanceof net.minecraft.block.BellBlock b)b.ring(null,w,bell,GATES[g][0]==0?net.minecraft.util.math.Direction.EAST:net.minecraft.util.math.Direction.NORTH);
            boolean fresh=!ALARM.containsKey(r.id())||ALARM.get(r.id())[3]!=g;
            ALARM.put(r.id(),new int[]{GATES[g][0],GATES[g][1],(int)(w.getTime()+600),g}); // os guardas seguram o portão por 30 s depois da última badalada
            if(fresh){
                for(var p:w.getPlayers(p->Math.abs(p.getX()-r.x())<110&&Math.abs(p.getZ()-r.z())<110))
                    p.sendMessage(net.minecraft.text.Text.translatable("message.aetheria.city.gate_bell",net.minecraft.text.Text.translatable("message.aetheria.city.gate."+g)).formatted(net.minecraft.util.Formatting.GOLD),true);
                Aetheria.LOGGER.info("[StreetLife] {} gate bell {} rings: {} hostiles",r.id(),GATE_NAMES[g],near.size());
                // Todo guarda larga a ronda na hora e corre para o portão.
                for(var guard:w.getEntitiesByClass(CitizenEntity.class,box(w,r),e->e.guard()&&e.city().equals(r.id())&&e.getTarget()==null))guard.getNavigation().stop();
            }
            break;
        }
    }
    /** Dispara o alarme de um portão por fora (CityRaids: uma horda naquele portão): o sino toca e os guardas correm para lá por `ticks`. */
    static void alarm(ServerWorld w,CityRegion r,int g,int ticks){
        if(g<0||g>=gates(r))return;
        var bell=bellAt(r,g);
        if(w.isChunkLoaded(bell)&&w.getBlockState(bell).getBlock() instanceof net.minecraft.block.BellBlock b)b.ring(null,w,bell,GATES[g][0]==0?net.minecraft.util.math.Direction.EAST:net.minecraft.util.math.Direction.NORTH);
        boolean fresh=!ALARM.containsKey(r.id())||ALARM.get(r.id())[3]!=g;
        ALARM.put(r.id(),new int[]{GATES[g][0],GATES[g][1],(int)(w.getTime()+ticks),g});
        if(fresh)for(var guard:w.getEntitiesByClass(CitizenEntity.class,box(w,r),e->e.guard()&&!e.sentinel()&&e.city().equals(r.id())&&e.getTarget()==null))guard.getNavigation().stop();
    }
    /** Os portões mais externos de uma cidade (deslocamentos a partir do centro): os da muralha externa depois que ela cresce. */
    static int[][] outerGates(CityRegion r){int base=CityOutskirts.expanded(r)?4:0;var out=new int[4][];for(int g=0;g<4;g++)out[g]=new int[]{GATES[base+g][0],GATES[base+g][1],base+g};return out;}
    public static boolean alarmed(ServerWorld w,CitizenEntity c){var r=CityWorldState.get(w).cities.get(c.city());return r!=null&&alarmGate(w,r)!=null;}
    /** O portão em alarme, no chão logo dentro da muralha, ou null. */
    private static BlockPos alarmGate(ServerWorld w,CityRegion r){
        var a=ALARM.get(r.id());if(a==null||w.getTime()>a[2])return null;
        return walk(w,r,a[0]-Integer.signum(a[0])*4,a[1]-Integer.signum(a[1])*4);
    }

    private static void spawn(ServerWorld w,CityRegion r,int role,int index){
        var c=ModEntities.CITIZEN.create(w);if(c==null)return;
        var crossings=crossings(w,r);var at=crossings.get(w.random.nextInt(crossings.size()));
        int kind=role<2?role:2+w.random.nextInt(4);
        // Os mercadores cuidam das duas bancas de rua logo ao sul da praça (CityGenerator.streetDetails), depois as do mercado externo;
        // cada morador fica num lugar só seu - a praça, os degraus de um templo, o jardim da estalagem, o parque.
        var stalls=new ArrayList<int[]>(List.of(new int[]{-10,19},new int[]{10,19}));stalls.addAll(CityOutskirts.stalls(w,r));
        var spots=new ArrayList<int[]>(List.of(new int[]{0,0}));spots.addAll(CityOutskirts.spots(w,r));
        var s=role==1?stalls.get(index%stalls.size()):spots.get(w.random.nextInt(spots.size()));
        BlockPos home=role==2?ground(w,r,s[0],s[1]):role==1?ground(w,r,s[0],s[1]):ground(w,r,0,0);
        var pos=role==1?home:ground(w,r,at[0],at[1]);
        c.refreshPositionAndAngles(pos.getX()+.5,pos.getY(),pos.getZ()+.5,w.random.nextFloat()*360,0);
        c.initialize(w,w.getLocalDifficulty(pos),SpawnReason.EVENT,null);
        c.setup(kind,r.id(),home);
        if(role==0)c.setSlot(index); // a escala da guarda: quem segura os portões, quem faz as rondas, quem descansa
        if(role==1){var rk=RegionalShops.Kind.pickForCity(r.id(),index);if(rk!=null)c.keepShop(rk.id);}
        w.spawnEntity(c);
        Aetheria.LOGGER.info("[StreetLife] {} {} at {}",r.id(),c.kindId(),pos);
    }
    /** Um alvo de caminhada: o nível da rua onde o chunk está carregado, o piso da cidade onde não está (nunca carrega um chunk). */
    static BlockPos walk(ServerWorld w,CityRegion r,int dx,int dz){
        int x=r.x()+dx,z=r.z()+dz;
        return w.isChunkLoaded(x>>4,z>>4)?ground(w,r,dx,dz):new BlockPos(x,r.y()+1,z);
    }
    private static BlockPos ground(ServerWorld w,CityRegion r,int dx,int dz){
        int x=r.x()+dx,z=r.z()+dz;w.getChunk(x>>4,z>>4);
        // O nível da rua sob um toldo ou telhado, não em cima dele: os dois primeiros blocos livres acima do piso da cidade.
        for(int y=r.y()+1;y<r.y()+5;y++){var q=new BlockPos(x,y,z);if(w.getBlockState(q).getCollisionShape(w,q).isEmpty()&&w.getBlockState(q.up()).getCollisionShape(w,q.up()).isEmpty()&&w.getFluidState(q).isEmpty())return q;}
        return new BlockPos(x,w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z),z);
    }
    /** Cruzamentos de ruas dentro das muralhas, ordenados em volta do centro para que a ronda de um guarda forme um circuito. */
    private static List<int[]> crossings(ServerWorld w,CityRegion r){
        return CROSSINGS.computeIfAbsent(r.id(),id->{
            var b=CityBlueprint.load(w,id);var list=new ArrayList<int[]>();
            for(int x:b.streets().x())for(int z:b.streets().z())if(Math.abs(x)<=56&&Math.abs(z)<=56)list.add(new int[]{x,z});
            // Os portões da primeira muralha levam aos cruzamentos das ruas externas.
            list.addAll(CityOutskirts.waypoints(w,CityWorldState.get(w).cities.get(id)));
            list.sort(Comparator.comparingDouble(p->Math.atan2(p[1],p[0])));
            return list;});
    }

    // ---------------------------------------------------------------- aonde as pessoas vão

    private static CityRegion region(ServerWorld w,CitizenEntity c){return CityWorldState.get(w).cities.get(c.city());}
    public static Activity activity(ServerWorld w,CitizenEntity c){
        if(c.shop()!=null)return Activity.WORK;
        if(CityFestivals.isForced(w,c.city()))return Activity.FESTA;
        long t=w.getTimeOfDay(),day=Math.floorDiv(t,24000L);
        return c.merchant()?CitizenSchedule.merchant(t,day,c.persona()):CitizenSchedule.townsfolk(t,day,c.persona(),c.trade());
    }
    public static Duty duty(ServerWorld w,CitizenEntity c){if(c.sentinel())return Duty.TOWER;var r=region(w,c);return CitizenSchedule.guard(c.slot(),w.getTimeOfDay(),r!=null&&CityOutskirts.expanded(r));}
    /** O meio da praça, na rua. */
    public static BlockPos plaza(ServerWorld w,CitizenEntity c){var r=region(w,c);return r==null?null:new BlockPos(r.x(),r.y()+1,r.z());}

    /** O próximo lugar para onde um cidadão caminha; `leg` conta os trechos percorridos até agora. */
    public static BlockPos next(ServerWorld w,CitizenEntity c,int leg){
        var r=region(w,c);if(r==null||!r.built())return null;
        if(r.id().equals(CapitalCity.ID))return CapitalCity.next(w,r,c,leg);
        var rnd=w.random;int h=c.getUuid().hashCode();long t=w.getTimeOfDay();
        if(c.guard()){
            var gate=alarmGate(w,r);if(gate!=null)return gate;
            return switch(duty(w,c)){
                // Duplas nos portões, um de cada lado da passagem.
                case GATE->gatePost(w,r,CitizenSchedule.gate(c.slot(),t,gates(r)),(c.slot()&1)==0?-2:2);
                case PATROL_INNER->round(w,r,inner(w,r),leg,h);
                case PATROL_OUTER->round(w,r,outer(w,r),leg,h);
                case PLAZA->ring(w,r,c,7,2);
                case REST->{var s=site(w,r,"tavern");yield s!=null?walk(w,r,s[0]+rnd.nextInt(7)-3,s[1]+rnd.nextInt(7)-3):ring(w,r,c,15,3);}
                case TOWER->c.post();
            };
        }
        var a=activity(w,c);
        // Um sino tocando à noite manda todo mundo para dentro.
        if(CitizenSchedule.night(t)&&alarmGate(w,r)!=null)a=Activity.HOME;
        return switch(a){
            case SLEEP,HOME->{var in=homeSpot(w,c,true);yield in!=null?in:ring(w,r,c,10,4);}
            case WAKE->{var out=homeSpot(w,c,false);yield out!=null?out.add(rnd.nextInt(3)-1,0,rnd.nextInt(3)-1):own(w,r,c);}
            case WORK->c.merchant()||c.shop()!=null?stall(w,r,c):place(w,r,c,CitizenSchedule.workplace(c.trade()),leg);
            // Almoço na estalagem num dia, perto do mercado no outro; entre os trechos eles vão de um ao outro.
            case LUNCH->place(w,r,c,(leg+h)%3==0?"market":"tavern",leg);
            case ERRAND->{var all=crossings(w,r);var p=all.get(rnd.nextInt(all.size()));yield walk(w,r,p[0]+rnd.nextInt(3)-1,p[1]+rnd.nextInt(3)-1);}
            case SOCIAL->place(w,r,c,new String[]{"plaza","market","park","own"}[rnd.nextInt(4)],leg);
            case TEMPLE->place(w,r,c,"temple",leg);
            case EVENING->ring(w,r,c,9,5);
            case FESTA->ring(w,r,c,7,6);
        };
    }
    /** Um lugar da cidade: um marco da cidade crescida, ou o seu substituto dentro da primeira muralha. */
    private static BlockPos place(ServerWorld w,CityRegion r,CitizenEntity c,String kind,int leg){
        var rnd=w.random;
        if(kind.equals("plaza"))return ring(w,r,c,9,4);
        if(kind.equals("own"))return own(w,r,c);
        if(kind.equals("streets")){var all=crossings(w,r);var p=all.get(rnd.nextInt(all.size()));return walk(w,r,p[0]+rnd.nextInt(3)-1,p[1]+rnd.nextInt(3)-1);}
        var s=site(w,r,kind);
        if(s==null&&kind.equals("special"))s=site(w,r,"market");
        if(s!=null)return walk(w,r,s[0]+rnd.nextInt(9)-4,s[1]+rnd.nextInt(7)-3);
        // Dentro da primeira muralha: as bancas ao sul da praça, o lado norte para as orações, o leste para o pessoal da estalagem.
        return switch(kind){
            case "market","special"->walk(w,r,rnd.nextInt(25)-12,17+rnd.nextInt(5));
            case "temple"->walk(w,r,rnd.nextInt(9)-4,-14-rnd.nextInt(4));
            case "tavern"->walk(w,r,14+rnd.nextInt(4),rnd.nextInt(9)-4);
            default->own(w,r,c);
        };
    }
    private static BlockPos own(ServerWorld w,CityRegion r,CitizenEntity c){
        var home=c.home();if(home==null)return ring(w,r,c,9,4);
        return walk(w,r,home.getX()-r.x()+w.random.nextInt(5)-2,home.getZ()-r.z()+w.random.nextInt(5)-2);
    }
    private static BlockPos stall(ServerWorld w,CityRegion r,CitizenEntity c){
        if(c.shop()!=null)return c.home();
        var home=c.home()==null?walk(w,r,0,19):c.home();
        return walk(w,r,home.getX()-r.x()+w.random.nextInt(7)-3,home.getZ()-r.z()+w.random.nextInt(5)-2);
    }
    /** Um lugar em volta da praça: cada cidadão fica no seu próprio lado, para que a multidão se espalhe num anel em vez de amontoar. */
    private static BlockPos ring(ServerWorld w,CityRegion r,CitizenEntity c,int radius,int spread){
        double a=Math.toRadians(Math.floorMod(c.getUuid().hashCode(),360)+w.random.nextInt(41)-20);double d=radius+w.random.nextInt(spread+1)-spread/2.0;
        return walk(w,r,(int)Math.round(Math.cos(a)*d),(int)Math.round(Math.sin(a)*d));
    }
    /** O ponto de um marco (deslocamento a partir do centro) numa cidade crescida (CityOutskirts), ou null. */
    private static int[] site(ServerWorld w,CityRegion r,String kind){
        if(!CityOutskirts.expanded(r))return null;
        var p=CityOutskirts.plan(w,r);
        for(int i=0;i<p.sites.size()&&i<p.spots.size();i++)if(p.sites.get(i).kind().equals(kind))return p.spots.get(i);
        return null;
    }
    /** Rondas: cada guarda começa num ponto diferente do circuito e o percorre, metade num sentido, metade no outro. */
    private static BlockPos round(ServerWorld w,CityRegion r,List<int[]> route,int leg,int h){
        int dir=(h>>>4&1)==0?1:-1;var p=route.get(Math.floorMod(leg*dir+h,route.size()));return walk(w,r,p[0],p[1]);
    }
    private static BlockPos gatePost(ServerWorld w,CityRegion r,int g,int side){
        var o=GATES[g];
        return walk(w,r,o[0]-Integer.signum(o[0])*4+(o[0]==0?side:0),o[1]-Integer.signum(o[1])*4+(o[1]==0?side:0));
    }
    private static final Map<String,List<int[]>> INNER=new HashMap<>(),OUTER=new HashMap<>();
    /** Os cruzamentos dentro da primeira muralha, em volta do centro. */
    private static List<int[]> inner(ServerWorld w,CityRegion r){
        return INNER.computeIfAbsent(r.id(),id->{var b=CityBlueprint.load(w,id);var l=new ArrayList<int[]>();
            for(int x:b.streets().x())for(int z:b.streets().z())if(Math.abs(x)<=56&&Math.abs(z)<=56)l.add(new int[]{x,z});
            if(l.isEmpty())l.add(new int[]{0,0});
            l.sort(Comparator.comparingDouble(p->Math.atan2(p[1],p[0])));return l;});
    }
    /** Os cruzamentos nos anéis viários entre as muralhas (os internos enquanto a cidade não cresceu). */
    private static List<int[]> outer(ServerWorld w,CityRegion r){
        return OUTER.computeIfAbsent(r.id(),id->{var l=new ArrayList<>(CityOutskirts.waypoints(w,r));if(l.isEmpty())return inner(w,r);
            l.sort(Comparator.comparingDouble(p->Math.atan2(p[1],p[0])));return l;});
    }

    // ---------------------------------------------------------------- casas

    /** Onde um cidadão dorme: logo dentro (ou, com `inside` false, logo fora) da porta da casa dele; null se não tiver uma. */
    public static BlockPos homeSpot(ServerWorld w,CitizenEntity c,boolean inside){
        var r=region(w,c);if(r==null)return null;
        var door=c.homeDoor();
        if(door==null){if(w.getTime()<c.homeSearchAt())return null;
            door=findHome(w,r,c);c.setHomeDoor(door);if(door==null){c.searchHomeLater(w.getTime()+2400);return null;}}
        if(!w.isChunkLoaded(door))return door;
        var st=w.getBlockState(door);
        if(!(st.getBlock() instanceof DoorBlock)){c.setHomeDoor(null);return null;} // a casa sumiu: procura outra
        // O lado da rua fica a céu aberto dois passos para fora (um passo pode estar sob um balanço); o cômodo fica sob o telhado.
        var out=st.get(DoorBlock.FACING);
        if(w.isSkyVisible(door.offset(out.getOpposite(),2))&&!w.isSkyVisible(door.offset(out,2)))out=out.getOpposite();
        if(!inside)return door.offset(out,2);
        var in=door.offset(out.getOpposite(),2);
        return w.getBlockState(in).getCollisionShape(w,in).isEmpty()&&w.getBlockState(in.up()).getCollisionShape(w,in.up()).isEmpty()?in:door.offset(out.getOpposite());
    }
    /** Um dos sobrados de uma cidade crescida (pelo UUID do cidadão), ou a porta de uma casa perto de um dos cruzamentos da cidade velha. */
    private static BlockPos findHome(ServerWorld w,CityRegion r,CitizenEntity c){
        if(r.id().equals(CapitalCity.ID))return CapitalCity.findHome(w,r,c);
        int h=c.getUuid().hashCode();
        if(CityOutskirts.expanded(r)&&(h&1)==0){
            var houses=CityOutskirts.plan(w,r).houses;
            if(!houses.isEmpty()){var lot=houses.get(Math.floorMod(h>>>1,houses.size()));boolean z=lot.front().getAxis()==Direction.Axis.Z;int W=z?lot.w():lot.d(),D=z?lot.d():lot.w();
                var door=new CityQuarters.Frame(null,r,lot,W,D).at(W/2,1,0);
                if(!w.isChunkLoaded(door)||w.getBlockState(door).getBlock() instanceof DoorBlock)return door;}
        }
        var in=inner(w,r);var a=in.get(Math.floorMod(h>>>3,in.size()));int ax=r.x()+a[0],az=r.z()+a[1];
        if(!w.isChunkLoaded(ax>>4,az>>4))return null;
        var found=new ArrayList<BlockPos>();var m=new BlockPos.Mutable();
        for(int dx=-14;dx<=14;dx++)for(int dz=-14;dz<=14;dz++){
            if(!w.isChunkLoaded(ax+dx>>4,az+dz>>4))continue;
            for(int y=r.y()+1;y<=r.y()+3;y++){var s=w.getBlockState(m.set(ax+dx,y,az+dz));
                if(s.getBlock() instanceof DoorBlock&&s.get(DoorBlock.HALF)==DoubleBlockHalf.LOWER&&s.isIn(BlockTags.WOODEN_DOORS)){found.add(m.toImmutable());break;}}
        }
        return found.isEmpty()?null:found.get(Math.floorMod(h>>>7,found.size()));
    }

    // ---------------------------------------------------------------- ameaças, a guarda, socorro

    /** Um monstro: hostil por natureza (um que se irrita, só quando irritado), ou qualquer mob caçando um jogador ou um cidadão. */
    public static boolean threat(Entity e){
        if(!(e instanceof MobEntity m)||!m.isAlive()||e instanceof CitizenEntity)return false;
        if(m.getTarget() instanceof PlayerEntity||m.getTarget() instanceof CitizenEntity)return true;
        if(e instanceof net.minecraft.entity.mob.Angerable a&&a.getAngryAt()==null)return false;
        if(e instanceof Monster)return true;
        var spec=com.aetheria.wildlife.CreatureCatalog.spec(e.getType());return spec!=null&&spec.hostile();
    }
    /** Verdadeiro quando um mob está indo atrás de um jogador ou de alguém do povo. */
    public static boolean attacking(LivingEntity e){return e instanceof MobEntity m&&(m.getTarget() instanceof PlayerEntity||m.getTarget() instanceof CitizenEntity);}
    /** O monstro mais próximo a até `range` que este cidadão consegue ver (ou ouvir, bem de perto). */
    public static MobEntity nearThreat(ServerWorld w,CitizenEntity c,double range){
        MobEntity best=null;double bd=range*range;
        for(var e:w.getEntitiesByClass(MobEntity.class,c.getBoundingBox().expand(range,4,range),CityStreetLife::threat)){
            double d=e.squaredDistanceTo(c);if(d<bd&&(d<16||c.canSee(e))){best=e;bd=d;}}
        return best;
    }
    public record TargetCandidate<T>(T target,UUID id,double distance,boolean attacking,boolean wantedPlayer){}
    /** Seletor puro de alvo com múltiplas exclusões: pula todo inimigo evitado no momento, para que inimigos inalcançáveis nunca escondam ameaças válidas. */
    public static <T> T pickBestTarget(List<TargetCandidate<T>> candidates,Set<UUID> excluded){
        T best=null;double bs=Double.MAX_VALUE;
        for(var c:candidates){
            if(excluded!=null&&excluded.contains(c.id()))continue;
            double score=c.distance()-(c.wantedPlayer()?4.0:(c.attacking()?10.0:0.0));
            if(score<bs){bs=score;best=c.target();}
        }
        return best;
    }
    /**
     * Contra o que um guarda deve lutar: monstros dentro das muralhas (primeiro os que vão atrás de um jogador ou cidadão), e jogadores
     * contra quem a cidade se voltou. Vistos a até 20 blocos, ou ouvidos a até 12 (atrás da parede de uma casa, num cômodo dos fundos).
     */
    public static LivingEntity pickTarget(ServerWorld w,CitizenEntity g){return pickTarget(w,g,Set.of());}
    /** O melhor inimigo para este guarda, deixando de fora um que ele acabou de descobrir que não alcança. */
    public static LivingEntity pickTarget(ServerWorld w,CitizenEntity g,LivingEntity except){return pickTarget(w,g,except==null?Set.of():Set.of(except.getUuid()));}
    /** O melhor inimigo elegível para este guarda, pulando todo UUID evitado no momento por ser inalcançável. */
    public static LivingEntity pickTarget(ServerWorld w,CitizenEntity g,Set<UUID> excluded){
        var candidates=new ArrayList<TargetCandidate<LivingEntity>>();
        for(var e:w.getEntitiesByClass(MobEntity.class,g.getBoundingBox().expand(20,6,20),CityStreetLife::threat)){
            double d=e.squaredDistanceTo(g);if(d>=144&&!g.canSee(e)||!inside(g,e))continue;
            candidates.add(new TargetCandidate<>(e,e.getUuid(),Math.sqrt(d),attacking(e),false));
        }
        for(var p:w.getPlayers()){
            if(p.isCreative()||p.isSpectator()||p.squaredDistanceTo(g)>16*16||!wanted(p,g.city())||!inside(g,p))continue;
            candidates.add(new TargetCandidate<>(p,p.getUuid(),Math.sqrt(p.squaredDistanceTo(g)),false,true));
        }
        return pickBestTarget(candidates,excluded);
    }
    /** Quantos outros guardas já estão em cima deste inimigo. */
    public static int alliesOn(CitizenEntity g,LivingEntity t){return g.getWorld().getEntitiesByClass(CitizenEntity.class,g.getBoundingBox().expand(16,4,16),o->o!=g&&o.guard()&&o.getTarget()==t).size();}
    /** O guarda mais próximo da cidade do cidadão (que não esteja recuando para se curar), ou null. */
    public static CitizenEntity nearestGuard(ServerWorld w,CitizenEntity c,double range){
        CitizenEntity best=null;double bd=range*range;
        for(var g:w.getEntitiesByClass(CitizenEntity.class,c.getBoundingBox().expand(range,8,range),o->o!=c&&o.guard()&&!o.sentinel()&&!o.retreating()&&o.city().equals(c.city()))){
            double d=g.squaredDistanceTo(c);if(d<bd){best=g;bd=d;}}
        return best;
    }
    /** Chama até `max` guardas livres a até 40 blocos contra uma ameaça (um pedido de socorro, ou um guarda pedindo apoio). */
    public static void rally(ServerWorld w,CitizenEntity caller,LivingEntity threat,int max){
        var free=new ArrayList<>(w.getEntitiesByClass(CitizenEntity.class,caller.getBoundingBox().expand(40,8,40),o->o!=caller&&o.guard()&&!o.sentinel()&&o.getTarget()==null&&!o.retreating()&&!o.talking()&&o.city().equals(caller.city())));
        if(free.isEmpty())return;
        free.sort(Comparator.comparingDouble(o->o.squaredDistanceTo(threat)));
        for(int i=0;i<Math.min(max,free.size());i++)free.get(i).setTarget(threat);
        if(caller.guard())say(w,caller,CitizenTalk.guardCall(w.getTime()+caller.getId()),24,true);
    }

    // ---------------------------------------------------------------- o que as pessoas dizem em voz alta

    /** Quando cada jogador pode ouvir o próximo comentário de passagem: um de cada vez, para a multidão não inundar a tela. */
    private static final Map<UUID,Long> HEARD=new HashMap<>();
    /** Mostra uma linha acima da hotbar dos jogadores a até `range` (cada um no máximo a cada seis segundos, salvo `force`); verdadeiro se alguém ouviu. */
    public static boolean say(ServerWorld w,CitizenEntity c,String line,double range,boolean force){
        return sayText(w,c,Text.literal(line),range,force);
    }
    /** Envia uma linha traduzida ou em rich text acima da hotbar dos jogadores próximos (com limite por jogador, salvo {@code force}). */
    public static boolean sayText(ServerWorld w,CitizenEntity c,Text body,double range,boolean force){
        boolean any=false;long now=w.getTime();
        for(var p:w.getPlayers()){
            if(p.isSpectator()||p.squaredDistanceTo(c)>range*range||!force&&HEARD.getOrDefault(p.getUuid(),0L)>now)continue;
            HEARD.put(p.getUuid(),now+120);p.sendMessage(Text.literal("§e"+name(c.getUuid(),c.kind(),c.female())+": §f").append(body),true);any=true;
        }
        if(any)c.speak(.6F);
        return any;
    }
    /** Monta o contexto de mundo/reputação/classe do jogador para comentários contextuais dos cidadãos. */
    public static CitizenTalk.PlayerContext playerContext(ServerWorld w,String city,ServerPlayerEntity p){
        var overworld=w.getServer().getOverworld();
        var rank=CityReputation.rank(overworld,city,p.getUuid());
        var profile=com.aetheria.character.CharacterService.get(p);
        boolean festival=CityFestivals.active(overworld,city);
        var qData=com.aetheria.quests.QuestDataAttachment.get(p);
        boolean allSeals=com.aetheria.util.FinalEncounterRules.access(qData.claimed());
        boolean herobrine=CityWorldState.get(overworld).finalDefeated;
        boolean hades=com.aetheria.underworld.AsphodelCitadel.hadesDefeated(w.getServer());
        boolean zeus=com.aetheria.underworld.OlympusTemple.zeusDefeated(w.getServer());
        boolean cronos=com.aetheria.underworld.TartarusPit.cronosDefeated(w.getServer());
        boolean atlantis=CityDiscovery.hasDiscovered(p,"atlantida")||com.aetheria.atlantis.AtlantisState.get(overworld).blessed.contains(p.getUuid());
        return new CitizenTalk.PlayerContext(rank,profile.vocation(),profile.lineage(),festival,allSeals,herobrine,hades,zeus,cronos,atlantis);
    }
    /** Id da cidade -> o último anúncio da guarda feito (dia*3 + fase), para que cada um seja feito uma vez só. */
    private static final Map<String,Long> CALLED=new HashMap<>();
    /** Ao anoitecer, à meia-noite e ao amanhecer, o guarda mais próximo de cada jogador na cidade anuncia a hora. */
    private static void watch(ServerWorld w,CityRegion r){
        long t=Math.floorMod(w.getTimeOfDay(),24000L),day=Math.floorDiv(w.getTimeOfDay(),24000L);
        int phase=t>=12000&&t<12800?0:t>=18000&&t<18800?1:t>=23200?2:-1;if(phase<0)return;
        long key=day*3+phase;if(CALLED.getOrDefault(r.id(),-1L)==key)return;CALLED.put(r.id(),key);
        String line=CitizenTalk.watchCall(phase,r.id(),CitizenSchedule.festa(day+(phase==2?1:0)));
        for(var p:w.getPlayers(p->Math.abs(p.getX()-r.x())<r.radius()+8&&Math.abs(p.getZ()-r.z())<r.radius()+8)){
            var g=w.getEntitiesByClass(CitizenEntity.class,p.getBoundingBox().expand(64,16,64),e->e.guard()&&e.city().equals(r.id())).stream().min(Comparator.comparingDouble(e->e.squaredDistanceTo(p))).orElse(null);
            if(g==null)continue;
            p.sendMessage(Text.literal("§6"+name(g.getUuid(),0,g.female())+": §f"+line),false);g.speak(1);
        }
    }

    // ---------------------------------------------------------------- crime e perdão

    /** "cidade/uuid do jogador" -> o que a cidade tem contra o jogador (CitizenSchedule.Ledger). */
    private static Map<String,CitizenSchedule.Ledger> ledgers(ServerWorld w){return CityWorldState.get(w).ledgers;}
    private static void saved(ServerWorld w){CityWorldState.get(w).markDirty();}
    public static boolean wanted(PlayerEntity p,String city){if(!(p.getWorld() instanceof ServerWorld w))return false;var l=ledgers(w).get(city+"/"+p.getUuid());return l!=null&&l.hostile(w.getTime());}
    /** Um jogador agrediu alguém do povo: um aviso, um último aviso, e então os guardas vêm. */
    public static void crime(ServerPlayerEntity p,CitizenEntity victim){
        var w=p.getServerWorld();long now=w.getTime();
        var l=ledgers(w).computeIfAbsent(victim.city()+"/"+p.getUuid(),k->new CitizenSchedule.Ledger());
        if(now-l.last<10)return; // um golpe, uma ofensa (um golpe de varredura que atinge duas pessoas conta uma vez)
        var v=l.offend(now,victim.guard()?2:1);saved(w);
        var guard=victim.guard()?victim:nearestGuard(w,victim,32);var speaker=guard!=null?guard:victim;
        p.sendMessage(Text.literal("§c"+name(speaker.getUuid(),speaker.kind(),speaker.female())+": §f"+CitizenTalk.warning(v,now)),false);speaker.speak(1);
        speaker.getLookControl().lookAt(p,30,30);victim.fleeFrom(p);
        Aetheria.LOGGER.info("[StreetLife] {} struck a citizen of {}: {}",p.getName().getString(),victim.city(),v);
        if(v!=CitizenSchedule.Verdict.HOSTILE)return;
        if(!l.hunted)p.sendMessage(Text.translatable("message.aetheria.city.wanted",cityName(victim.city()),CitizenSchedule.Ledger.FINE).formatted(net.minecraft.util.Formatting.DARK_RED),false);
        l.hunted=true;saved(w);
        if(!p.isCreative())for(var g:w.getEntitiesByClass(CitizenEntity.class,victim.getBoundingBox().expand(48,12,48),e->e.guard()&&!e.sentinel()&&e.city().equals(victim.city())&&e.getTarget()==null&&!e.retreating()))g.setTarget(p);
    }
    /** A multa, paga a um guarda: as esmeraldas vão embora e a cidade esquece (ação "pardon" do DialogueService). */
    public static boolean pardon(ServerPlayerEntity p,Entity speaker){
        if(!(speaker instanceof CitizenEntity g))return false;
        var key=g.city()+"/"+p.getUuid();if(!ledgers(p.getServerWorld()).containsKey(key))return true;
        int left=CitizenSchedule.Ledger.FINE;
        if(!p.isCreative()){
            if(p.getInventory().count(Items.EMERALD)<left)return false;
            for(int slot=0;slot<p.getInventory().size()&&left>0;slot++){var s=p.getInventory().getStack(slot);if(s.isOf(Items.EMERALD)){int n=Math.min(left,s.getCount());s.decrement(n);left-=n;}}
        }
        ledgers(p.getServerWorld()).remove(key);saved(p.getServerWorld());standDown(p.getServerWorld(),g.city(),p);
        return true;
    }
    /** Rendição rápida de mãos vazias com Shift+clique direito num guarda: paga a multa na hora e suspende a guarda. */
    public static boolean surrenderBail(ServerPlayerEntity p,CitizenEntity g){
        if(pardon(p,g)){
            p.getServerWorld().playSound(null,p.getBlockPos(),net.minecraft.sound.SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,net.minecraft.sound.SoundCategory.NEUTRAL,.8F,1.2F);
            p.sendMessage(Text.translatable("message.aetheria.city.bail_paid",CitizenSchedule.Ledger.FINE,CityDiscovery.displayName(g.city())).formatted(net.minecraft.util.Formatting.GREEN),false);
            return true;
        }
        p.sendMessage(Text.translatable("message.aetheria.city.bail_need",CitizenSchedule.Ledger.FINE).formatted(net.minecraft.util.Formatting.RED),true);
        return false;
    }
    /** Pausa temporariamente a perseguição dos guardas da cidade a um jogador enquanto ele fala com um guarda para pagar a fiança. */
    public static void pauseGuards(ServerWorld w,String city,ServerPlayerEntity p){
        var r=CityWorldState.get(w).cities.get(city);if(r==null)return;
        for(var g:w.getEntitiesByClass(CitizenEntity.class,box(w,r),e->e.guard()&&e.getTarget()==p))g.setTarget(null);
    }
    private static void standDown(ServerWorld w,String city,PlayerEntity p){
        var r=CityWorldState.get(w).cities.get(city);if(r==null)return;
        for(var g:w.getEntitiesByClass(CitizenEntity.class,box(w,r),e->e.guard()&&e.getTarget()==p))g.setTarget(null);
    }
    /** O tempo perdoa: a caçada termina (dito uma vez) e a ficha limpa é descartada. */
    private static void forgive(ServerWorld w){
        long now=w.getTime();
        boolean changed=false;
        for(var it=ledgers(w).entrySet().iterator();it.hasNext();){var e=it.next();var l=e.getValue();
            String city=e.getKey().substring(0,e.getKey().lastIndexOf('/'));
            if(l.hunted&&!l.hostile(now)){l.hunted=false;changed=true;var p=w.getServer().getPlayerManager().getPlayer(UUID.fromString(e.getKey().substring(city.length()+1)));
                if(p!=null){p.sendMessage(Text.translatable("message.aetheria.city.stand_down",cityName(city)).formatted(net.minecraft.util.Formatting.GREEN),false);standDown(w,city,p);}}
            if(l.clean(now)){it.remove();changed=true;}
        }
        if(changed)saved(w);
        HEARD.values().removeIf(v->v<now-1200);
    }

    // ---------------------------------------------------------------- conversa

    private static final String[][] GUARD={
        {"Alto lá. Ah, é você. Pode passar, viajante.","Ronda tranquila hoje. Tomara que continue assim.","Nada entra pelos portões sem que a gente veja."},
        {"Já vi monstros tentando pular a muralha à noite. Nenhum chegou à praça.","Se ouvir o sino dos portões, fique perto de um guarda."}};
    private static final String[][] FOLK={
        {"Bom dia! Ou boa tarde? Perdi a conta das horas de novo.","Ah, um rosto novo! Bem-vindo, bem-vindo.","Dizem que o pão da hospedaria é o melhor da região. Dizem eu, no caso."},
        {"À noite a gente se junta na praça. As lanternas espantam o medo.","Meu avô jura que viu um dragão de cristal passar por cima da muralha.","Os mercadores perto da praça têm de tudo. Bem, quase tudo."}};

    public static void talk(ServerPlayerEntity p,CitizenEntity c){DialogueService.open(p,c,()->tree(p,c),"root");}
    private static DialogueService.Tree tree(ServerPlayerEntity p,CitizenEntity c){
        var w=p.getServerWorld();int seed=Math.floorMod(c.getUuid().hashCode(),3);
        var nodes=new LinkedHashMap<String,Node>();var back=new Choice("Entendi.","root");
        String greet,news;
        var ctx=playerContext(w,c.city(),p);
        if(c.guard()){greet=GUARD[0][seed];news=GUARD[1][seed%2];
            int thanks=CityDefense.gratitude(w,c.city(),p.getUuid());
            if(thanks>0)greet=(thanks>=30?"Você de novo, defensor de "+cityName(c.city())+"! Aqui ninguém esquece quem segurou a muralha.":"Lembro de você nas muralhas. Obrigado.")+" "+greet;
            news=CityRaids.active(c.city())?"A horda está nos portões! Se vai lutar, fique onde os arqueiros das torres te veem.":news;}
        else if(c.merchant()){greet="Mercadorias frescas! Pague em esmeraldas, sorria de graça.";news="Compro barato de quem acha e vendo justo para quem precisa.";}
        else{greet=FOLK[0][seed];news=FOLK[1][seed];}
        String remarkKey=CitizenTalk.dialogueRemarkKey(c.getUuid().getLeastSignificantBits()+w.getTime()/2400,ctx);
        if(remarkKey!=null){news=Text.translatable(remarkKey,CityDiscovery.displayName(c.city())).getString()+" "+news;}
        if(ctx.rank()==CityReputation.Rank.CHAMPION){greet=Text.translatable(c.guard()?"citizen.aetheria.rank.champion.guard":c.merchant()?"citizen.aetheria.rank.champion.merchant":"citizen.aetheria.rank.champion.folk",CityDiscovery.displayName(c.city())).getString()+" "+greet;}
        else if(ctx.rank()==CityReputation.Rank.PROTECTOR){greet=Text.translatable(c.guard()?"citizen.aetheria.rank.protector.guard":c.merchant()?"citizen.aetheria.rank.protector.merchant":"citizen.aetheria.rank.protector.folk",CityDiscovery.displayName(c.city())).getString()+" "+greet;}
        var root=new ArrayList<Choice>();
        nodes.put("pardoned",Node.say("Multa paga, ficha limpa. Mas fico de olho em você, viajante.",new Choice("Entendido.","root")));
        nodes.put("bye",Node.say(c.guard()?"Ande com cuidado lá fora.":"Até logo!"));
        // Procurado: um guarda só fala da multa; ninguém mais fala nada (CitizenEntity.interactMob).
        if(c.guard()&&wanted(p,c.city())){
            nodes.put("fail",Node.say("Sem esmeraldas, sem perdão. Suma da minha frente até a poeira baixar.",new Choice("...","bye")));
            nodes.put("root",Node.say("Você de novo? Está sendo procurado por agredir o povo de "+cityName(c.city())+". Pague a multa ou responda à espada.",
                new Choice("Pagar a multa ("+CitizenSchedule.Ledger.FINE+" esmeraldas)","pardoned","pardon"),new Choice("Já vou indo.","bye")));
            return new DialogueService.Tree(name(c.getUuid(),c.kind(),c.female()),.85F,nodes,"","DEFAULT");
        }
        // NPCs de serviço fixos e dedicados (Estalajadeiro e Ferreiro) na praça de toda cidade.
        if(CityServices.INNKEEPER_SHOP.equals(c.shop())){
            var rank=CityReputation.rank(w,c.city(),p.getUuid());
            int cost=CityServices.innCost(rank,p.isCreative());
            String priceLabel=cost==0?"grátis":"por "+cost+" esmeraldas";
            boolean festivalTreat=CityFestivals.canClaimTreat(w,c.city(),p.getUuid());
            var innChoices=new ArrayList<Choice>();
            innChoices.add(new Choice("Descansar agora ("+priceLabel+")","rested","inn_rest:"+c.city()));
            if(festivalTreat)innChoices.add(new Choice(Text.translatable("choice.aetheria.festival.treat").getString(),"treated","inn_treat:"+c.city()));
            innChoices.add(new Choice("Até mais.","bye"));
            nodes.put("rested",Node.say("Bom descanso! Que suas forças durem toda a jornada.",new Choice("Obrigado.","bye")));
            nodes.put("treated",Node.say(Text.translatable("dialogue.aetheria.festival.treat_given",CityDiscovery.displayName(c.city())).getString(),new Choice("Saúde!","bye")));
            nodes.put("fail",Node.say("Preciso de "+cost+" esmeraldas pela diária, viajante.",new Choice("Volto já.","bye")));
            String innGreet=CityFestivals.active(w.getServer().getOverworld(),c.city())
                ?Text.translatable("dialogue.aetheria.festival.inn_greet",CityDiscovery.displayName(c.city())).getString()
                :"Bem-vindo à hospedaria de "+cityName(c.city())+"! Um bom descanso recupera vida, mana e vigor ao máximo e deixa você Bem Descansado.";
            nodes.put("root",new Node(innGreet,innChoices));
            return new DialogueService.Tree(name(c.getUuid(),c.kind(),c.female()),c.female()?1.15F:1.0F,nodes,"","DEFAULT");
        }
        if(CityServices.BLACKSMITH_SHOP.equals(c.shop())){
            var rank=CityReputation.rank(w,c.city(),p.getUuid());
            var held=p.getMainHandStack();
            int repairCost=CityServices.repairCost(held,rank,p.isCreative());
            var smithChoices=new ArrayList<Choice>();
            if(!held.isEmpty()&&held.isDamageable()&&held.isDamaged()){
                smithChoices.add(new Choice("Reparar "+held.getName().getString()+" ("+(repairCost==0?"grátis":repairCost+" esmeraldas")+")","repaired","smith_repair:"+c.city()));
            }
            if(CityServices.hasInfusionHandler()){
                smithChoices.add(new Choice("Infundir equipamento elemental na mão","infused","smith_infuse:"+c.city()));
            }
            smithChoices.add(new Choice("Até logo.","bye"));
            nodes.put("repaired",Node.say("Lâmina firme de novo, sem custo de experiência!",new Choice("Obrigado.","root"),new Choice("Até mais.","bye")));
            nodes.put("infused",Node.say("A essência selou no metal! Sinta o peso da forja.",new Choice("Excelente!","root"),new Choice("Até mais.","bye")));
            nodes.put("fail",Node.say("Faltam materiais ou esmeraldas para esse serviço na bigorna.",new Choice("Entendi.","root")));
            nodes.put("root",new Node("Forja acesa em "+cityName(c.city())+"! Segure o equipamento danificado na mão principal para eu reparar sem penalidade de bigorna.",smithChoices));
            return new DialogueService.Tree(name(c.getUuid(),c.kind(),c.female()),.9F,nodes,"","DEFAULT");
        }
        if(c.merchant()){
            root.add(new Choice("O que você vende?","shop"));
            nodes.put("shop",Node.say("Escolha o que quiser.",
                new Choice("Seis pães (2 esmeraldas)","sold","buy:minecraft:emerald:2:minecraft:bread:6"),
                new Choice("Dezesseis flechas (3 esmeraldas)","sold","buy:minecraft:emerald:3:minecraft:arrow:16"),
                new Choice("Uma lanterna (2 esmeraldas)","sold","buy:minecraft:emerald:2:minecraft:lantern:1"),
                new Choice("Um mapa em branco (4 esmeraldas)","sold","buy:minecraft:emerald:4:minecraft:map:1"),
                new Choice("Só olhando.","root")));
            nodes.put("sold",Node.say("Negócio feito! Volte sempre.",new Choice("Quero mais uma coisa.","shop"),new Choice("Até mais.","bye")));
            nodes.put("fail",Node.say("Faltam esmeraldas, amigo. Volte quando a bolsa pesar mais.",back));
        }
        // Valcoroa tem o quadro de contratos da própria coroa: qualquer um de seus cidadãos (guardas incluídos) indica ele ao jogador.
        if(c.city().equals(CapitalCity.ID))root.add(new Choice("Há contratos da coroa para mim?","end","contracts:capital"));
        // Os guardas das outras cidades cuidam do quadro da guilda junto às muralhas: contratos de defesa entre os demais.
        else if(c.guard())root.add(new Choice("A guarda precisa de ajuda nas muralhas?","end","contracts:village"));
        root.add(new Choice("Alguma novidade?","news"));
        root.add(new Choice("Para onde você vai agora?","doing"));
        root.add(new Choice("Onde fica...?","where"));
        root.add(new Choice("Há algo de estranho por aqui?","graves"));
        root.add(new Choice("Até mais.","bye"));
        nodes.put("news",Node.say(news,back));
        nodes.put("doing",Node.say(CitizenTalk.doing(activity(w,c),c.guard(),duty(w,c)),back));
        nodes.put("graves",Node.say(graveyard(w,c),back));
        // Direções a partir de onde o jogador está: a praça e, numa cidade crescida, seu templo, mercado, estalagem e jardim.
        var r=CityWorldState.get(w).cities.get(c.city());var where=new ArrayList<Choice>();
        if(r!=null){
            String[][] places={{"plaza","a praça","A praça"},{"temple","o templo","O templo"},{"market","o mercado","O mercado"},{"tavern","a hospedaria","A hospedaria"},{"park","o jardim","O jardim"}};
            for(var pl:places){int[] s=pl[0].equals("plaza")?new int[]{0,0}:site(w,r,pl[0]);if(s==null)continue;
                double dx=r.x()+s[0]-p.getX(),dz=r.z()+s[1]-p.getZ();int steps=(int)Math.round(Math.hypot(dx,dz)/5)*5;
                where.add(new Choice(pl[1].substring(pl[1].indexOf(' ')+1),"to_"+pl[0]));
                nodes.put("to_"+pl[0],Node.say(steps<8?pl[2]+" é bem aqui, viajante!":pl[2]+" fica "+direction(dx,dz)+", uns "+steps+" passos daqui.",new Choice("Obrigado.","root")));}
        }
        where.add(new Choice("Deixa pra lá.","root"));
        nodes.put("where",new Node("Onde fica o quê?",where));
        String hello=CitizenTalk.greet(c.kind(),w.getTimeOfDay(),c.getUuid().getLeastSignificantBits()+w.getTimeOfDay()/24000,c.city());
        nodes.put("root",new Node(seed==0?hello+" "+greet:greet,root));
        return new DialogueService.Tree(name(c.getUuid(),c.kind(),c.female()),c.guard()?.85F:c.female()?1.2F:c.merchant()?1F:1.05F,nodes,"","DEFAULT");
    }
    private static String direction(double dx,double dz){
        String[] dirs={"a leste","a sudeste","ao sul","a sudoeste","a oeste","a noroeste","ao norte","a nordeste"};
        return dirs[Math.floorMod((int)Math.round(Math.atan2(dz,dx)/(Math.PI/4)),8)];
    }
    /** Todo mundo na cidade sabe onde fica o velho cemitério, e o que se diz das catacumbas debaixo dele. */
    private static String graveyard(ServerWorld w,CitizenEntity c){
        var at=CityCatacombs.entrance(w,c.city());var r=CityWorldState.get(w).cities.get(c.city());
        if(at==null||r==null)return "Por aqui? Só o vento nas lanternas. Ainda bem.";
        String dir=direction(at.getX()-r.x(),at.getZ()-r.z());
        return "O cemitério velho fica "+dir+", do lado de fora da muralha. Dizem que o mausoléu desce até a Cripta dos Fundadores... e que nem todos os mortos lá embaixo descansam.";
    }
    private CityStreetLife(){}
}
