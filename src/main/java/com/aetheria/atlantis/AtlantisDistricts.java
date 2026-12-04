package com.aetheria.atlantis;

import com.aetheria.atlantis.AtlantisLayout.Dome;
import net.minecraft.block.*;
import net.minecraft.block.enums.SlabType;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.Direction;
import static com.aetheria.atlantis.AtlantisLayout.*;
import static net.minecraft.block.Blocks.*;

/**
 * O que fica dentro de cada cúpula, em coordenadas a partir do centro da cúpula. interior() só é consultado para células de ar
 * (null mantém o ar); floor() para o piso da cúpula e a camada abaixo dele (null mantém o calçamento padrão). A água colocada
 * aqui (canal, bacias, o globo do coração) é sempre murada por todos os lados e por baixo, e o ar acima não a puxa.
 */
final class AtlantisDistricts {
 static BlockState interior(Dome d,int lx,int y,int lz){
  return switch(d.id()){case "core"->core(lx,y,lz);case "academy"->academy(lx,y,lz);case "market"->market(lx,y,lz);case "homes"->homes(lx,y,lz);default->harbor(lx,y,lz);};
 }
 static BlockState floor(Dome d,int lx,int y,int lz){
  return switch(d.id()){case "core"->coreFloor(lx,y,lz);case "academy"->academyFloor(lx,y,lz);case "market"->marketFloor(lx,y,lz);case "homes"->homesFloor(lx,y,lz);default->harborFloor(lx,y,lz);};
 }
 /** A até `half` blocos da linha que sai do centro da cúpula passando por (dx,dz), daquele lado. */
 static boolean toward(int lx,int lz,double dx,double dz,double half){double len=Math.sqrt(dx*dx+dz*dz),ux=dx/len,uz=dz/len;return lx*ux+lz*uz>0&&Math.abs(-lx*uz+lz*ux)<=half;}
 static boolean opening(Dome d,int lx,int lz){
  return toward(lx,lz,d.door().getOffsetX(),d.door().getOffsetZ(),2.6)||d!=CORE&&toward(lx,lz,-d.x(),-d.z(),3.6);
 }
 static int[] spot(double deg,double r){return new int[]{(int)Math.round(Math.cos(Math.toRadians(deg))*r),(int)Math.round(Math.sin(Math.toRadians(deg))*r)};}

