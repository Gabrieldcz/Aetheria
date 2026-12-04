package com.aetheria.atlantis;

import net.minecraft.block.*;
import net.minecraft.block.enums.*;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.Direction;
import java.util.*;
import static net.minecraft.block.Blocks.*;

/**
 * Atlântida como função da célula: x/z a partir do centro da cidade, y a partir da praça (y=0 é o bloco do topo do piso).
 * O ar é a união de cinco cúpulas (elipsoides apoiados no piso), quatro tubos do palácio até as outras cúpulas
 * e uma eclusa por cúpula; o casco é toda outra célula com uma face nessa união. A água nunca flui na diagonal, então
 * nenhuma célula de água toca o ar. As eclusas terminam em portas: a água não flui para um bloco de porta, aberta ou fechada, então a
 * passagem mostra uma cortina plana de mar que as pessoas atravessam. Nada aqui mexe no mundo (o AtlantisBuilder faz isso).
 */
final class AtlantisLayout {
 static final int PLATFORM=88,TOP=56,DOME_TOP=30;
 static final int OUTSIDE=0,SHELL=1,INSIDE=2;
 record Dome(String id,String name,int x,int z,int r,int h,Direction door){
  int along(int px,int pz){return (px-x)*door.getOffsetX()+(pz-z)*door.getOffsetZ();}
  int lateral(int px,int pz){return -(px-x)*door.getOffsetZ()+(pz-z)*door.getOffsetX();}
  double flat(double px,double pz){double dx=px-x,dz=pz-z;return Math.sqrt(dx*dx+dz*dz);}
  /** Fora da cúpula, logo depois da porta (coordenadas relativas à cidade). */
  int[] doorstep(int extra){return new int[]{x+door.getOffsetX()*(r+5+extra),z+door.getOffsetZ()*(r+5+extra)};}
 }
 static final Dome CORE=new Dome("core","Templo do Coração",0,0,30,27,Direction.NORTH),
  ACADEMY=new Dome("academy","Academia das Marés",-40,-40,16,15,Direction.NORTH),
  MARKET=new Dome("market","Mercado das Pérolas",40,-40,16,15,Direction.EAST),
  HOMES=new Dome("homes","Jardins Suspensos",-40,40,17,16,Direction.WEST),
  HARBOR=new Dome("harbor","Porto das Correntes",40,40,16,15,Direction.SOUTH);
 static final List<Dome> DOMES=List.of(CORE,ACADEMY,MARKET,HOMES,HARBOR);
 static final double TUBE=3.2;static final int TUBE_Y=3;

 static BlockState s(Block b){return b.getDefaultState();}
 static int hash(int x,int y,int z){int h=x*73856093^y*19349663^z*83492791;h^=h>>>13;h*=0x5bd1e995;h^=h>>>15;return h&0x7fffffff;}
 /** Blocos colocados em água aberta já vêm alagados, para que nunca fique um bolsão de ar do tamanho de uma alga ao lado de uma lanterna. */
 static BlockState wet(BlockState s){return s.contains(Properties.WATERLOGGED)?s.with(Properties.WATERLOGGED,true):s;}
 static BlockState dry(BlockState s){return s.contains(Properties.WATERLOGGED)?s.with(Properties.WATERLOGGED,false):s;}

