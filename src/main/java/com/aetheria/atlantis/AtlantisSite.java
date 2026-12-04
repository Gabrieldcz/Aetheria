package com.aetheria.atlantis;

import com.aetheria.Aetheria;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.LodestoneTrackerComponent;
import net.minecraft.item.*;
import net.minecraft.item.map.MapDecorationTypes;
import net.minecraft.item.map.MapState;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureSetKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeKeys;
import java.util.*;

/**
 * Onde fica Atlântida: um local por mundo, escolhido pela seed entre oceanos profundos de 2400 a 6000 blocos do spawn, com
 * fundo pelo menos 30 blocos abaixo do nível do mar, o mais plano que se encontrar e longe de monumentos oceânicos. Os candidatos são lidos
 * do gerador do mundo (fonte de biomas e alturas de ruído), então nenhum chunk é carregado ou gerado para encontrá-lo; a busca
 * é distribuída ao longo dos ticks, e quem precisa da resposta na hora (um comando, uma bússola) a termina ali mesmo.
 *
 * <p>Público para outros conteúdos: {@link #locate}, {@link #compass}, {@link #map} e {@link #inside}.</p>
 */
public final class AtlantisSite {
 static final int MIN_DEPTH=30,FLOOR_DEPTH=32;
 private static Search search;
 private static ItemStack mapTemplate;
 /** A busca inteira rodou e não achou mar profundo o bastante (um mundo superplano ou sem oceano): não roda de novo nesta sessão. */
 private static boolean exhausted;
 static void reset(){search=null;mapTemplate=null;exhausted=false;}

 /** Centro de Atlântida (topo do piso da praça), escolhendo-o agora se este mundo ainda não tiver um; null se não existir oceano. */
 public static BlockPos locate(MinecraftServer server){
  var w=server.getOverworld();var st=AtlantisState.get(w);
  if(st.center==null&&!exhausted){if(search==null)search=new Search(w);while(!search.step(Long.MAX_VALUE));}
  return st.center;
 }
 /** O centro, se já foi escolhido; nunca faz busca. */
 public static BlockPos known(MinecraftServer server){return AtlantisState.get(server.getOverworld()).center;}
 /** True dentro do cilindro da cidade: dentro do seu pedestal, de logo abaixo do piso até a superfície do mar. */
 public static boolean inside(ServerWorld w,double x,double y,double z){
  if(w.getRegistryKey()!=World.OVERWORLD)return false;var c=AtlantisState.get(w).center;if(c==null)return false;
  double dx=x-c.getX(),dz=z-c.getZ();return dx*dx+dz*dz<=AtlantisLayout.PLATFORM*AtlantisLayout.PLATFORM&&y>=c.getY()-3&&y<=w.getSeaLevel()+4;
 }
 /** Uma bússola que aponta para Atlântida (uma agulha de magnetita), ou uma pilha vazia. */
 public static ItemStack compass(ServerWorld w){
  var c=locate(w.getServer());if(c==null)return ItemStack.EMPTY;
  var stack=new ItemStack(Items.COMPASS);
  stack.set(DataComponentTypes.LODESTONE_TRACKER,new LodestoneTrackerComponent(Optional.of(GlobalPos.create(World.OVERWORLD,c)),false));
  stack.set(DataComponentTypes.CUSTOM_NAME,Text.translatable("item.aetheria.atlantis_compass").styled(s->s.withItalic(false).withColor(Formatting.AQUA)));
  stack.set(DataComponentTypes.LORE,new LoreComponent(List.of(Text.translatable("item.aetheria.atlantis_compass.lore1").formatted(Formatting.GRAY),Text.translatable("item.aetheria.atlantis_compass.lore2").formatted(Formatting.GRAY))));
  return stack;
 }
 /** Um mapa de explorador das águas em volta de Atlântida com a cidade marcada, ou uma pilha vazia. Um mapa por sessão. */
 public static ItemStack map(ServerWorld w){
  var c=locate(w.getServer());if(c==null)return ItemStack.EMPTY;
  if(mapTemplate==null){
   var stack=FilledMapItem.createMap(w,c.getX(),c.getZ(),(byte)2,true,true);
   FilledMapItem.fillExplorationMap(w,stack);MapState.addDecorationsNbt(stack,c,"atlantis",MapDecorationTypes.MONUMENT);
   stack.set(DataComponentTypes.CUSTOM_NAME,Text.translatable("item.aetheria.atlantis_map").styled(s->s.withItalic(false).withColor(Formatting.AQUA)));
   stack.set(DataComponentTypes.LORE,new LoreComponent(List.of(Text.translatable("item.aetheria.atlantis_map.lore").formatted(Formatting.GRAY))));
   mapTemplate=stack;
  }
  return mapTemplate.copy();
 }
 /** "3.240 blocos a nordeste" a partir de `from`, para mensagens. */
 /** A mesma direção como uma frase que cada jogador lê no próprio idioma ("1.240 blocos a nordeste" / "1.240 blocks northeast"). */
 public static Text bearingText(BlockPos from,BlockPos to){
  double dx=to.getX()-from.getX(),dz=to.getZ()-from.getZ();
  return Text.translatable("message.aetheria.atlantis.bearing."+Math.floorMod((int)Math.round(Math.atan2(dz,dx)/(Math.PI/4)),8),String.format(Locale.ROOT,"%,d",(int)Math.sqrt(dx*dx+dz*dz)).replace(',','.'));
 }
 public static String bearing(BlockPos from,BlockPos to){
  double dx=to.getX()-from.getX(),dz=to.getZ()-from.getZ();
  String[] dirs={"a leste","a sudeste","ao sul","a sudoeste","a oeste","a noroeste","ao norte","a nordeste"};
  return String.format(Locale.ROOT,"%,d",(int)Math.sqrt(dx*dx+dz*dz)).replace(',','.')+" blocos "+dirs[Math.floorMod((int)Math.round(Math.atan2(dz,dx)/(Math.PI/4)),8)];
 }
 static void tick(MinecraftServer server){
  var w=server.getOverworld();
  if(exhausted||server.getTicks()<200||AtlantisState.get(w).center!=null)return;
  if(search==null)search=new Search(w);
  search.step(System.nanoTime()+3_000_000L);
 }

