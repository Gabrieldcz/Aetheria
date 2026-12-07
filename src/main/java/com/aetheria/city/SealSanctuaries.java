package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.quests.*;
import com.google.gson.Gson;
import net.minecraft.block.*;
import net.minecraft.registry.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static net.minecraft.server.command.CommandManager.*;

/** Pequenas plantas do gerador de cidades em locais persistidos, relativos ao spawn. Sem busca no mundo. */
public final class SealSanctuaries {
    public record Site(int number,String name,String dimension,int offsetX,int offsetZ,String floor,String altar){}
    public record Blueprint(int radius,int headroom,int foundation,List<Site> sites){}
    private record Job(ServerWorld world,Site site,CityRegion region,Blueprint blueprint){}
    private static Job job;
    private static int column;
    private static final Set<Integer> failed=new HashSet<>();
    private static final Map<Integer,Integer> absent=new HashMap<>();
    public static String key(int n){return "seal_"+n;}
    public static Blueprint load(MinecraftServer server){
        var resource=server.getResourceManager().getResource(Identifier.of("aetheria","cities/seals.json")).orElseThrow();
        try(var reader=new InputStreamReader(resource.getInputStream(),StandardCharsets.UTF_8)){
            var b=new Gson().fromJson(reader,Blueprint.class);
            if(b.radius()!=22||b.headroom()!=10||b.foundation()!=4||b.sites().size()!=6)throw new IllegalArgumentException("Blueprint de selos inválido");
            return b;
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    public static ServerWorld world(MinecraftServer s,int n){return n==5?s.getWorld(World.END):s.getOverworld();}
    public static CityRegion region(MinecraftServer s,int n){return CityWorldState.get(s.getOverworld()).seals.get(key(n));}
    public static void init(){
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->{job=null;failed.clear();absent.clear();});
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->{
            var root=literal("seal");
            for(String action:List.of("tp","build"))root.then(literal(action).then(argument("number",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,5)).executes(c->{
                int n=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"number");var s=c.getSource().getServer();
                if(action.equals("build"))return start(s,n,true)?1:0;
                var region=region(s,n);if(region==null||!region.built()){c.getSource().sendError(net.minecraft.text.Text.translatable("command.aetheria.sanctuary.building"));return 0;}
                c.getSource().getPlayerOrThrow().teleport(world(s,n),region.x()+.5,region.y()+1,region.z()+17.5,Set.of(),180,0);return 1;
            })));
            d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2)).then(root));
        });
    }
    public static void tickFinal(MinecraftServer s){if(job!=null&&job.site.number()==6){try{advance(s);}catch(Exception e){failed.add(6);Aetheria.LOGGER.error("[Final] build failed",e);job=null;}}}
    public static void tick(MinecraftServer s){
        if(job!=null&&job.site.number()==6)return;
        if(job!=null){try{advance(s);}catch(Exception e){failed.add(job.site.number());Aetheria.LOGGER.error("[Seal] build failed {}",job.site.number(),e);job=null;}return;}
        if(s.getTicks()%100==0)for(int n=1;n<=5;n++){var r=region(s,n);if((r==null||!r.built())&&!failed.contains(n)){start(s,n);return;}}
        if(s.getTicks()%20==0)guardians(s);
    }
    public static boolean start(MinecraftServer s,int n){
        return start(s,n,false);
    }
    public static boolean start(MinecraftServer s,int n,boolean rebuild){
        if(job!=null)return false;var old=region(s,n);if(old!=null&&old.built()&&!rebuild)return false;
        var b=load(s);var site=b.sites().stream().filter(x->x.number()==n).findFirst().orElseThrow();var w=world(s,n);
        var state=CityWorldState.get(s.getOverworld());
        if(state.storySpawnX==null){state.storySpawnX=s.getOverworld().getSpawnPos().getX();state.storySpawnZ=s.getOverworld().getSpawnPos().getZ();state.markDirty();}
        if(old==null){
            int x=state.storySpawnX+site.offsetX(),z=state.storySpawnZ+site.offsetZ(),y=n==5?64:w.getSeaLevel()+2;
            // Os inícios automáticos esperam os chunks do local fora da thread em vez de gerá-los na thread do servidor.
            if(!rebuild&&!com.aetheria.util.ChunkPrefetch.area(w,x,z,22))return false;
            for(int[] delta:new int[][]{{-18,-18},{18,-18},{18,18},{-18,18}}){int px=x+delta[0],pz=z+delta[1];w.getChunk(px>>4,pz>>4);y=Math.max(y,w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,px,pz)+1);}
            old=new CityRegion(key(n),site.name(),site.dimension(),x,Math.min(w.getTopY()-16,y),z,b.radius(),false);
            state.seals.put(key(n),old);state.markDirty();w.getPersistentStateManager().save();s.getOverworld().getPersistentStateManager().save();
            Aetheria.LOGGER.info("[Seal] site number={} dimension={} relative=({}, {}) center={} {} {} samples=4",n,site.dimension(),site.offsetX(),site.offsetZ(),old.x(),old.y(),old.z());
        }
        // Carrega os mesmos chunks finitos da arena, não locais candidatos.
        if(!rebuild&&!com.aetheria.util.ChunkPrefetch.area(w,old.x(),old.z(),22))return false;
        for(int x=(old.x()-22)>>4;x<=(old.x()+22)>>4;x++)for(int z=(old.z()-22)>>4;z<=(old.z()+22)>>4;z++)w.getChunk(x,z);
        job=new Job(w,site,old,b);column=0;return true;
    }
    private static void set(Job j,int x,int y,int z,BlockState b){j.world.setBlockState(new BlockPos(j.region.x()+x,j.region.y()+y,j.region.z()+z),b,Block.NOTIFY_LISTENERS|Block.SKIP_DROPS);}
    private static void advance(MinecraftServer s){
        var j=job;int r=j.blueprint.radius(),size=2*r+1;
        // Mantém os chunks da arena carregados enquanto ela é construída, para nenhuma escrita de bloco cair num chunk não carregado.
        if(!com.aetheria.util.ChunkPrefetch.area(j.world,j.region.x(),j.region.z(),Math.max(22,r+2)))return;
        var floor=Registries.BLOCK.get(Identifier.of(j.site.floor())).getDefaultState();
        for(int i=0;i<32&&column<size*size;i++,column++){
            int x=column%size-r,z=column/size-r;double distance=Math.hypot(x,z);if(distance>r)continue;
            for(int y=1;y<=j.blueprint.headroom();y++)set(j,x,y,z,Blocks.AIR.getDefaultState());
            // Remove a copa cortada acima do espaço livre existente, dentro da mesma área fixa.
            for(int y=j.blueprint.headroom()+1;y<=36;y++){
                var p=new BlockPos(j.region.x()+x,j.region.y()+y,j.region.z()+z);var state=j.world.getBlockState(p);
                if(state.isIn(net.minecraft.registry.tag.BlockTags.LEAVES)||state.isIn(net.minecraft.registry.tag.BlockTags.LOGS))set(j,x,y,z,Blocks.AIR.getDefaultState());
            }
            for(int y=-j.blueprint.foundation();y<0;y++)set(j,x,y,z,Blocks.DEEPSLATE_BRICKS.getDefaultState());
            // Incrustação concêntrica rente ao piso: a colisão e todo o piso de luta ficam inalterados.
            int ring=(int)Math.floor(distance);int n=j.site.number();
            Block accent=switch(n){case 1->Blocks.AMETHYST_BLOCK;case 2->Blocks.POLISHED_BASALT;case 3->Blocks.CALCITE;case 4->Blocks.MOSS_BLOCK;case 5->Blocks.END_STONE_BRICKS;default->Blocks.DEEPSLATE_TILES;};
            Block rune=switch(n){case 1->Blocks.CHISELED_QUARTZ_BLOCK;case 2->Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS;case 3->Blocks.SMOOTH_QUARTZ;case 4->Blocks.ROOTED_DIRT;case 5->Blocks.OBSIDIAN;default->Blocks.CHISELED_DEEPSLATE;};
            boolean inlay=ring==6||ring==12||ring==18;
            boolean glyph=(ring==5||ring==11||ring==17)&&(Math.abs(x)%5==0||Math.abs(z)%5==0);
            set(j,x,0,z,inlay?accent.getDefaultState():glyph?rune.getDefaultState():floor);
            // Borda contínua de dois de altura deixa a água vizinha de fora; quatro entradas secas com escadas.
            if(distance>=r-1){set(j,x,1,z,Blocks.DEEPSLATE_BRICKS.getDefaultState());set(j,x,2,z,Blocks.DEEPSLATE_BRICK_WALL.getDefaultState());}
        }
        if(column<size*size)return;
        for(int[] p:new int[][]{{-14,-14},{14,-14},{14,14},{-14,14},{0,-19},{0,19},{-19,0},{19,0}}){for(int y=1;y<=3;y++)set(j,p[0],y,p[1],Blocks.POLISHED_DEEPSLATE.getDefaultState());set(j,p[0],4,p[1],Blocks.SEA_LANTERN.getDefaultState());}
        ornament(j);
        if(j.site.number()!=6)for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)set(j,x,1,z,Blocks.CHISELED_STONE_BRICKS.getDefaultState());
        set(j,0,j.site.number()==6?0:2,0,Registries.BLOCK.get(Identifier.of(j.site.altar())).getDefaultState());
        for(int x=-1;x<=1;x++)for(int z=20;z<=24;z++){set(j,x,0,z,floor);set(j,x,1,z,Blocks.AIR.getDefaultState());set(j,x,2,z,Blocks.AIR.getDefaultState());}
        // Calçada elevada com laterais vedadas mantém a soleira seca mesmo sobre um oceano.
        for(int x:new int[]{-2,2})for(int z=20;z<=24;z++)for(int y=0;y<=2;y++)set(j,x,y,z,Blocks.DEEPSLATE_BRICKS.getDefaultState());
        var state=CityWorldState.get(s.getOverworld());var r0=j.region;
        state.seals.put(key(j.site.number()),new CityRegion(r0.id(),r0.name(),r0.subtitle(),r0.x(),r0.y(),r0.z(),r0.radius(),true));state.markDirty();
        s.getOverworld().getPersistentStateManager().save();
        Aetheria.LOGGER.info("[Seal] complete number={} center={} {} {} dimension={}",j.site.number(),r0.x(),r0.y(),r0.z(),j.site.dimension());job=null;
        for(var p:s.getPlayerManager().getPlayerList())QuestService.syncToClient(p);
    }
    private static void ornament(Job j){
        int n=j.site.number();
        Block stone=switch(n){case 1->Blocks.CHISELED_QUARTZ_BLOCK;case 2->Blocks.BASALT;case 3->Blocks.CALCITE;case 4->Blocks.OAK_LOG;case 5->Blocks.OBSIDIAN;default->Blocks.CRACKED_DEEPSLATE_BRICKS;};
        // Só reaproveita as posições das lâmpadas do perímetro. Nenhuma cobertura ou obstáculo é adicionado no raio 18.
        int index=0;
        for(int[] p:new int[][]{{-14,-14},{14,-14},{14,14},{-14,14},{0,-19},{-19,0},{19,0}}){
            int h=3+index++%3;
            for(int y=1;y<=h;y++)set(j,p[0],y,p[1],stone.getDefaultState());
            set(j,p[0],h+1,p[1],(n==6||n==5?Blocks.SOUL_TORCH:Blocks.LANTERN).getDefaultState());
            if(h==3)set(j,p[0],4,p[1],(n==6?Blocks.SOUL_CAMPFIRE:n==2?Blocks.CAMPFIRE:Blocks.SEA_LANTERN).getDefaultState());
            int x=p[0]+Integer.signum(p[0]),z=p[1]+Integer.signum(p[1]);
            if(Math.hypot(x,z)>21)continue;
            set(j,x,1,z,stone.getDefaultState());
            Block detail=switch(n){case 1->index%2==0?Blocks.BOOKSHELF:Blocks.AMETHYST_BLOCK;case 2->Blocks.POLISHED_BLACKSTONE;case 3->Blocks.DEAD_BRAIN_CORAL_BLOCK;case 4->Blocks.MOSS_BLOCK;case 5->Blocks.END_STONE;default->Blocks.COBBLED_DEEPSLATE;};
            set(j,x,2,z,detail.getDefaultState());
            if(n==1)set(j,x,3,z,Blocks.LECTERN.getDefaultState());
            if(n==4)set(j,x,3,z,Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true));
        }
        for(int x:new int[]{-9,9}){
            set(j,x,1,-19,stone.getDefaultState());set(j,x,2,-19,stone.getDefaultState());
            set(j,x,3,-19,(n==6?Blocks.BLACK_BANNER:n==3?Blocks.CYAN_BANNER:Blocks.PURPLE_BANNER).getDefaultState());
            if(n==6||n==2){set(j,x+1,1,-19,Blocks.COARSE_DIRT.getDefaultState());set(j,x+1,2,-19,Blocks.DEAD_BUSH.getDefaultState());}
        }
    }
    /** Todo selo agora tem um guardião que desperta quando o capítulo dele chega à etapa DEFEAT_BOSS. */
    private static final List<String> GUARDIAN_QUESTS=List.of("hist_03_selo_memoria","hist_04_selo_cinza","hist_05_selo_mare","hist_06_selo_raiz","hist_07_selo_vazio");
    private static void guardians(MinecraftServer s){
        for(int n=1;n<=5;n++){
            var r=region(s,n);if(r==null||!r.built())continue;var w=world(s,n);String quest=GUARDIAN_QUESTS.get(n-1);
            boolean needed=false;
            for(var p:w.getPlayers()){
                var q=Quests.byId(quest).orElse(null);var data=QuestDataAttachment.get(p);if(q==null||!data.isActive(quest)||p.squaredDistanceTo(Vec3d.ofCenter(new BlockPos(r.x(),r.y(),r.z())))>26*26)continue;
                for(int i=0;i<q.objectives().size();i++)if(q.objectives().get(i).type()==QuestObjectiveType.DEFEAT_BOSS&&QuestRules.stepOpen(q,data,i)&&data.progress(quest,i)==0)needed=true;
            }
            if(!needed){absent.remove(n);continue;}
            var state=CityWorldState.get(s.getOverworld());var id=state.guardians.get(key(n));
            if(id!=null&&w.getEntity(id) instanceof com.aetheria.expansion.RealmBossEntity b&&b.isAlive()){absent.remove(n);continue;}
            if(absent.merge(n,1,Integer::sum)<3)continue;
            var type=List.of(com.aetheria.expansion.RealmBosses.ASTRAL,com.aetheria.expansion.RealmBosses.CINDER,com.aetheria.expansion.RealmBosses.TIDE,com.aetheria.expansion.RealmBosses.ROOT,com.aetheria.expansion.RealmBosses.VOID).get(n-1);
            var boss=type.create(w);if(boss==null)continue;boss.refreshPositionAndAngles(r.x()+.5,r.y()+1,r.z()-7.5,0,0);boss.addCommandTag("aetheria_"+key(n));
            if(w.spawnEntity(boss)){com.aetheria.registry.ModSounds.play(w,boss.getPos(),"portal_rise",net.minecraft.sound.SoundCategory.HOSTILE,2F,.9F);com.aetheria.expansion.BossEffects.nova(w,boss.getPos(),6,boss.fxPalette());state.guardians.put(key(n),boss.getUuid());state.markDirty();absent.remove(n);Aetheria.LOGGER.info("[Seal] guardian number={} uuid={} hp={}",n,boss.getUuid(),boss.getHealth());}
        }
    }
    public static String arenaOf(net.minecraft.entity.LivingEntity victim){
        var s=victim.getServer();if(s==null)return "";
        if(victim.getWorld().getRegistryKey()==net.minecraft.world.World.END&&victim.getCommandTags().contains("aetheria_end"))return "end";
        var finalSite=region(s,6);if(finalSite!=null&&victim.getWorld()==s.getOverworld()&&victim.getCommandTags().contains("aetheria_final")&&Math.hypot(victim.getX()-finalSite.x(),victim.getZ()-finalSite.z())<=finalSite.radius()+1)return "final";
        for(int n=1;n<=5;n++){var r=region(s,n);if(r!=null&&victim.getWorld()==world(s,n)&&victim.getCommandTags().contains("aetheria_"+key(n))&&Math.hypot(victim.getX()-r.x(),victim.getZ()-r.z())<=r.radius()+1)return key(n);}
        // The chapters of Asphodel are won in the hall (a Charon met wandering a soul sand valley is not the ferryman's).
        if(com.aetheria.underworld.AsphodelCitadel.inHall(victim))return "asphodel";
        return "";
    }
    private SealSanctuaries(){}
}