 // ---------------------------------------------------------------- o ar
 static boolean inDome(Dome d,int x,int y,int z){double dx=x-d.x,dz=z-d.z;return y>=1&&(dx*dx+dz*dz)/(d.r*d.r)+(double)y*y/(d.h*d.h)<1;}
 static double tube2(Dome d,double x,double z){double lx=d.x,lz=d.z,len2=lx*lx+lz*lz,t=Math.clamp((x*lx+z*lz)/len2,0,1),ex=x-t*lx,ez=z-t*lz;return ex*ex+ez*ez;}
 static boolean inTube(Dome d,int x,int y,int z){if(d==CORE||y<1)return false;double dy=y-TUBE_Y;return tube2(d,x,z)+dy*dy<TUBE*TUBE;}
 static boolean inLock(Dome d,int x,int y,int z){int a=d.along(x,z);return y>=1&&y<=3&&Math.abs(d.lateral(x,z))<=1&&a>=d.r-3&&a<=d.r+3;}
 static boolean inside(int x,int y,int z){
  if(y<1||y>DOME_TOP)return false;
  for(var d:DOMES)if(inDome(d,x,y,z)||inTube(d,x,y,z)||inLock(d,x,y,z))return true;
  return false;
 }
 /** False quando nenhuma cúpula, tubo ou eclusa chega a dois blocos da coluna: é mar aberto do piso para cima. */
 static boolean near(int x,int z){
  for(var d:DOMES){
   if(d.flat(x,z)<d.r+2)return true;
   if(d!=CORE&&tube2(d,x,z)<(TUBE+2)*(TUBE+2))return true;
   int a=d.along(x,z);if(Math.abs(d.lateral(x,z))<=3&&a>=d.r-4&&a<=d.r+5)return true;
  }
  return false;
 }
 static int kind(int x,int y,int z){
  if(inside(x,y,z))return INSIDE;
  if(y>=1&&(inside(x+1,y,z)||inside(x-1,y,z)||inside(x,y+1,z)||inside(x,y-1,z)||inside(x,y,z+1)||inside(x,y,z-1)))return SHELL;
  return OUTSIDE;
 }
 /** A cúpula sobre cujo piso esta coluna está, ou null. */
 static Dome domeAt(int x,int z){for(var d:DOMES)if(d.flat(x,z)<d.r+.5)return d;return null;}

 // ---------------------------------------------------------------- eclusas: portas e moldura ficam sobre o casco
 static BlockState lock(int x,int y,int z){
  if(y<1||y>4)return null;
  for(var d:DOMES){
   int a=d.along(x,z),l=d.lateral(x,z);if(a!=d.r+4||Math.abs(l)>2)continue;
   if(Math.abs(l)<=1&&y<=2)return s(WAXED_OXIDIZED_COPPER_DOOR).with(DoorBlock.FACING,d.door).with(DoorBlock.OPEN,true)
    .with(DoorBlock.HINGE,l<0?DoorHinge.LEFT:DoorHinge.RIGHT).with(DoorBlock.HALF,y==1?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER);
   return y==4&&l==0?s(SEA_LANTERN):y==3&&l==0?s(CHISELED_QUARTZ_BLOCK):s(DARK_PRISMARINE);
  }
  return null;
 }

 // ---------------------------------------------------------------- o casco
 static BlockState shell(int x,int y,int z){
  var lk=lock(x,y,z);if(lk!=null)return lk;
  for(var d:DOMES){int a=d.along(x,z),l=d.lateral(x,z);
   if(a>=d.r-1&&a<=d.r+4&&Math.abs(l)<=2&&y<=4)return y==4&&Math.abs(l)<=1&&a%3==0?s(SEA_LANTERN):s(PRISMARINE_BRICKS);}
  Dome best=null;double bestK=9;
  for(var d:DOMES){double dx=x-d.x,dz=z-d.z,k=(dx*dx+dz*dz)/(d.r*d.r)+(double)y*y/(d.h*d.h);if(k<bestK){bestK=k;best=d;}}
  return best!=null&&bestK<1.35?domeGlass(best,x,y,z):tubeGlass(x,y,z);
 }
 /** Nervuras de prismarinho descendo pelos meridianos, faixas escuras a cada seis blocos, lanternas onde se cruzam; o vidro vai do
  *  azul-mar no pé, passando pelo ciano, ao violeta no alto, com um óculo de luz bem no topo. */
 static BlockState domeGlass(Dome d,int x,int y,int z){
  double dx=x-d.x,dz=z-d.z,flat=Math.sqrt(dx*dx+dz*dz),f=(double)y/d.h;
  if(y<=1)return s(DARK_PRISMARINE);
  if(f>.9)return flat<1.6?s(SEA_LANTERN):s(PURPLE_STAINED_GLASS);
  int ribs=d==CORE?16:10;double m=Math.atan2(dz,dx)*ribs/(2*Math.PI),off=Math.abs(m-Math.round(m))*2*Math.PI*flat/ribs;
  boolean rib=off<.75,ring=y%6==0&&f<.8;
  if(rib&&ring)return s(SEA_LANTERN);if(rib)return s(PRISMARINE_BRICKS);if(ring)return s(DARK_PRISMARINE);
  int h=hash(x,y,z)%100;
  if(h<5)return s(GLASS);
  Block[] tones={LIGHT_BLUE_STAINED_GLASS,CYAN_STAINED_GLASS,PURPLE_STAINED_GLASS};
  int band=f<.45?0:f<.75?1:2;if(h<14)band=Math.min(2,band+1);
  return s(tones[band]);
 }
 static BlockState tubeGlass(int x,int y,int z){
  boolean rib=(Math.abs(x)+Math.abs(z))/2%5==0;
  if(rib)return y>=TUBE_Y+3?s(SEA_LANTERN):s(PRISMARINE_BRICKS);
  if(y<=1)return s(DARK_PRISMARINE);
  return hash(x,y,z)%8==0?s(CYAN_STAINED_GLASS):s(LIGHT_BLUE_STAINED_GLASS);
 }