 // ---------------------------------------------------------------- Templo do Coração (palace and temple)
 static final int[][] BASINS={{11,0},{-11,0},{0,11},{0,-11}};
 static final int[][] COLUMNS=new int[12][];
 static {for(int k=0;k<12;k++)COLUMNS[k]=spot(15+30*k,26);}
 /** Distância até o mais próximo dos oito raios (cardeais e diagonais), e o quanto se avança ao longo dele. */
 static double[] spoke(int lx,int lz){
  double ang=Math.atan2(lz,lx),k=Math.round(ang/(Math.PI/4))*(Math.PI/4),c=Math.cos(k),s=Math.sin(k);
  return new double[]{Math.abs(-lx*s+lz*c),lx*c+lz*s};
 }
 static BlockState core(int lx,int y,int lz){
  double r=Math.sqrt(lx*lx+lz*lz);int ax=Math.abs(lx),az=Math.abs(lz);
  if(y==1&&r<7.5)return r<2?s(CHISELED_QUARTZ_BLOCK):s(QUARTZ_BLOCK);
  if(y==2&&r<5.5)return s(SMOOTH_QUARTZ);
  if(ax<=1&&az<=1&&(y==3||y==4))return s(QUARTZ_PILLAR);
  // O Coração de Atlântida: um conduíte vivo num globo de água e vidro, suspenso acima do estrado.
  int j=y-7;
  if(ax<=2&&az<=2&&Math.abs(j)<=2){
   int m=Math.abs(j);
   if(ax<=1&&az<=1&&m<=1)return ax+az+m==0?s(CONDUIT).with(Properties.WATERLOGGED,true):s(WATER);
   if(lx==0&&(m==2||az==2)||j==0&&(ax==2||az==2)||lz==0&&(ax==2||m==2))return (ax+m+az)%2==0?s(SEA_LANTERN):s(PRISMARINE_BRICKS);
   return s(GLASS);
  }
  if(y==10&&Math.max(ax,az)==2)return (lx+lz)%2==0?s(GOLD_BLOCK):null;
  if(lx==0&&lz==0&&y>=10)return s(CHAIN);
  // Cascatas de luz: um feixe sobre cada bacia de pérolas brilhantes.
  for(int[] b:BASINS){int dx=lx-b[0],dz=lz-b[1],ch=Math.max(Math.abs(dx),Math.abs(dz));
   if(y==1&&ch==2)return s(PRISMARINE_BRICKS);
   if(y==1&&ch<=1)return dx==0&&dz==0?s(SEA_PICKLE).with(SeaPickleBlock.PICKLES,4).with(Properties.WATERLOGGED,true):s(WATER);
   if(dx==0&&dz==0&&y>=2&&y<=20)return s(END_ROD);}
  // Pontes em arco sobre o canal, em todos os raios.
  var sp=spoke(lx,lz);
  if(Math.abs(sp[1]-19.5)<.7){if(Math.abs(sp[0]-2.4)<.6&&y<=4)return s(QUARTZ_PILLAR);if(y==5&&sp[0]<3)return sp[0]<.6?s(SEA_LANTERN):s(CHISELED_QUARTZ_BLOCK);}
  if(y==1&&r>=18&&r<21&&sp[0]>=1.6&&sp[0]<2.4)return s(PRISMARINE_WALL);
  for(int[] c:COLUMNS)if(lx==c[0]&&lz==c[1])return y%6==0?s(SEA_LANTERN):s(QUARTZ_PILLAR);
  // O trono da rainha, de frente para o coração, a partir do sul.
  if(lz>=22&&lz<=26&&ax<=3){
   if(y==1)return s(SMOOTH_QUARTZ);
   if(lz==25&&lx==0&&y==2)return s(QUARTZ_STAIRS).with(StairsBlock.FACING,Direction.SOUTH);
   if(lz==25&&ax==1&&y==2)return s(SMOOTH_QUARTZ_SLAB);
   if(lz==26&&lx==0&&(y==3||y==4))return s(QUARTZ_PILLAR);
   if(lz==26&&lx==0&&y==5)return s(GOLD_BLOCK);
   if(lz==26&&lx==0&&y==6)return s(SEA_LANTERN);
   if(lz==26&&ax==1&&y==3)return s(GOLD_BLOCK);
   if(lz==26&&ax==3&&(y==2||y==3))return s(PRISMARINE_BRICKS);
   if(lz==26&&ax==3&&y==4)return s(SEA_LANTERN);
  }
  // Pedra de Passagem Atlante no raio cerimonial norte, ligando Atlântida à rede de viagem rápida da superfície.
  if(lx==0&&lz==-14&&y==1)return com.aetheria.registry.ModBlocks.CITY_WAYSTONE.getDefaultState();
  return null;
 }
 static BlockState coreFloor(int lx,int y,int lz){
  double r=Math.sqrt(lx*lx+lz*lz);var sp=spoke(lx,lz);
  if(r>=18&&r<21&&sp[0]>=1.6)return y>=-1?s(WATER):null;
  if(y<0)return null;
  if(r<8)return s(QUARTZ_BLOCK);
  if(r>=13&&r<15){int seg=(int)Math.floor((Math.atan2(lz,lx)+Math.PI)*24/Math.PI),row=r<14?0:1,glyph=hash(seg,0,0)>>>(row*3);
   return (glyph&5)!=0&&(glyph&2)==0?s(PEARLESCENT_FROGLIGHT):s(DARK_PRISMARINE);}
  if(r>=23.5&&r<24.5)return s(QUARTZ_BRICKS);
  if(sp[0]<1.6)return sp[0]<.6&&Math.round(sp[1])%3==0?s(SEA_LANTERN):s(SMOOTH_QUARTZ);
  return (lx+lz&1)==0?s(PRISMARINE_BRICKS):s(DARK_PRISMARINE);
 }

 // ---------------------------------------------------------------- Academia das Marés
 static BlockState academy(int lx,int y,int lz){
  double r=Math.sqrt(lx*lx+lz*lz);boolean open=opening(ACADEMY,lx,lz);
  if(r>=12&&r<14){
   if(y<=4&&!open){double deg=Math.toDegrees(Math.atan2(lz,lx));return y==3&&Math.abs(deg/30-Math.round(deg/30))<.08?s(SEA_LANTERN):s(BOOKSHELF);}
   if(y==5&&!open)return s(DARK_PRISMARINE);
   if(y>=7&&y<=9)return s(BOOKSHELF);
  }
  if(y==6&&r>=9.5&&r<14.2)return s(DARK_PRISMARINE);
  if(y==7&&r>=9.5&&r<10.5)return s(PRISMARINE_WALL);
  if(lx==0&&lz==0&&y==1)return s(ENCHANTING_TABLE);
  if(y==1&&(Math.abs(lx)==3&&lz==0||Math.abs(lz)==3&&lx==0))return s(LECTERN).with(LecternBlock.FACING,lx>0?Direction.EAST:lx<0?Direction.WEST:lz>0?Direction.SOUTH:Direction.NORTH);
  // Mesas de estudo com velas violeta; a que fica voltada para o tubo do palácio fica de fora.
  for(int[] k:new int[][]{{6,-6},{-6,6},{-6,-6}}){if(lx==k[0]&&lz==k[1]&&y==1)return s(SMOOTH_QUARTZ_SLAB).with(SlabBlock.TYPE,SlabType.TOP);if(lx==k[0]&&lz==k[1]&&y==2)return s(PURPLE_CANDLE).with(CandleBlock.CANDLES,3).with(CandleBlock.LIT,true);}
  // O anel flutuante do planetário arcano.
  if(y==9&&r>=4&&r<5)return (int)Math.floor((Math.atan2(lz,lx)+Math.PI)*8/Math.PI)%2==0?s(AMETHYST_BLOCK):s(PURPLE_STAINED_GLASS);
  if(lx==0&&lz==0&&y==12)return s(SEA_LANTERN);
  if(lx==0&&lz==0&&y>12)return s(CHAIN);
  return null;
 }
 static BlockState academyFloor(int lx,int y,int lz){
  if(y<0)return null;double r=Math.sqrt(lx*lx+lz*lz);
  if(r<6)return s(CHISELED_QUARTZ_BLOCK);if(r<7)return s(GOLD_BLOCK);
  return hash(lx,1,lz)%23==0?s(PEARLESCENT_FROGLIGHT):s(DARK_PRISMARINE);
 }