 /** Anel por anel, do spawn para fora; vence o melhor local estrito do primeiro anel que tiver um. */
 private static final class Search {
  final ServerWorld w;final int sea,sx,sz;final double start;int ring,index,best=Integer.MIN_VALUE,relaxedScore=Integer.MIN_VALUE;long checked;
  BlockPos found,relaxed;
  Search(ServerWorld w){this.w=w;sea=w.getSeaLevel();var spawn=w.getSpawnPos();sx=spawn.getX();sz=spawn.getZ();start=new Random(w.getSeed()^0x41544C414E544953L).nextDouble()*Math.PI*2;}
  static int steps(int ring){return 36+ring*4;}
  boolean step(long deadline){
   do{
    if(ring>=10){finish(relaxed);return true;}
    int dist=2400+ring*400,n=steps(ring);
    double a=start+index*2*Math.PI/n;
    evaluate(sx+(int)(Math.cos(a)*dist),sz+(int)(Math.sin(a)*dist));checked++;
    if(++index>=n){index=0;ring++;if(found!=null){finish(found);return true;}}
   }while(System.nanoTime()<deadline);
   return false;
  }
  void finish(BlockPos at){
   var st=AtlantisState.get(w);st.center=at;st.depth=at==null?0:sea-at.getY();st.markDirty();search=null;if(at==null)exhausted=true;
   Aetheria.LOGGER.info("[Atlantis] site {} depth={} candidates={} fromSpawn={}",at,st.depth,checked,at==null?-1:(int)Math.hypot(at.getX()-sx,at.getZ()-sz));
  }
  boolean deep(int x,int z){
   var gen=w.getChunkManager().getChunkGenerator();var noise=w.getChunkManager().getNoiseConfig();
   var b=gen.getBiomeSource().getBiome(x>>2,(sea-20)>>2,z>>2,noise.getMultiNoiseSampler());
   return b.isIn(BiomeTags.IS_DEEP_OCEAN)&&!b.matchesKey(BiomeKeys.DEEP_FROZEN_OCEAN);
  }
  void evaluate(int x,int z){
   var gen=w.getChunkManager().getChunkGenerator();var noise=w.getChunkManager().getNoiseConfig();
   var center=gen.getBiomeSource().getBiome(x>>2,(sea-20)>>2,z>>2,noise.getMultiNoiseSampler());
   if(!center.isIn(BiomeTags.IS_OCEAN))return;
   boolean strict=deep(x,z)&&deep(x+80,z)&&deep(x-80,z)&&deep(x,z+80)&&deep(x,z-80);
   if(!strict&&relaxed!=null)return; // locais relaxados só importam enquanto nenhum for conhecido
   int max=Integer.MIN_VALUE,min=Integer.MAX_VALUE,sum=0,count=0;
   for(int[] o:new int[][]{{0,0},{45,0},{-45,0},{0,45},{0,-45},{70,70},{-70,70},{70,-70},{-70,-70}}){
    int floor=gen.getHeight(x+o[0],z+o[1],Heightmap.Type.OCEAN_FLOOR_WG,w,noise)-1;
    max=Math.max(max,floor);min=Math.min(min,floor);sum+=floor;count++;
   }
   int avg=Math.round(sum/(float)count),y=Math.min(avg,sea-FLOOR_DEPTH);
   if(!strict||sea-max<MIN_DEPTH){int score=sea-avg;if(score>relaxedScore){relaxedScore=score;relaxed=new BlockPos(x,y,z);}return;}
   if(monumentNear(x,z))return;
   int score=(sea-avg)*2-(max-min)*3;
   if(score>best){best=score;found=new BlockPos(x,y,z);}
  }
  boolean monumentNear(int x,int z){
   var set=w.getRegistryManager().get(RegistryKeys.STRUCTURE_SET).getEntry(StructureSetKeys.OCEAN_MONUMENTS);if(set.isEmpty())return false;
   var placement=set.get().value().placement();var calc=w.getChunkManager().getStructurePlacementCalculator();
   for(int cx=(x>>4)-8;cx<=(x>>4)+8;cx++)for(int cz=(z>>4)-8;cz<=(z>>4)+8;cz++)if(placement.shouldGenerate(calc,cx,cz))return true;
   return false;
  }
 }
 private AtlantisSite(){}
}