 // ---------------------------------------------------------------- o piso (y<=0); null abaixo de 0 significa "fundação"
 static BlockState floor(int x,int y,int z){
  var d=domeAt(x,z);
  if(d!=null){var st=AtlantisDistricts.floor(d,x-d.x,y,z-d.z);if(st!=null)return st;}
  if(y<0)return null;
  if(d!=null)return hash(x,0,z)%9==0?s(PRISMARINE):s(PRISMARINE_BRICKS);
  for(var t:DOMES)if(t!=CORE&&tube2(t,x,z)<TUBE*TUBE){double lat=Math.sqrt(tube2(t,x,z));int along=(Math.abs(x)+Math.abs(z))/2;
   return lat<.8&&along%4==0?s(SEA_LANTERN):lat<1.7?s(SMOOTH_QUARTZ):s(PRISMARINE_BRICKS);}
  for(var t:DOMES){int a=t.along(x,z),l=t.lateral(x,z);
   if(a>=t.r-3&&a<=t.r+4&&Math.abs(l)<=2)return s(DARK_PRISMARINE);
   // uma plataforma iluminada fora de cada porta mostra por onde entrar nadando
   if(a>t.r+4&&a<=t.r+13&&Math.abs(l)<=2)return Math.abs(l)==2&&a%2==0?s(SEA_LANTERN):s(QUARTZ_BRICKS);}
  double r=Math.sqrt(x*x+z*z);
  if(Math.abs(x)<=3&&z<-30)return x==0?(Math.floorMod(z,4)==0?s(SEA_LANTERN):s(SMOOTH_QUARTZ)):Math.abs(x)==3?s(PRISMARINE_BRICKS):s(QUARTZ_BRICKS);
  if(bubbleVent(x,z))return s(SOUL_SAND);
  if(r>=32.5&&r<35.5)return Math.abs(r-34)<.5&&hash(x,0,z)%5==0?s(SEA_LANTERN):s(QUARTZ_BRICKS);
  for(var t:DOMES){double fr=t.flat(x,z);if(fr>=t.r+1.5&&fr<t.r+2.5)return hash(x,0,z)%3==0?s(VERDANT_FROGLIGHT):s(DARK_PRISMARINE);}
  if(r>=PLATFORM-2)return s(DARK_PRISMARINE);
  int h=hash(x,0,z)%100;
  return h<55?s(PRISMARINE):h<85?s(PRISMARINE_BRICKS):h<97?s(DARK_PRISMARINE):s(SEA_LANTERN);
 }
 static boolean bubbleVent(int x,int z){return Math.abs(x)==7&&z<-40&&z>-80&&Math.floorMod(z,6)==0;}
 /** A saia do pedestal abaixo do piso: escura na borda, onde é vista do fundo do mar. */
 static BlockState foundation(int x,int y,int z){double r=Math.sqrt(x*x+z*z);return r>=PLATFORM-1.5?(y%4==0&&hash(x,y,z)%3==0?s(SEA_LANTERN):s(DARK_PRISMARINE)):s(PRISMARINE);}