 // ---------------------------------------------------------------- Mercado das Pérolas
 static final double[] STALLS={45,90,180,225,270,315};
 static final Block[] AWNINGS={CYAN_WOOL,PURPLE_WOOL,LIGHT_BLUE_WOOL,MAGENTA_WOOL,LIME_WOOL,BLUE_WOOL};
 static BlockState market(int lx,int y,int lz){
  double r=Math.sqrt(lx*lx+lz*lz);
  if(r<1.5)return y==1?s(PRISMARINE_BRICKS):y<=3?s(PRISMARINE_WALL):y==4?s(SEA_LANTERN):null;
  if(y==1&&r<2.6)return s(WATER);
  if(y==1&&r<3.6)return s(QUARTZ_BRICKS);
  for(int i=0;i<STALLS.length;i++){
   int[] p=spot(STALLS[i],9);int ox=lx-p[0],oz=lz-p[1];if(Math.abs(ox)>2||Math.abs(oz)>2)continue;
   if(Math.abs(ox)==2&&Math.abs(oz)==2&&y<=3)return s(WARPED_FENCE);
   if(y==4)return (ox+oz&1)==0?s(AWNINGS[i]):s(WHITE_WOOL);
   double ux=p[0]/9.0,uz=p[1]/9.0;
   if(ox*ux+oz*uz<=-1.5){if(y==1)return s(SMOOTH_QUARTZ);if(y==2)return switch(hash(lx,2,lz)%3){case 0->s(DECORATED_POT);case 1->s(AMETHYST_CLUSTER);default->null;};}
  }
  if(lx==0&&lz==0&&y==10)return s(SEA_LANTERN);
  if(lx==0&&lz==0&&y>10)return s(CHAIN);
  return null;
 }
 static BlockState marketFloor(int lx,int y,int lz){
  if(y<0)return null;double r=Math.sqrt(lx*lx+lz*lz);
  if(r<3.6)return s(CHISELED_QUARTZ_BLOCK);
  for(double a:STALLS){int[] p=spot(a,9);if(Math.abs(lx-p[0])<=2&&Math.abs(lz-p[1])<=2)return s(DARK_PRISMARINE);}
  return (lx+lz&1)==0?s(QUARTZ_BRICKS):s(PRISMARINE_BRICKS);
 }

