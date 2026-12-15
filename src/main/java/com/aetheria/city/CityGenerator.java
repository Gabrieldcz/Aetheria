package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.quests.StoryNpcs;
import com.aetheria.entity.StoryNpcEntity;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.world.Heightmap;
import net.minecraft.structure.*;
import net.minecraft.structure.processor.BlockIgnoreStructureProcessor;
import java.util.*;
import static net.minecraft.server.command.CommandManager.*;

/** Amostras de altura limitadas e preparo do terreno em etapas, um local persistido por cidade. */
public final class CityGenerator {
 private static final int CITY_FLAGS=Block.NOTIFY_LISTENERS|Block.SKIP_DROPS;
 private static final List<String> IDS=List.of("limiar","vidral","forjaluto","mare_vela");
 private static final Map<ServerWorld,Job> jobs=new HashMap<>();
 private static final Set<String> failed=new HashSet<>();
 /** Shaped columns reach this far from the centre: the level town (|x|,|z| <= 56, eight more round the corners) and an apron up to 56 wide (F11; it was 30). */
 static final int APRON=56,HALF=56+8+APRON;
 /** The columns whose middle height sets a planned town's floor (prefetched before the job starts). */
 static final int[][] FLOOR_SAMPLES={{0,0},{-48,-48},{48,-48},{48,48},{-48,48},{0,-52},{0,52},{-52,0},{52,0}};
 static double reach(int x,int z){return Math.hypot(Math.max(0,Math.abs(x)-56),Math.max(0,Math.abs(z)-56))-8;}
 private static class Job {
  final ServerWorld w;final CityBlueprint b;final CityRegion r;int column,piece,slice,settle,finish,regrow,resident;boolean terrain,finished;
  CityTerrain.Site site;CityTerrain.Cleanup cleanup;
  /** What the last tick of the terrain stage spent its time on (for the slow-tick log). */
  String last="";
  Job(ServerWorld w,CityBlueprint b,CityRegion r){this.w=w;this.b=b;this.r=r;}
 }
 /** True enquanto uma das quatro cidades está sendo construída ou ampliada (a capital espera a vez dela). */
 public static boolean busy(ServerWorld w){return jobs.containsKey(w)||CityOutskirts.busy();}
 static boolean jobRunning(ServerWorld w){return jobs.containsKey(w);}
 /** O cemitério foi colocado, ou não se achou local para ele: de um jeito ou de outro, o terreno em volta da cidade já tem dono. */
 static boolean catacombsSettled(ServerWorld w,String id){return CityWorldState.get(w).catacombs.containsKey(id)||failed.contains("catacombs_"+id);}
 public static boolean protectedAt(ServerWorld w,BlockPos p){return CityWorldState.get(w).cities.values().stream().anyMatch(r->r.contains(p.getX(),p.getY(),p.getZ()));}
 public static boolean blocksSpawn(ServerWorld w,BlockPos p,net.minecraft.entity.SpawnReason reason,net.minecraft.entity.EntityType<?> type){if(type.getSpawnGroup()!=net.minecraft.entity.SpawnGroup.MONSTER||reason!=net.minecraft.entity.SpawnReason.NATURAL&&reason!=net.minecraft.entity.SpawnReason.CHUNK_GENERATION||w.getRegistryKey()!=net.minecraft.world.World.OVERWORLD)return false;for(var r:CityWorldState.get(w).cities.values())if(r.blocksSpawn(true,true,p.getX(),p.getY(),p.getZ()))return true;return false;} // as duas flags já são sabidamente true aqui
 public static void init(){
  SealSanctuaries.init();SealTrials.init();CityOutskirts.init();CityRoads.init();CityTravellers.init();
  ServerLifecycleEvents.SERVER_STOPPED.register(s->{jobs.clear();failed.clear();});
  // F11 item 6: the first townsperson made on a server cost 52-59 ms of a generation tick (the next ones a few ms):
  // the villager's classes loading. One made and dropped as the server starts, before any tick, pays that there.
  ServerLifecycleEvents.SERVER_STARTED.register(s->{
   long t=System.nanoTime();var n=com.aetheria.quests.StoryNpcs.TYPES.values().iterator().next().create(s.getOverworld());if(n!=null)n.discard();
   Aetheria.LOGGER.info("[City] townsfolk warm-up {} ms",(System.nanoTime()-t)/1_000_000);
  });
  ServerTickEvents.END_SERVER_TICK.register(s->{
   var w=s.getOverworld();
   // Os santuários compartilham o ciclo de vida do gerador de cidades, com um job de blueprint finito à parte.
   if(!jobs.containsKey(w)&&CityWorldState.get(w).cities.values().stream().filter(r->r.built()&&IDS.contains(r.id())).count()==4)SealSanctuaries.tick(s);
   delayedCleanup(w);
   // Cemitério e catacumbas fora de cada cidade pronta, uma cidade por vez (também em mundos construídos antes de eles existirem).
   if(!jobs.containsKey(w)&&!CityOutskirts.busy()&&s.getTicks()%100==0){
    var state=CityWorldState.get(w);boolean laid=false;
    for(var r:state.cities.values())if(r.built()&&IDS.contains(r.id())&&!state.catacombs.containsKey(r.id())&&!failed.contains("catacombs_"+r.id())){
     CityCatacombs.ensure(w,r);if(!state.catacombs.containsKey(r.id()))failed.add("catacombs_"+r.id());laid=true;break;}
    if(!laid)for(var id:IDS){var r=state.cities.get(id);if((r==null||!r.built())&&!failed.contains(id)){start(w,id,false);break;}}
   }
   if(!relocations.isEmpty()&&!jobs.containsKey(w)&&!CityOutskirts.busy()){var it=relocations.entrySet().iterator();var e=it.next();it.remove();relocate(w,e.getKey(),e.getValue()[0],e.getValue()[1],e.getValue()[2]==1);}
   var j=jobs.get(w);long t0=System.nanoTime();if(j!=null)try{String pass=j.finished?" settle="+j.settle:!j.terrain?"":j.piece<j.b.pieces().size()?" piece":" pass="+j.finish;advance(j);CityTerrain.slow("city "+j.b.id()+j.last+pass+" terrain="+j.terrain+" piece="+j.piece+" finish="+j.finish,t0);}catch(Exception e){jobs.remove(w);failed.add(j.b.id());Aetheria.LOGGER.error("[City] generation failed {}",j.b.id(),e);}
  });
  CommandRegistrationCallback.EVENT.register((dispatcher,registry,environment)->{
   var city=literal("city");
   city.then(literal("build").then(argument("id",com.mojang.brigadier.arguments.StringArgumentType.word())
    .suggests((c,b)->net.minecraft.command.CommandSource.suggestMatching(IDS,b))
    .executes(c->{var source=c.getSource();if(source.getWorld()!=source.getServer().getOverworld())return 0;return start(source.getWorld(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"id"),true)?1:0;})));
   city.then(literal("tp").then(argument("id",com.mojang.brigadier.arguments.StringArgumentType.word())
    .suggests((c,b)->net.minecraft.command.CommandSource.suggestMatching(IDS,b))
    .executes(c->teleport(c.getSource(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"id")))));
   city.then(literal("catacombs").then(argument("id",com.mojang.brigadier.arguments.StringArgumentType.word())
    .suggests((c,b)->net.minecraft.command.CommandSource.suggestMatching(IDS,b))
    .executes(c->{String id=com.mojang.brigadier.arguments.StringArgumentType.getString(c,"id");var at=CityCatacombs.entrance(c.getSource().getWorld(),id);
     var player=c.getSource().getPlayerOrThrow();
     // O QA lê o resultado de volta pelo nível: 0 quando esta cidade ainda não tem catacumbas, senão 1000 + peças colocadas.
     var start=CityCatacombs.PLACED.get(id);player.addExperienceLevels((at==null?0:1000+(start==null?0:start.getChildren().size()))-player.experienceLevel); // somar, não definir: só isso ressincroniza o cliente
     if(at==null)return 0;
     var w=c.getSource().getWorld();int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,at.getX(),at.getZ());
     player.teleport(w,at.getX()+.5,y+12,at.getZ()-20.5,Set.of(),0,35);return 1;})));
   city.then(literal("outskirts").then(argument("id",com.mojang.brigadier.arguments.StringArgumentType.word())
    .suggests((c,b)->net.minecraft.command.CommandSource.suggestMatching(IDS,b))
    .executes(c->{var source=c.getSource();if(source.getWorld()!=source.getServer().getOverworld())return 0;return CityOutskirts.start(source.getWorld(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"id"),true)?1:0;})));
   // QA: a auditoria do terreno (nível: 1, +100000 construída, +200000 com distritos externos, + coisas deixadas flutuando) e uma reconstrução em outro bioma.
   city.then(literal("terrain").then(argument("id",com.mojang.brigadier.arguments.StringArgumentType.word())
    .executes(c->{var w=c.getSource().getServer().getOverworld();var r=CityWorldState.get(w).cities.get(com.mojang.brigadier.arguments.StringArgumentType.getString(c,"id"));
     int level=0;if(r!=null){level=1+(r.built()?100000:0)+(CityOutskirts.expanded(r)?200000:0);if(r.built())level+=Math.min(99998,CityTerrain.audit(w,r));}
     var player=c.getSource().getPlayer();if(player!=null)player.addExperienceLevels(level-player.experienceLevel);return r==null?0:1;})));
   city.then(literal("status").then(argument("id",com.mojang.brigadier.arguments.StringArgumentType.word())
    .executes(c->{var w=c.getSource().getServer().getOverworld();var r=CityWorldState.get(w).cities.get(com.mojang.brigadier.arguments.StringArgumentType.getString(c,"id"));
     int level=r==null||relocations.containsKey(r.id())?0:1+(r.built()?100000:0)+(CityOutskirts.expanded(r)?200000:0);
     var player=c.getSource().getPlayer();if(player!=null)player.addExperienceLevels(level-player.experienceLevel);return r==null?0:1;})));
   city.then(literal("relocate").then(argument("id",com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c,b)->net.minecraft.command.CommandSource.suggestMatching(IDS,b))
    .then(argument("biome",net.minecraft.command.argument.IdentifierArgumentType.identifier())
    .then(argument("outer",com.mojang.brigadier.arguments.BoolArgumentType.bool())
    .executes(c->{boolean outer=com.mojang.brigadier.arguments.BoolArgumentType.getBool(c,"outer");var w=c.getSource().getServer().getOverworld();String id=com.mojang.brigadier.arguments.StringArgumentType.getString(c,"id");var biome=net.minecraft.command.argument.IdentifierArgumentType.getIdentifier(c,"biome");
     if(!IDS.contains(id))return 0;
     // Procura a partir de um anel de pontos a 1,5-3 km, um lugar bem dentro do bioma (na superfície, nos quatro cantos) e longe de toda cidade.
     var state=CityWorldState.get(w);var spawn=w.getSpawnPos();BlockPos at=null;
     search:for(int ring=900;ring<=3000;ring+=700)for(int k=0;k<8;k++){double a=Math.PI/4*k;
      var origin=spawn.add((int)(ring*Math.cos(a)),0,(int)(ring*Math.sin(a)));
      var found=w.locateBiome(b->b.matchesId(biome),origin,1200,32,64);if(found==null)continue;
      // A borda mais próxima do bioma fica de frente para o ponto de busca: avança 70 blocos, para dentro dele.
      var e=found.getFirst();double dx=e.getX()-origin.getX(),dz=e.getZ()-origin.getZ(),len=Math.max(1,Math.hypot(dx,dz));
      var p=new BlockPos(e.getX()+(int)(70*dx/len),0,e.getZ()+(int)(70*dz/len));int score=0;
      for(int[] d:new int[][]{{0,0},{-40,-40},{40,-40},{40,40},{-40,40}}){int px=p.getX()+d[0],pz=p.getZ()+d[1];w.getChunk(px>>4,pz>>4);
       int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,px,pz);if(w.getBiome(new BlockPos(px,y,pz)).matchesId(biome))score++;}
      boolean clear=true;for(var o:state.cities.values())if(!o.id().equals(id)&&Math.abs(o.x()-p.getX())<o.radius()+300&&Math.abs(o.z()-p.getZ())<o.radius()+300)clear=false;
      for(var o:spots)if(Math.abs(o[0]-p.getX())<400&&Math.abs(o[1]-p.getZ())<400)clear=false;
      if(clear&&score>=3){at=p;break search;}}
     if(at==null){Aetheria.LOGGER.warn("[City] relocate id={} biome={} not found",id,biome);return 0;}
     relocations.put(id,new int[]{at.getX(),at.getZ(),outer?1:0});spots.add(new int[]{at.getX(),at.getZ()});
     Aetheria.LOGGER.info("[City] relocate id={} biome={} at={} {} (queued)",id,biome,at.getX(),at.getZ());return 1;})))));
   dispatcher.register(literal("aetheria").requires(source->source.hasPermissionLevel(2)).then(city));
  });
 }
 private static int teleport(ServerCommandSource s,String id)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
  var w=s.getServer().getOverworld();var r=CityWorldState.get(w).cities.get(id);if(r==null||!r.built())return 0;
  s.getPlayerOrThrow().teleport(w,r.x()+.5,r.y()+1,r.z()+54.5,Set.of(),180,0);return 1;
 }
 /** Só QA: cidades na fila para serem reconstruídas em outro lugar (`/aetheria city relocate`), id -> x, z. */
 private static final Map<String,int[]> relocations=new LinkedHashMap<>();
 private static final List<int[]> spots=new ArrayList<>();
 private static void relocate(ServerWorld w,String id,int x,int z,boolean outer){
  var b=CityBlueprint.load(w,id);var state=CityWorldState.get(w);
  state.cities.put(id,siteAt(w,b,x,z));failed.remove(id);
  if(!start(w,id,true))Aetheria.LOGGER.warn("[City] relocate id={} could not start",id);
  // Sem distritos externos (QA da rampa da própria cidade), nenhum começa ali enquanto alguém olha em volta.
  else if(!outer){state.outskirts.put(id,CityOutskirts.VERSION);state.markDirty();}
 }
 private static boolean start(ServerWorld w,String id,boolean rebuild){
  if(CitySiting.pending())return false; // a new world's sites are still being drawn
  if(!IDS.contains(id)||jobs.containsKey(w)||CityOutskirts.busy())return false;
  var b=CityBlueprint.load(w,id);var state=CityWorldState.get(w);var r=state.cities.get(id);
  if(r!=null&&r.built()&&!rebuild)return false;
  // Inícios automáticos esperam os chunks candidatos fora da thread em vez de gerá-los aqui (um travamento de 3 s cada).
  if(r==null&&!rebuild&&!com.aetheria.util.ChunkPrefetch.ready(w,siteColumns(w,b)))return false;
  // F11 item 2: a town founded now gets its own bowed streets (CityLayout); one already standing keeps its grid.
  if(r==null){r=site(w,b);CityLayout.found(w,id,b);}
  // Uma reconstrução recomeça pela primeira muralha; os distritos externos vêm depois, mais uma vez.
  r=new CityRegion(r.id(),r.name(),r.subtitle(),r.x(),r.y(),r.z(),b.radius(),false);state.outskirts.remove(id);
  state.put(r);CityWorldState.saveNow(w);jobs.put(w,new Job(w,b,r));
  Aetheria.LOGGER.info("[City] start id={} center={} {} {} rebuild={}",id,r.x(),r.y(),r.z(),rebuild);return true;
 }
 /** Toda coluna que {@link #site} pode amostrar: os quatro cantos de cada um dos seus quatro candidatos. */
 private static int[][] siteColumns(ServerWorld w,CityBlueprint b){
  var spawn=w.getSpawnPos();int x=spawn.getX()+b.offsetX(),z=spawn.getZ()+b.offsetZ();var out=new ArrayList<int[]>();
  var planned=CitySiting.centre(b.id());
  if(planned!=null){for(int[] d:FLOOR_SAMPLES)out.add(new int[]{planned[0]+d[0],planned[1]+d[1]});return out.toArray(int[][]::new);}
  for(int attempt=0;attempt<4;attempt++){
   for(int[] d:new int[][]{{-48,-48},{48,-48},{48,48},{-48,48}})out.add(new int[]{x+d[0],z+d[1]});
   x+=Integer.signum(b.offsetX())*b.waterStep();z+=Integer.signum(b.offsetZ())*b.waterStep();
  }
  return out.toArray(int[][]::new);
 }
 private static CityRegion site(ServerWorld w,CityBlueprint b){
  var planned=CitySiting.centre(b.id());
  if(planned!=null)return siteAt(w,b,planned[0],planned[1]);
  var spawn=w.getSpawnPos();int x=spawn.getX()+b.offsetX(),z=spawn.getZ()+b.offsetZ(),y=w.getSeaLevel()+2,samples=0;
  for(int attempt=0;attempt<4;attempt++){
   int max=w.getBottomY()+1,min=w.getTopY();boolean dry=true;
   for(int[] delta:new int[][]{{-48,-48},{48,-48},{48,48},{-48,48}}){
    int px=x+delta[0],pz=z+delta[1];w.getChunk(px>>4,pz>>4);int h=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,px,pz);samples++;
    max=Math.max(max,h);min=Math.min(min,h);if(!w.getFluidState(new BlockPos(px,h-1,pz)).isEmpty())dry=false;
   }
   // Não erguer a cidade inteira até o topo de uma árvore/um canto alto. Cortar o lado alto em vez disso.
   y=Math.min(w.getTopY()-42,Math.max(w.getSeaLevel()+2,min+1));
   Aetheria.LOGGER.info("[City] site id={} candidate={} relative=({}, {}) samples={} dry={} floor={} sampledLow={} sampledHigh={}",b.id(),attempt,x-spawn.getX(),z-spawn.getZ(),samples,dry,y,min,max);
   if(dry||attempt==3)break;
   x+=Integer.signum(b.offsetX())*b.waterStep();z+=Integer.signum(b.offsetZ())*b.waterStep();
  }
  return new CityRegion(b.id(),b.name(),b.subtitle(),x,y,z,b.radius(),false);
 }
 private static CityRegion siteAt(ServerWorld w,CityBlueprint b,int x,int z){
  // F11: the floor sits at the middle height of nine columns over the town, so it cuts about as much as it fills.
  var heights=new ArrayList<Integer>();
  for(int[] delta:FLOOR_SAMPLES){int px=x+delta[0],pz=z+delta[1];w.getChunk(px>>4,pz>>4);
   heights.add(CityTerrain.survey(w,px,pz).y());}
  Collections.sort(heights);
  int y=Math.min(w.getTopY()-42,Math.max(w.getSeaLevel()+2,heights.get(4)+1));
  Aetheria.LOGGER.info("[City] site id={} relocated to {} {} floor={}",b.id(),x,z,y);
  return new CityRegion(b.id(),b.name(),b.subtitle(),x,y,z,b.radius(),false);
 }
 private static void set(Job j,int x,int y,int z,BlockState state){var p=new BlockPos(j.r.x()+x,j.r.y()+y,j.r.z()+z);if(state.getBlock() instanceof PlantBlock&&!state.canPlaceAt(j.w,p))return;if(!j.w.getBlockState(p).equals(state))j.w.setBlockState(p,state,CITY_FLAGS);}
 /** Mantém os chunks de um canteiro de obras carregados enquanto o job roda; o ticket expira sozinho e nunca é salvo. */
 private static final net.minecraft.server.world.ChunkTicketType<ChunkPos> BUILD=net.minecraft.server.world.ChunkTicketType.create("aetheria_city_build",Comparator.comparingLong(ChunkPos::toLong),300);
 /** Sem isso, cada etapa carregava (ou gerava) os chunks de forma síncrona e os deixava descarregar de novo entre as etapas. */
 static void holdSite(ServerWorld w,int x,int z,int blocks){
  if(w.getTime()%100!=0&&w.getTime()>1)return;
  var center=new ChunkPos(x>>4,z>>4);w.getChunkManager().addTicket(BUILD,center,(blocks>>4)+2,center);
 }
 /** True once every chunk within `blocks` of the town's centre is really loaded, not only wanted by a ticket. */
 static boolean whole(ServerWorld w,CityRegion r,int blocks){
  for(int cx=(r.x()-blocks)>>4;cx<=(r.x()+blocks)>>4;cx++)for(int cz=(r.z()-blocks)>>4;cz<=(r.z()+blocks)>>4;cz++)
   if(w.getChunkManager().getWorldChunk(cx,cz)==null)return false;
  return true;
 }
 private static void advance(Job j){
  j.last="";
  int radius=j.b.radius(),edge=HALF,size=edge*2+1;
  holdSite(j.w,j.r.x(),j.r.z(),HALF+8);
  if(!j.finished&&j.w.getTime()%20==0)for(var e:j.w.getEntitiesByClass(net.minecraft.entity.passive.PassiveEntity.class,cleanupBox(j),e->!(e instanceof net.minecraft.entity.passive.VillagerEntity)))e.discard();
  if(j.finished){
   // Luz e estados dos blocos vizinhos se assentam depois do terreno e dos templates, não antes.
   cleanItems(j);
   if(++j.settle<80)return;
   int remaining=j.w.getEntitiesByClass(net.minecraft.entity.ItemEntity.class,cleanupBox(j),CityGenerator::unownedItem).size();
   if(remaining!=0)throw new IllegalStateException("City loose item cleanup failed: "+remaining);
   var done=new CityRegion(j.r.id(),j.r.name(),j.r.subtitle(),j.r.x(),j.r.y(),j.r.z(),j.r.radius(),true);
   CityWorldState.get(j.w).put(done);
   long te=System.nanoTime();CityEmbellishment.ensure(j.w,done);long embellish=(System.nanoTime()-te)/1_000_000;
   CityWorldState.get(j.w).cleanup.put(j.r.id(),new long[]{j.w.getTime()+100,j.w.getTime()+600,j.w.getTime()+2400});
   long ts=System.nanoTime();CityWorldState.saveNow(j.w);long saved=(System.nanoTime()-ts)/1_000_000;jobs.remove(j.w);
   // F12: the parts of the last tick timed apart (this tick reached 358 ms in the F17 runs).
   Aetheria.LOGGER.info("[City] complete id={} center={} {} {} buildings={} looseItems={} residents={} embellishMs={} saveMs={}",j.b.id(),j.r.x(),j.r.y(),j.r.z(),j.b.pieces().size(),remaining,j.b.residents().stream().map(CityBlueprint.Resident::type).toList(),embellish,saved);return;
  }
  if(!j.terrain){
   // A cidade nivelada e uma rampa que volta até o terreno ao redor (CityTerrain), quarenta colunas moldadas por tick.
   if(j.site==null)j.site=new CityTerrain.Site(j.b.id(),j.r.x(),j.r.y(),j.r.z(),HALF,8,APRON,CityGenerator::reach);
   long tr=System.nanoTime();boolean rim=j.site.sampleRim(j.w,8);tr=System.nanoTime()-tr;
   if(!rim){j.last=" rim="+tr/1_000_000+"ms";return;}
   long tc=System.nanoTime();int shaped=0,visited=0;
   for(int n=0,seen=0;n<40&&seen<2000&&j.column<size*size;seen++,j.column++){
    int x=j.column%size-edge,z=j.column/size-edge;double d=reach(x,z);visited++;
    // Columns past the apron's widest reach are never shaped: skip them before anything reads the ground there (reading
    // a chunk still loading generated it inside the tick: 0.8-1.2 s ticks in F11 QA).
    if(d>APRON)continue;
    if(!j.site.ready(j.w,x,z))break;
    if(d<=0){CityTerrain.town(j.w,j.site,x,z);n++;}
    else if(CityTerrain.apron(j.w,j.site,x,z,d,true))n++;
    shaped=n;
    // A deep cut costs many times a shallow one: the tick also stops after 25 ms of shaping.
    if(System.nanoTime()-tc>25_000_000L){j.column++;break;}
   }
   j.last=" rim="+tr/1_000_000+"ms columns="+(System.nanoTime()-tc)/1_000_000+"ms shaped="+shaped+" visited="+visited+" at="+j.column;
   if(j.column<size*size)return;
   streets(j);wall(j);j.terrain=true;
   // Todos os chunks da cidade já foram carregados; remove só os moradores que pertencem a esta reconstrução.
   for(var e:j.w.getEntitiesByClass(StoryNpcEntity.class,new Box(j.r.x()-radius,j.w.getBottomY(),j.r.z()-radius,j.r.x()+radius+1,j.w.getTopY(),j.r.z()+radius+1),e->e.getCommandTags().contains("aetheria_city_"+j.b.id())))e.discard();
   place(j,j.b.plaza(),-17,0,-17);return;
  }
  if(j.piece<j.b.pieces().size()){var p=j.b.pieces().get(j.piece);
   // A large piece goes down in horizontal layers, one a tick: whole, the first big ones took 51-62 ms (F12).
   if(placeLayer(j,p.template(),p.x(),p.y(),p.z(),j.slice)){j.piece++;j.slice=0;}else j.slice++;
   j.last=" layer="+j.slice;return;}
  // As passadas de acabamento dividiam um único tick (um travamento longo do servidor); agora cada uma tem o seu, na mesma ordem.
  switch(j.finish){
   case 0->gardens(j);case 1->avenueGardens(j);case 2->approaches(j);case 3->streetDetails(j);case 4->districtDetails(j);
   case 5->CityStreets.pave(j.w,j.r,j.b,true);
   case 6->{ // plantas e algumas árvores pequenas do bioma de volta na rampa
    for(int n=0;n<12&&j.regrow<j.site.n;n++,j.regrow++)CityTerrain.regrow(j.w,j.site,j.regrow-j.site.half);
    if(j.regrow<j.site.n)return;}
   case 7->{ // por último: o que o corte deixou pendurado, alguns chunks por tick
    if(j.cleanup==null)j.cleanup=CityTerrain.cleanupOf(j.w,j.site,(x,z)->false,j.r);
    j.last=" cleanupPhase="+j.cleanup.phase();
    if(!j.cleanup.step())return;}
   default->{ // the residents, one a tick (all at once took 55 ms in F11 QA)
    if(j.resident<j.b.residents().size()){long tr=System.nanoTime();resident(j,j.b.residents().get(j.resident++));j.last=" resident="+(System.nanoTime()-tr)/1_000_000+"ms";return;}
    j.finished=true;}
  }
  j.finish++;
 }
 private static Box cleanupBox(Job j){return new Box(j.r.x()-80,j.r.y()-40,j.r.z()-80,j.r.x()+81,j.r.y()+41,j.r.z()+81);}
 private static void cleanItems(Job j){for(var e:j.w.getEntitiesByClass(net.minecraft.entity.ItemEntity.class,cleanupBox(j),CityGenerator::unownedItem))e.discard();}
 private static boolean unownedItem(net.minecraft.entity.ItemEntity e){var n=new net.minecraft.nbt.NbtCompound();e.writeCustomDataToNbt(n);return !n.containsUuid("Owner")&&!n.containsUuid("Thrower");}
 private static void delayedCleanup(ServerWorld w){
  var state=CityWorldState.get(w);
  for(var entry:state.cleanup.entrySet()){
   var r=state.cities.get(entry.getKey());if(r==null)continue;
   var due=entry.getValue();
   for(int i=0;i<due.length;i++)if(due[i]>0&&w.getTime()>=due[i]){
    // Espera os chunks da cidade estarem carregados de qualquer forma, em vez de carregar 121 chunks só para apagar itens largados.
    boolean loaded=true;for(int x=(r.x()-80)>>4;x<=(r.x()+80)>>4&&loaded;x++)for(int z=(r.z()-80)>>4;z<=(r.z()+80)>>4;z++)if(!w.isChunkLoaded(x,z)){loaded=false;break;}
    if(!loaded)break;
    var items=w.getEntitiesByClass(net.minecraft.entity.ItemEntity.class,new Box(r.x()-80,r.y()-40,r.z()-80,r.x()+81,r.y()+41,r.z()+81),CityGenerator::unownedItem);
    items.forEach(net.minecraft.entity.Entity::discard);due[i]=0;state.markDirty();
    Aetheria.LOGGER.info("[City] delayed cleanup id={} seconds={} removed={}",r.id(),new int[]{5,30,120}[i],items.size());
   }
  }
 }
 /**
  * F11 item 4: a town founded after F11 (it has its own street bends) draws its furniture from the world's seed; one
  * founded before keeps the old fixed places. Null for the latter.
  */
 private static Random decor(Job j,int salt){
  if(!CityWorldState.get(j.w).bends.containsKey(j.b.id()))return null;
  return new Random(CityLayout.mix(CitySiting.salt()^j.b.id().hashCode()*0x9E3779B97F4A7C15L,salt));
 }
 private static BlockPos at(Job j,int x,int y,int z){return new BlockPos(j.r.x()+x,j.r.y()+y,j.r.z()+z);}
 /** A spot a few blocks either way of `z` on the avenue column `x`, off every street and with nothing standing there yet. */
 private static int spot(Job j,CityLayout L,int x,int z,Random rnd){
  for(int n=0;n<6;n++){int c=z+rnd.nextInt(9)-4;
   if(L.dz(x,c)>3&&L.dz(x,c+1)>3&&j.w.getBlockState(at(j,x,1,c)).isAir()&&j.w.getBlockState(at(j,x,1,c+1)).isAir()&&j.w.getBlockState(at(j,x,0,c)).isSolidBlock(j.w,at(j,x,0,c)))return c;}
  return Integer.MIN_VALUE;
 }
 /** One of the avenue's props, two blocks long in z: a bench, barrels by a log, a hay rick, a woodpile or a crate stack. */
 private static void prop(Job j,int kind,int x,int z){
  switch(kind){
   case 0->{var s=Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING,x<0?Direction.WEST:Direction.EAST);set(j,x,1,z,s);set(j,x,1,z+1,s);}
   case 1->{set(j,x,1,z,Blocks.BARREL.getDefaultState());set(j,x,1,z+1,Blocks.STRIPPED_OAK_LOG.getDefaultState());}
   case 2->{set(j,x,1,z,Blocks.HAY_BLOCK.getDefaultState());set(j,x,1,z+1,Blocks.HAY_BLOCK.getDefaultState());set(j,x,2,z,Blocks.HAY_BLOCK.getDefaultState());}
   case 3->{var log=Blocks.OAK_LOG.getDefaultState().with(PillarBlock.AXIS,Direction.Axis.Z);set(j,x,1,z,log);set(j,x,1,z+1,log);set(j,x,2,z,Blocks.SPRUCE_SLAB.getDefaultState());}
   default->{set(j,x,1,z,Blocks.BARREL.getDefaultState());set(j,x,1,z+1,Blocks.BARREL.getDefaultState());set(j,x,2,z+1,Blocks.BARREL.getDefaultState());set(j,x,2,z,Blocks.LANTERN.getDefaultState());}
  }
 }
 private static void streetDetails(Job j){
  var rnd=decor(j,1);if(rnd==null){streetDetailsFixed(j);return;}
  var color=switch(j.b.id()){case "limiar"->Blocks.RED_WOOL;case "forjaluto"->Blocks.ORANGE_WOOL;case "mare_vela"->Blocks.CYAN_WOOL;default->Blocks.PURPLE_WOOL;};
  var L=CityLayout.of(j.w,j.b.id(),j.b);
  for(int z:new int[]{-48,-16,16,48}){
   // The avenue's corners: what stands there, and a few blocks either way; now and then nothing.
   for(int x:new int[]{-62,62})if(rnd.nextInt(6)>0){int c=spot(j,L,x,z,rnd);if(c!=Integer.MIN_VALUE)prop(j,rnd.nextInt(5),x,c);}
   // The flags hang over their street's verge, wherever the street has bent to.
   int fz=z+rnd.nextInt(5)-2,fx=L.nsCentre(-30,fz)-2;
   set(j,fx,4,fz,color.getDefaultState());set(j,fx,3,fz,Blocks.OAK_FENCE.getDefaultState());
  }
  // The market's two stalls slide along its front, their goods drawn; the canopies keep the town's colour.
  var goods=new Block[]{Blocks.BARREL,Blocks.HAY_BLOCK,Blocks.MELON,Blocks.PUMPKIN,Blocks.COMPOSTER,Blocks.BARREL};
  for(int x:new int[]{-12+rnd.nextInt(3),6+rnd.nextInt(3)}){
   for(int n=0;n<5;n++){set(j,x+n,1,21,goods[rnd.nextInt(goods.length)].getDefaultState());set(j,x+n,4,21,(rnd.nextInt(4)==0?Blocks.WHITE_WOOL:color).getDefaultState());}
   for(int n:new int[]{0,4})for(int y=1;y<=3;y++)set(j,x+n,y,21,Blocks.OAK_FENCE.getDefaultState());
  }
  var feed=new Block[]{Blocks.HAY_BLOCK,Blocks.HAY_BLOCK,Blocks.BARREL,Blocks.PUMPKIN};
  for(int x=38;x<=42;x++){set(j,x,1,34,Blocks.SPRUCE_SLAB.getDefaultState());set(j,x,2,34,feed[rnd.nextInt(feed.length)].getDefaultState());}
  var tools=new Block[]{Blocks.GRINDSTONE,Blocks.SMITHING_TABLE,Blocks.FLETCHING_TABLE,Blocks.GRINDSTONE};
  for(int x:new int[]{38,42})for(int z:new int[]{33,35})set(j,x,1,z,tools[rnd.nextInt(tools.length)].getDefaultState());
 }
 private static void streetDetailsFixed(Job j){
  var color=switch(j.b.id()){case "limiar"->Blocks.RED_WOOL;case "forjaluto"->Blocks.ORANGE_WOOL;case "mare_vela"->Blocks.CYAN_WOOL;default->Blocks.PURPLE_WOOL;};
  // Esquinas e a borda do mercado têm funções definidas; mantém livre a rua de três blocos de largura.
  for(int z:new int[]{-48,-16,16,48}){
   set(j,-62,1,z,Blocks.SPRUCE_STAIRS.getDefaultState());set(j,-62,1,z+1,Blocks.SPRUCE_STAIRS.getDefaultState());
   set(j,62,1,z,Blocks.BARREL.getDefaultState());set(j,62,1,z+1,Blocks.STRIPPED_OAK_LOG.getDefaultState());
   set(j,-32,4,z,color.getDefaultState());set(j,-32,3,z,Blocks.OAK_FENCE.getDefaultState());
  }
  for(int x:new int[]{-12,8}){
   for(int n=0;n<5;n++){set(j,x+n,1,21,Blocks.BARREL.getDefaultState());set(j,x+n,4,21,color.getDefaultState());}
   for(int n:new int[]{0,4})for(int y=1;y<=3;y++)set(j,x+n,y,21,Blocks.OAK_FENCE.getDefaultState());
  }
  for(int x=38;x<=42;x++){set(j,x,1,34,Blocks.SPRUCE_SLAB.getDefaultState());set(j,x,2,34,Blocks.HAY_BLOCK.getDefaultState());}
  for(int x:new int[]{38,42})for(int z:new int[]{33,35})set(j,x,1,z,Blocks.GRINDSTONE.getDefaultState());
 }
 private static void districtDetails(Job j){
  if(j.b.id().equals("forjaluto")){
   // Leste: depósito de carvão ao lado da forja, com uma faixa de carga coberta.
   for(int x=35;x<=49;x++)for(int z=-31;z<=-25;z++)set(j,x,0,z,Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
   var rnd=decor(j,3);
   for(int x:new int[]{36,44})for(int z=-30;z<=-27;z++){set(j,x,1,z,Blocks.COAL_BLOCK.getDefaultState());set(j,x+1,1,z,Blocks.COAL_BLOCK.getDefaultState());if(rnd==null?z%2==0:rnd.nextBoolean())set(j,x+(rnd==null?0:rnd.nextInt(2)),2,z,Blocks.COAL_BLOCK.getDefaultState());}
   for(int x:new int[]{34,50})for(int z:new int[]{-32,-24}){for(int y=1;y<=4;y++)set(j,x,y,z,Blocks.DARK_OAK_FENCE.getDefaultState());set(j,x,5,z,Blocks.LANTERN.getDefaultState());}
   for(int x=34;x<=50;x++)for(int z=-32;z<=-24;z++)if(z==-32||z==-24)set(j,x,4,z,Blocks.DARK_OAK_SLAB.getDefaultState());
   int ax=rnd==null?40:39+rnd.nextInt(3);
   set(j,ax,1,-29,Blocks.ANVIL.getDefaultState());set(j,ax+1,1,-29,Blocks.BLAST_FURNACE.getDefaultState());
  }else if(j.b.id().equals("mare_vela")){
   // Cais abrigado da cidade: bacia de água delimitada, ponte de travessia e frades de amarração com lanterna.
   for(int x=-20;x<=20;x++)for(int z=25;z<=33;z++){
    set(j,x,-2,z,Blocks.PRISMARINE_BRICKS.getDefaultState());
    set(j,x,-1,z,Blocks.WATER.getDefaultState());
    boolean quay=x==-20||x==20||z==25||z==33||Math.abs(x+2)<=2;
    set(j,x,0,z,quay?Blocks.SPRUCE_PLANKS.getDefaultState():Blocks.WATER.getDefaultState());
   }
   var rnd=decor(j,4);
   // The bollards stand at drawn places along the quay (never on the crossing bridge, |x+2| <= 2).
   int[] bollards=rnd==null?new int[]{-18,-10,6,18}:new int[]{-18+rnd.nextInt(5),-11+rnd.nextInt(5),6+rnd.nextInt(5),14+rnd.nextInt(5)};
   for(int x:bollards)for(int z:new int[]{25,33}){
    set(j,x,1,z,Blocks.OAK_FENCE.getDefaultState());set(j,x,2,z,Blocks.LANTERN.getDefaultState());
   }
   for(int x:rnd==null?new int[]{-15,12}:new int[]{-18+rnd.nextInt(10),5+rnd.nextInt(10)}){set(j,x,1,34,Blocks.BARREL.getDefaultState());set(j,x+1,1,34,Blocks.WHITE_WOOL.getDefaultState());}
   for(int x=-12;x<=12;x+=6){set(j,x,1,18,Blocks.PRISMARINE_WALL.getDefaultState());set(j,x,2,18,Blocks.SEA_LANTERN.getDefaultState());}
  }
 }
 /** Lays layer {@code k} of the piece; true once the last layer (and the jigsaw clean-up) is down. */
 private static boolean placeLayer(Job j,String id,int x,int y,int z,int k){
  var t=j.w.getStructureTemplateManager().getTemplate(Identifier.of(id)).orElseThrow(()->new IllegalStateException("Missing city template "+id));
  var s=t.getSize();int n=com.aetheria.util.CitySiteRules.layers(s.getX(),s.getY(),s.getZ());
  if(n<=1){place(j,id,x,y,z);return true;}
  var p=new BlockPos(j.r.x()+x,j.r.y()+y,j.r.z()+z);
  int y0=p.getY()+s.getY()*k/n,y1=p.getY()+s.getY()*(k+1)/n-1;
  var settings=new StructurePlacementData().setIgnoreEntities(true).addProcessor(BlockIgnoreStructureProcessor.IGNORE_STRUCTURE_BLOCKS)
   .setBoundingBox(new net.minecraft.util.math.BlockBox(p.getX(),y0,p.getZ(),p.getX()+s.getX()-1,y1,p.getZ()+s.getZ()-1));
  t.place(j.w,p,p,settings,j.w.random,CITY_FLAGS);
  if(k<n-1)return false;
  var all=new StructurePlacementData().setIgnoreEntities(true).addProcessor(BlockIgnoreStructureProcessor.IGNORE_STRUCTURE_BLOCKS);
  for(var info:t.getInfosForBlock(p,all,Blocks.JIGSAW))j.w.setBlockState(info.pos(),info.pos().getY()>j.r.y()?Blocks.AIR.getDefaultState():Blocks.STONE_BRICKS.getDefaultState(),CITY_FLAGS);
  return true;
 }
 private static void place(Job j,String id,int x,int y,int z){
  var t=j.w.getStructureTemplateManager().getTemplate(Identifier.of(id)).orElseThrow(()->new IllegalStateException("Missing city template "+id));
  var p=new BlockPos(j.r.x()+x,j.r.y()+y,j.r.z()+z);
  var settings=new StructurePlacementData().setIgnoreEntities(true).addProcessor(BlockIgnoreStructureProcessor.IGNORE_STRUCTURE_BLOCKS);
  if(!t.place(j.w,p,p,settings,j.w.random,CITY_FLAGS))throw new IllegalStateException("Placement failed "+id);
  for(var info:t.getInfosForBlock(p,settings,Blocks.JIGSAW))j.w.setBlockState(info.pos(),info.pos().getY()>j.r.y()?Blocks.AIR.getDefaultState():Blocks.STONE_BRICKS.getDefaultState(),CITY_FLAGS);
 }
 private static void streets(Job j){CityStreets.pave(j.w,j.r,j.b,false);}
 private static void avenueGardens(Job j){
  // Faixas verdes definidas ao lado das ruas e fora da área das casas, não árvores aleatórias.
  var rnd=decor(j,2);
  if(rnd!=null){avenueTrees(j,rnd);return;}
  for(int x:new int[]{-61,61})for(int z:new int[]{-40,-8,24,48}){
   for(int dx=-1;dx<=1;dx++)for(int dz=-2;dz<=2;dz++){
    set(j,x+dx,0,z+dz,Blocks.ROOTED_DIRT.getDefaultState());
    if(Math.abs(dx)==1||Math.abs(dz)==2)set(j,x+dx,1,z+dz,Blocks.MOSSY_COBBLESTONE_WALL.getDefaultState());
   }
   for(int y=1;y<=5;y++)set(j,x,y,z,(j.b.id().equals("vidral")?Blocks.BIRCH_LOG:Blocks.OAK_LOG).getDefaultState());
   for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int y=4;y<=6;y++)if(Math.abs(dx)+Math.abs(dz)+Math.abs(y-5)<=3)set(j,x+dx,y,z+dz,Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true));
   set(j,x,4,z,Blocks.OAK_LOG.getDefaultState());set(j,x,5,z,Blocks.OAK_LOG.getDefaultState());
  }
  for(var g:j.b.gardens())for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++)if(Math.max(Math.abs(dx),Math.abs(dz))==3&&dx!=0&&dz!=0)set(j,g.x()+dx,1,g.z()+dz,Blocks.OAK_FENCE.getDefaultState());
 }
 /** F11 item 4: the avenue's trees of a town founded after F11, each a little along its strip and of its own height and crown. */
 private static void avenueTrees(Job j,Random rnd){
  boolean birch=j.b.id().equals("vidral");
  var log=(birch?Blocks.BIRCH_LOG:Blocks.OAK_LOG).getDefaultState();
  var leaves=(birch?Blocks.BIRCH_LEAVES:rnd.nextInt(3)==0?Blocks.AZALEA_LEAVES:Blocks.OAK_LEAVES).getDefaultState().with(LeavesBlock.PERSISTENT,true);
  for(int x:new int[]{-61,61})for(int z0:new int[]{-40,-8,24,48}){
   int z=Math.max(-40,Math.min(48,z0+rnd.nextInt(7)-3)),h=4+rnd.nextInt(3),reach=rnd.nextInt(3)==0?2:3;
   for(int dx=-1;dx<=1;dx++)for(int dz=-2;dz<=2;dz++){
    set(j,x+dx,0,z+dz,Blocks.ROOTED_DIRT.getDefaultState());
    if(Math.abs(dx)==1||Math.abs(dz)==2)set(j,x+dx,1,z+dz,Blocks.MOSSY_COBBLESTONE_WALL.getDefaultState());
   }
   for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int y=h-1;y<=h+1;y++)if(Math.abs(dx)+Math.abs(dz)+Math.abs(y-h)<=reach)set(j,x+dx,y,z+dz,leaves);
   for(int y=1;y<=h;y++)set(j,x,y,z,log);
  }
  for(var g:j.b.gardens())for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++)if(Math.max(Math.abs(dx),Math.abs(dz))==3&&dx!=0&&dz!=0)set(j,g.x()+dx,1,g.z()+dz,Blocks.OAK_FENCE.getDefaultState());
 }
 private static void wall(Job j){int r=j.b.wall().radius();
  for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
   if(!insideWall(x,z,r)||(insideWall(x-1,z,r)&&insideWall(x+1,z,r)&&insideWall(x,z-1,r)&&insideWall(x,z+1,r)))continue;
   boolean gate=Math.min(Math.abs(x),Math.abs(z))<=j.b.wall().gateHalfWidth();
   for(int y=1;y<=j.b.wall().height();y++)if(!gate||y>3)set(j,x,y,z,Blocks.DEEPSLATE_BRICKS.getDefaultState());
   if((x+z)%4==0){set(j,x,5,z,Blocks.STONE_BRICK_WALL.getDefaultState());if((x+z)%8==0)set(j,x,6,z,Blocks.LANTERN.getDefaultState());}
  }
  // Calçadas elevadas de três blocos de largura seguem pelos portões e protegem da água vizinha.
  for(int v=-3;v<=3;v++)for(int n=58;n<=64;n++){set(j,v,0,n,Blocks.POLISHED_ANDESITE.getDefaultState());set(j,v,0,-n,Blocks.POLISHED_ANDESITE.getDefaultState());set(j,n,0,v,Blocks.POLISHED_ANDESITE.getDefaultState());set(j,-n,0,v,Blocks.POLISHED_ANDESITE.getDefaultState());}
 }
 private static boolean insideWall(int x,int z,int r){return Math.hypot(Math.max(0,Math.abs(x)-(r-8)),Math.max(0,Math.abs(z)-(r-8)))<=8;}
 private static void approaches(Job j){
  // Calçadas elevadas fixas em descida encontram o chão sólido existente sem consultas ao mapa de altura.
  for(int[] direction:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
   for(int n=1;n<=Math.min(32,j.b.wall().approachLength());n++){
    int d=j.b.radius()+n,dy=-n;var center=new BlockPos(j.r.x()+direction[0]*d,j.r.y()+dy,j.r.z()+direction[1]*d);
    if(meetsRoad(j.w,center.up()))break; // a rampa já sobe até a estrada aqui
    boolean grounded=j.w.getBlockState(center).isFullCube(j.w,center);
    for(int side=-2;side<=2;side++){
     int x=direction[0]*d+direction[1]*side,z=direction[1]*d+direction[0]*side;
     for(int h=dy+1;h<=dy+4;h++)set(j,x,h,z,Blocks.AIR.getDefaultState());
     var facing=direction[0]>0?Direction.WEST:direction[0]<0?Direction.EAST:direction[1]>0?Direction.NORTH:Direction.SOUTH;
     set(j,x,dy,z,Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING,facing));
     for(int h=dy-1;j.r.y()+h>=j.w.getBottomY();h--){var q=new BlockPos(j.r.x()+x,j.r.y()+h,j.r.z()+z);if(j.w.getBlockState(q).isFullCube(j.w,q))break;set(j,x,h,z,Blocks.DEEPSLATE_BRICKS.getDefaultState());}
    }
    if(grounded)break;
   }
  }
 }
 /** Chão (não ar, água nem plantas) num degrau de uma calçada elevada: ali o terreno encontra a estrada. */
 static boolean meetsRoad(ServerWorld w,BlockPos p){var s=w.getBlockState(p);return !s.isAir()&&!s.isReplaceable()&&s.getFluidState().isEmpty();}
 private static void gardens(Job j){for(var g:j.b.gardens())for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
   set(j,g.x()+x,0,g.z()+z,Blocks.MOSS_BLOCK.getDefaultState());if((x+z)%2==0)set(j,g.x()+x,1,g.z()+z,Blocks.AZALEA.getDefaultState());
  }}
 private static void resident(Job j,CityBlueprint.Resident r){{
  long t=System.nanoTime();var n=StoryNpcs.TYPES.get(r.type()).create(j.w);if(n==null)throw new IllegalStateException("Resident absent "+r.type());long made=System.nanoTime()-t;
  n.refreshPositionAndAngles(j.r.x()+r.x()+.5,j.r.y()+1,j.r.z()+r.z()+.5,180,0);n.addCommandTag("aetheria_city_"+j.b.id());n.setPersistent();
  if(!j.w.spawnEntity(n))throw new IllegalStateException("Resident spawn failed");
  Aetheria.LOGGER.info("[City] resident city={} npc={} uuid={} createMs={} spawnMs={}",j.b.id(),r.type(),n.getUuid(),made/100_000/10.0,(System.nanoTime()-t-made)/100_000/10.0);
 }}
 private CityGenerator(){}
}