 // ---------------------------------------------------------------- o mar em volta das cúpulas (y>=1, células externas)
 interface Feature {BlockState at(int x,int y,int z);}
 record Placed(int minX,int maxX,int minZ,int maxZ,Feature f){boolean covers(int x,int z){return x>=minX&&x<=maxX&&z>=minZ&&z<=maxZ;}}
 static final List<Placed> FEATURES=new ArrayList<>();
 static {
  FEATURES.add(new Placed(-12,12,-87,-81,AtlantisLayout::gate));
  for(int sx:new int[]{-15,15})FEATURES.add(new Placed(sx-8,sx+8,-85,-75,(x,y,z)->statue(x-sx,y,z+80,Direction.NORTH,1.5,0)));
  for(int sx:new int[]{-9,9})FEATURES.add(new Placed(sx-4,sx+4,-56,-48,(x,y,z)->statue(x-sx,y,z+52,sx<0?Direction.EAST:Direction.WEST,1,1)));
  FEATURES.add(new Placed(-8,8,-86,-34,AtlantisLayout::avenue));
  for(int[] c:new int[][]{{72,0},{-72,0},{0,74},{26,-70},{-26,-70}})FEATURES.add(new Placed(c[0]-2,c[0]+2,c[1]-2,c[1]+2,(x,y,z)->shrine(x-c[0],y,z-c[1])));
  for(var d:DOMES)FEATURES.add(new Placed(Math.min(d.x,d.x+d.door.getOffsetX()*(d.r+14))-4,Math.max(d.x,d.x+d.door.getOffsetX()*(d.r+14))+4,
   Math.min(d.z,d.z+d.door.getOffsetZ()*(d.r+14))-4,Math.max(d.z,d.z+d.door.getOffsetZ()*(d.r+14))+4,(x,y,z)->arch(d,x,y,z)));
  FEATURES.add(new Placed(31,50,66,78,(x,y,z)->submarine(x-40,y,z-72,6,2.2,4,true)));
  FEATURES.add(new Placed(-PLATFORM,PLATFORM,-PLATFORM,PLATFORM,AtlantisLayout::rim));
  FEATURES.add(new Placed(-PLATFORM,PLATFORM,-PLATFORM,PLATFORM,AtlantisLayout::garden));
 }
 static List<Placed> featuresAt(int x,int z){var out=new ArrayList<Placed>(4);for(var p:FEATURES)if(p.covers(x,z))out.add(p);return out;}
 static BlockState exterior(int x,int y,int z,List<Placed> here){
  var lk=lock(x,y,z);if(lk!=null)return lk;
  for(var p:here){var st=p.f().at(x,y,z);if(st!=null)return wet(st);}
  return null;
 }