 // ---------------------------------------------------------------- Jardins Suspensos (casas e jardins suspensos)
 static final double[] HOUSES={30,90,150,225,270};
 static BlockState homes(int lx,int y,int lz){
  for(double a:HOUSES){
   int[] h=spot(a,11);int ox=lx-h[0],oz=lz-h[1];if(Math.abs(ox)>2||Math.abs(oz)>2)continue;
   int ax=Math.abs(ox),az=Math.abs(oz);
   if(y==4)return s(DARK_PRISMARINE);
   if(y==5)return ax<=1&&az<=1?s(PRISMARINE_BRICKS):null;
   if(y==6)return ox==0&&oz==0?s(SEA_LANTERN):null;
   if(y>6)return null;
   if(ax==2||az==2){
    int[] door=houseDoor(h);if(ox==door[0]&&oz==door[1]&&y<=2)return s(AIR);
    if(ax==2&&az==2)return s(PRISMARINE_BRICKS);
    if(y==2&&(ax==0||az==0))return s(LIGHT_BLUE_STAINED_GLASS);
    return s(QUARTZ_BRICKS);
   }
   if(y==1)return ox==0&&oz==0?s(BARREL):s(CYAN_CARPET);
   if(y==2&&ox==0&&oz==0)return s(CYAN_CANDLE).with(CandleBlock.CANDLES,2).with(CandleBlock.LIT,true);
   if(y==3&&ox==0&&oz==0)return null;
   return null;
  }
  double r=Math.sqrt(lx*lx+lz*lz);
  if(lx==0&&lz==0&&y<=13)return y==13?s(SEA_LANTERN):s(QUARTZ_PILLAR);
  if(lx==0&&lz==0&&y==14)return s(AMETHYST_CLUSTER);
  var tier=tier(lx,y,lz,5,4.5);if(tier!=null)return tier;
  tier=tier(lx,y,lz,10,3);if(tier!=null)return tier;
  // Flores no musgo, nunca nos caminhos.
  if(y==1&&r>=3&&!homePath(lx,lz)&&!opening(HOMES,lx,lz)){int h=hash(lx,1,lz)%100;
   if(h<3)return s(ALLIUM);if(h<6)return s(CORNFLOWER);if(h<8)return s(LILY_OF_THE_VALLEY);if(h<10)return s(BLUE_ORCHID);}
  return null;
 }
 /** Um canteiro em anel de musgo na altura `t`: azaleias em cima, bagas brilhantes e flores de esporos penduradas embaixo. */
 static BlockState tier(int lx,int y,int lz,int t,double radius){
  double r=Math.sqrt(lx*lx+lz*lz);if(r>=radius||lx==0&&lz==0)return null;
  boolean rim=r>=radius-1;int h=hash(lx,t,lz);
  if(y==t)return rim?s(PRISMARINE_BRICKS):s(MOSS_BLOCK);
  if(y==t+1&&!rim)return switch(h%10){case 0,1->s(FLOWERING_AZALEA);case 2->s(AZALEA);case 3,4,5->s(MOSS_CARPET);default->null;};
  if(y<t&&rim){int len=1+h%3;if(t-y<len)return s(CAVE_VINES_PLANT).with(CaveVines.BERRIES,true);if(t-y==len)return s(CAVE_VINES).with(CaveVines.BERRIES,true);}
  if(y==t-1&&!rim&&h%9==0)return s(SPORE_BLOSSOM);
  return null;
 }
 static int[] houseDoor(int[] h){
  if(Math.abs(h[0])>Math.abs(h[1]))return new int[]{-2*Integer.signum(h[0]),0};
  return new int[]{0,-2*Integer.signum(h[1])};
 }
 static boolean homePath(int lx,int lz){
  for(double a:HOUSES){int[] h=spot(a,11),d=houseDoor(h);if(near(lx,lz,h[0]+d[0],h[1]+d[1]))return true;}
  return near(lx,lz,-17,0)||near(lx,lz,12,-12);
 }
 static boolean near(int lx,int lz,int tx,int tz){double len2=(double)tx*tx+tz*tz,t=Math.clamp((lx*tx+lz*tz)/len2,0,1),ex=lx-t*tx,ez=lz-t*tz;return ex*ex+ez*ez<=1.45;}
 static BlockState homesFloor(int lx,int y,int lz){
  if(y<0)return null;
  for(double a:HOUSES){int[] h=spot(a,11);if(Math.abs(lx-h[0])<=2&&Math.abs(lz-h[1])<=2)return s(PRISMARINE_BRICKS);}
  if(lx==0&&lz==0)return s(PRISMARINE);
  if(homePath(lx,lz))return s(QUARTZ_BRICKS);
  return s(MOSS_BLOCK);
 }

 // ---------------------------------------------------------------- Porto das Correntes (harbour)
 static double basin(int lx,int lz){return lx*lx/72.25+lz*lz/30.25;}
 static BlockState harbor(int lx,int y,int lz){
  var sub=submarine(lx,y,lz,5,1.7,.5,false);if(sub!=null&&basin(lx,lz)<1)return sub;
  double e=basin(lx,lz);
  if(e>=1&&e<1.6&&y==1&&hash(lx,1,lz)%7==0)return s(BARREL);
  if(e>=1.6&&e<2.2&&y<=2&&hash(lx,2,lz)%11==0)return y==2?s(SEA_LANTERN):s(WARPED_FENCE);
  if((lx==8||lx==-8)&&lz==0&&y>=8)return s(CHAIN);
  if((lx==8||lx==-8)&&lz==0&&y==7)return s(SEA_LANTERN);
  return null;
 }
 static BlockState harborFloor(int lx,int y,int lz){
  double e=basin(lx,lz);
  if(e<1){var sub=submarine(lx,y,lz,5,1.7,.5,false);if(sub!=null)return sub;return y>=-1?s(WATER):null;}
  if(y<0)return null;
  if(e<1.6)return s(WARPED_PLANKS);
  return Math.floorMod(lz,4)==0?s(DARK_PRISMARINE):s(PRISMARINE_BRICKS);
 }
 private AtlantisDistricts(){}
}