 /** O Grande Portão: duas torres, um arco redondo com uma faixa de runas, o tridente de Atlântida no alto. */
 static BlockState gate(int x,int y,int z){
  int az=z+84,ax=Math.abs(x);
  if(ax>=7&&ax<=11&&Math.abs(az)<=2&&y<=22){
   if(y>=21)return ax==9&&az==0&&y==22?s(SEA_LANTERN):s(GOLD_BLOCK);
   if((ax==7||ax==11)&&Math.abs(az)==2)return s(PRISMARINE_BRICKS);
   if(y%5==0&&Math.abs(az)==2&&ax==9)return s(SEA_LANTERN);
   return s(DARK_PRISMARINE);
  }
  if(ax<=6&&Math.abs(az)<=1&&y>=12&&y<=20&&x*x+(y-12)*(y-12)>=44)return y==19&&az==-1?(ax%2==0?s(VERDANT_FROGLIGHT):s(PEARLESCENT_FROGLIGHT)):s(PRISMARINE_BRICKS);
  if(az==0&&x==0&&y>=21&&y<=25)return s(PRISMARINE_WALL);
  if(az==0&&y==26&&ax<=2)return s(GOLD_BLOCK);
  if(az==0&&y==27&&(ax==2||ax==0))return s(GOLD_BLOCK);
  if(az==0&&y==28&&x==0)return s(SEA_LANTERN);
  return null;
 }
 static BlockState avenue(int x,int y,int z){
  int ax=Math.abs(x);
  if(ax==5&&z<-38&&z>-82&&Math.floorMod(z,8)==0)return y<=3?s(PRISMARINE_WALL):y==4?s(SEA_LANTERN):null;
  if(bubbleVent(x,z)&&y<=12)return s(BUBBLE_COLUMN).with(BubbleColumnBlock.DRAG,false);
  return null;
 }
 /** Um tritão com seu tridente (tipo 0) ou uma sereia erguendo uma pérola de luz (tipo 1), virado para `f`, em escala. */
 static BlockState statue(int dx,int y,int dz,Direction f,double scale,int kind){
  var right=f.rotateYClockwise();
  int u=(int)Math.floor((dx*right.getOffsetX()+dz*right.getOffsetZ())/scale+.5),w=(int)Math.floor((dx*f.getOffsetX()+dz*f.getOffsetZ())/scale+.5),v=(int)Math.floor((y-1)/scale);
  int au=Math.abs(u);
  if(v<=1)return au<=3&&Math.abs(w)<=2?(v==0?s(DARK_PRISMARINE):s(CHISELED_QUARTZ_BLOCK)):null;
  if(w!=0)return null;
  if(v<=5)return au<=1?s(PRISMARINE):v==2&&au==2?s(DARK_PRISMARINE):null;
  if(v==6)return au<=1?s(GOLD_BLOCK):null;
  if(v<=9&&au<=1)return s(SMOOTH_QUARTZ);
  if(kind==0){
   if(v==9&&au==2)return s(SMOOTH_QUARTZ);
   if(u==-2&&v>=6&&v<=8)return s(SMOOTH_QUARTZ);
   if(u==3&&v==9)return s(SMOOTH_QUARTZ);
   if(u==4&&v>=3&&v<=12)return s(PRISMARINE_WALL);
   if(v==13&&u>=3&&u<=5)return s(GOLD_BLOCK);
   if(v==14&&(u==3||u==5))return s(GOLD_BLOCK);
   if(v==14&&u==4)return s(SEA_LANTERN);
   if(v==10&&u==0)return s(SMOOTH_QUARTZ);
   if(v>=11&&v<=12&&u==0)return s(QUARTZ_BLOCK);
   if(v==13&&au<=1)return u==0?s(SEA_LANTERN):s(GOLD_BLOCK);
  }else{
   if(au==2&&v>=9&&v<=11)return s(SMOOTH_QUARTZ);
   if(au==1&&v==12)return s(SMOOTH_QUARTZ);
   if(v>=10&&v<=11&&u==0)return s(QUARTZ_BLOCK);
   if(v==13&&u==0)return s(SEA_LANTERN);
   if(v==12&&u==0)return s(PURPLE_STAINED_GLASS);
  }
  return null;
 }
 /** Um santuário de conduíte: um conduíte de verdade numa moldura completa de prismarinho, que acende e protege a água em volta. */
 static BlockState shrine(int dx,int y,int dz){
  if(Math.abs(dx)>2||Math.abs(dz)>2)return null;
  if(y<=4)return Math.abs(dx)<=1&&Math.abs(dz)<=1?(y==4?s(CHISELED_QUARTZ_BLOCK):s(DARK_PRISMARINE)):null;
  int j=y-7,l=Math.abs(dx),m=Math.abs(j),n=Math.abs(dz);
  if(m>2)return null;
  if(l+m+n==0)return s(CONDUIT);
  if((l>1||m>1||n>1)&&(dx==0&&(m==2||n==2)||j==0&&(l==2||n==2)||dz==0&&(l==2||m==2)))return (l+m+n)%2==0?s(SEA_LANTERN):s(PRISMARINE_BRICKS);
  return null;
 }
 /** Um arco de quartzo com uma lanterna como pedra angular diante de cada eclusa, e postes iluminados ao longo da plataforma. */
 static BlockState arch(Dome d,int x,int y,int z){
  int a=d.along(x,z),l=d.lateral(x,z),al=Math.abs(l);
  if(a==d.r+7){if(al==3&&y<=6)return s(QUARTZ_PILLAR);if(y==7&&al<=3)return l==0?s(SEA_LANTERN):s(CHISELED_QUARTZ_BLOCK);if(y==8&&l==0)return s(GOLD_BLOCK);}
  if(al==3&&(a==d.r+10||a==d.r+13))return y<=2?s(PRISMARINE_WALL):y==3?s(SEA_LANTERN):null;
  return null;
 }
 /** Um submarino de cobre com escotilhas, uma torre de comando e uma hélice; também o que fica atracado na cúpula do porto. */
 static BlockState submarine(int ux,int y,int uz,double half,double radius,double axisY,boolean cradle){
  if(cradle&&Math.abs(uz)<=1&&(ux==-3||ux==3)&&y>=1&&y<axisY-radius+1)return s(DARK_PRISMARINE);
  if(hull(ux,y,uz,half,radius,axisY)){
   if(ux==(int)half&&uz==0&&y==Math.round(axisY))return s(SEA_LANTERN);
   if(y==Math.round(axisY)&&ux%2==0&&(!hull(ux,y,uz+1,half,radius,axisY)||!hull(ux,y,uz-1,half,radius,axisY)))return s(LIGHT_BLUE_STAINED_GLASS);
   return s(WAXED_WEATHERED_CUT_COPPER);
  }
  int top=(int)Math.floor(axisY+radius);
  if(uz==0&&(ux==0||ux==-1)&&y>top-1&&y<=top+1&&!hull(ux,y,uz,half,radius,axisY))return s(WAXED_WEATHERED_COPPER);
  if(uz==0&&ux==0&&y==top+2)return s(CHAIN);
  if(uz==0&&ux==0&&y==top+3)return s(END_ROD);
  if(ux==-(int)half-1&&(uz==0&&Math.abs(y-Math.round(axisY))<=1||Math.abs(uz)==1&&y==Math.round(axisY)))return s(WAXED_OXIDIZED_COPPER_GRATE);
  return null;
 }
 static boolean hull(int ux,int y,int uz,double half,double radius,double axisY){double dy=y-axisY;return ux*ux/(half*half)+(uz*uz+dy*dy)/(radius*radius)<1;}
 static BlockState rim(int x,int y,int z){
  double r=Math.sqrt(x*x+z*z);if(r<PLATFORM-1.5||y>4)return null;
  if(Math.abs(x)<=12&&z<0)return null; // a abertura do portão
  double step=Math.toDegrees(Math.atan2(z,x))/8;
  if(Math.abs(step-Math.round(step))*Math.toRadians(8)*r<.6)return y<=3?s(PRISMARINE_BRICKS):s(SEA_LANTERN);
  return y==1?s(PRISMARINE_BRICK_SLAB):null;
 }
 /** Jardins de coral e florestas de algas onde nada foi construído: algas mais densas perto da borda. */
 static BlockState garden(int x,int y,int z){
  if(y>18||!gardenable(x,z))return null;
  double r=Math.sqrt(x*x+z*z);int h=hash(x,7,z),pick=h%100;
  int kelp=r>74?24:6;
  if(pick<kelp){int top=3+(h>>>8)%(r>74?14:7);if(y<top)return s(KELP_PLANT);if(y==top)return s(KELP).with(KelpBlock.AGE,20);return null;}
  if(y>2)return null;
  Block[] blocks={TUBE_CORAL_BLOCK,BRAIN_CORAL_BLOCK,BUBBLE_CORAL_BLOCK,FIRE_CORAL_BLOCK,HORN_CORAL_BLOCK};
  Block[] corals={TUBE_CORAL,BRAIN_CORAL,BUBBLE_CORAL,FIRE_CORAL,HORN_CORAL};
  Block[] fans={TUBE_CORAL_FAN,BRAIN_CORAL_FAN,BUBBLE_CORAL_FAN,FIRE_CORAL_FAN,HORN_CORAL_FAN};
  int c=(h>>>12)%5;
  if(pick<kelp+10)return y==1?s(blocks[c]):s(corals[(c+1)%5]);
  if(y!=1)return null;
  if(pick<kelp+18)return s(fans[c]);
  if(pick<kelp+21)return s(SEA_PICKLE).with(SeaPickleBlock.PICKLES,1+(h>>>16)%4);
  if(pick<kelp+40)return s(SEAGRASS);
  return null;
 }
 static boolean gardenable(int x,int z){
  for(var d:DOMES){if(d.flat(x,z)<d.r+3.5)return false;if(d!=CORE&&tube2(d,x,z)<(TUBE+3)*(TUBE+3))return false;
   int a=d.along(x,z);if(Math.abs(d.lateral(x,z))<=5&&a>=d.r&&a<=d.r+15)return false;}
  double r=Math.sqrt(x*x+z*z);
  if(r>=31&&r<37||r>=PLATFORM-3||Math.abs(x)<=13&&z<-30||bubbleVent(x,z))return false;
  for(int[] c:new int[][]{{72,0,4},{-72,0,4},{0,74,4},{26,-70,4},{-26,-70,4},{40,72,9},{15,-80,8},{-15,-80,8}})if(Math.abs(x-c[0])<=c[2]&&Math.abs(z-c[1])<=Math.min(c[2],5))return false;
  return true;
 }
 private AtlantisLayout(){}
}
