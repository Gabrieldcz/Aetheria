package com.aetheria.atlantis;

import com.aetheria.Aetheria;
import com.aetheria.atlantis.AtlanteanEntity.Role;
import com.aetheria.dialogue.DialogueService;
import com.aetheria.dialogue.DialogueService.Choice;
import com.aetheria.dialogue.DialogueService.Node;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.*;
import java.util.*;

/**
 * O povo de Atlântida: uma lista fixa de 24 (uma rainha, uma oráculo, seis guardas com tridentes, quatro mercadores, quatro
 * estudiosos e oito habitantes), cada um com seu lugar de casa. Quem estiver faltando renasce no seu lugar enquanto houver um jogador
 * por perto; ninguém mais faz spawn. Rotas de dia e de noite, nomes e o que dizem.
 */
final class AtlantisPeople {
 /** x/z relativos ao centro da cidade. */
 record Slot(String id,Role role,int x,int z,String shop){}
 static final List<Slot> SLOTS=List.of(
  new Slot("queen",Role.QUEEN,0,23,null),new Slot("oracle",Role.ORACLE,0,-6,null),
  new Slot("guard_core_w",Role.GUARD,-3,-26,null),new Slot("guard_core_e",Role.GUARD,3,-26,null),new Slot("guard_academy",Role.GUARD,-42,-50,null),
  new Slot("guard_market",Role.GUARD,50,-38,null),new Slot("guard_homes",Role.GUARD,-50,38,null),new Slot("guard_harbor",Role.GUARD,42,50,null),
  new Slot("merchant_pearls",Role.MERCHANT,46,-34,"perolas"),new Slot("merchant_tridents",Role.MERCHANT,40,-31,"tridentes"),
  new Slot("merchant_abyss",Role.MERCHANT,31,-40,"abismo"),new Slot("merchant_maps",Role.MERCHANT,40,-49,"mapas"),
  new Slot("scholar_1",Role.SCHOLAR,-32,-40,null),new Slot("scholar_2",Role.SCHOLAR,-48,-40,null),new Slot("scholar_3",Role.SCHOLAR,-40,-32,null),new Slot("scholar_4",Role.SCHOLAR,-45,-36,null),
  new Slot("folk_1",Role.CITIZEN,-34,44,null),new Slot("folk_2",Role.CITIZEN,-40,47,null),new Slot("folk_3",Role.CITIZEN,-45,35,null),new Slot("folk_4",Role.CITIZEN,45,-40,null),
  new Slot("folk_5",Role.CITIZEN,40,-35,null),new Slot("folk_6",Role.CITIZEN,40,47,null),new Slot("folk_7",Role.CITIZEN,51,40,null),new Slot("folk_8",Role.CITIZEN,8,8,null));
 static final int CAP=SLOTS.size();
 static Slot slot(String id){for(var s:SLOTS)if(s.id().equals(id))return s;return null;}

 private static int[][] around(AtlantisLayout.Dome d,int[][] offsets){var out=new int[offsets.length][];for(int i=0;i<offsets.length;i++)out[i]=new int[]{d.x()+offsets[i][0],d.z()+offsets[i][1]};return out;}
 static final int[][] CORE=new int[][]{{8,8},{-8,8},{8,-8},{-8,-8},{0,-24},{24,0},{-24,0},{17,17},{-17,17},{17,-17},{-17,-17}};
 static final int[][] ACADEMY=around(AtlantisLayout.ACADEMY,new int[][]{{8,0},{-8,0},{0,8},{0,-8},{-5,4},{4,-5}});
 static final int[][] MARKET=around(AtlantisLayout.MARKET,new int[][]{{5,0},{-5,0},{0,5},{0,-5},{4,4},{-4,-4}});
 static final int[][] HOMES=around(AtlantisLayout.HOMES,new int[][]{{6,4},{0,7},{-5,-5},{0,-7},{-6,3},{5,-3},{3,3}});
 static final int[][] HARBOR=around(AtlantisLayout.HARBOR,new int[][]{{0,7},{0,-7},{11,0},{-11,0},{8,6},{-8,-6}});
 static final int[][] ORACLE={{0,-6},{5,-3},{-5,-3},{0,-6}};
 static final int[][] QUEEN={{0,23},{2,22},{-2,22}};
 static boolean night(ServerWorld w){long t=w.getTimeOfDay()%24000;return t>=13000&&t<23000;}

 /** Para onde andar em seguida (relativo ao centro), ou null para ficar. */
 static int[] next(AtlanteanEntity e,ServerWorld w,int leg){
  var r=e.getRandom();var slot=slot(e.slot());boolean night=night(w);
  int[] home=slot==null?new int[]{0,0}:new int[]{slot.x(),slot.z()};
  return switch(e.role()){
   case QUEEN->QUEEN[r.nextInt(QUEEN.length)];
   case ORACLE->ORACLE[r.nextInt(ORACLE.length)];
   case MERCHANT->night?pick(HOMES,r):home; // cuida da barraca durante o dia
   case GUARD->{
    if(slot!=null&&slot.id().startsWith("guard_core"))yield leg%3==0?home:pick(CORE,r);
    // Os guardas das cúpulas satélites guardam sua porta, depois percorrem sua cúpula e o palácio.
    yield leg%2==0?home:r.nextInt(3)==0?pick(CORE,r):pick(district(home),r);
   }
   case SCHOLAR->night?pick(HOMES,r):r.nextInt(4)==0?pick(CORE,r):pick(ACADEMY,r);
   default->{
    if(night)yield pick(HOMES,r);
    int roll=r.nextInt(10);yield roll<3?pick(district(home),r):roll<5?pick(MARKET,r):roll<7?pick(CORE,r):roll<8?pick(HARBOR,r):pick(HOMES,r);
   }
  };
 }
 private static int[] pick(int[][] list,net.minecraft.util.math.random.Random r){return list[r.nextInt(list.length)];}
 private static int[][] district(int[] at){
  var d=AtlantisLayout.domeAt(at[0],at[1]);if(d==null)d=AtlantisLayout.CORE;
  return switch(d.id()){case "academy"->ACADEMY;case "market"->MARKET;case "homes"->HOMES;case "harbor"->HARBOR;default->CORE;};
 }

 // ---------------------------------------------------------------- a chamada
 /** Preenche cada vaga vazia (no máximo CAP pessoas no total) e remove duplicatas; barato quando não falta ninguém. */
 static int maintain(ServerWorld w,BlockPos c){
  var box=new Box(c.getX()-AtlantisLayout.PLATFORM,c.getY()-4,c.getZ()-AtlantisLayout.PLATFORM,c.getX()+AtlantisLayout.PLATFORM,c.getY()+40,c.getZ()+AtlantisLayout.PLATFORM);
  var present=new HashSet<String>();int born=0;
  for(var e:w.getEntitiesByClass(AtlanteanEntity.class,box,e->true)){if(!present.add(e.slot()))e.discard();}
  for(var s:SLOTS)if(!present.contains(s.id())){
   if(!w.isChunkLoaded((c.getX()+s.x())>>4,(c.getZ()+s.z())>>4))continue;
   if(spawn(w,c,s)!=null)born++;
  }
  return born;
 }
 static AtlanteanEntity spawn(ServerWorld w,BlockPos c,Slot s){
  var e=Atlantis.ATLANTEAN.create(w);if(e==null)return null;
  int x=c.getX()+s.x(),z=c.getZ()+s.z(),y=stand(w,x,c.getY()+8,z,c.getY());
  e.setup(s.role(),s.id(),c,new BlockPos(x,y,z),s.shop());
  e.refreshPositionAndAngles(x+.5,y,z+.5,s.role()==Role.QUEEN?180:w.random.nextFloat()*360,0);
  if(!w.spawnEntity(e))return null;
  Aetheria.LOGGER.info("[Atlantis] resident slot={} role={} at {} {} {}",s.id(),s.role(),x,y,z);
  return e;
 }
 /** O ponto mais baixo para ficar de pé acima do piso (sob o toldo de uma barraca, nunca em cima dele), até `top`. */
 static int stand(ServerWorld w,int x,int top,int z,int floor){
  var p=new BlockPos.Mutable();
  for(int y=floor+1;y<=top;y++){
   p.set(x,y-1,z);if(w.getBlockState(p).getCollisionShape(w,p).isEmpty())continue;
   p.set(x,y,z);if(!w.getBlockState(p).getCollisionShape(w,p).isEmpty()||!w.getFluidState(p).isEmpty())continue;
   p.set(x,y+1,z);if(!w.getBlockState(p).getCollisionShape(w,p).isEmpty())continue;
   return y;
  }
  return floor+1;
 }
 /** Duas jangadas atracadas na bacia do porto. */
 static void boats(ServerWorld w,BlockPos c){
  var d=AtlantisLayout.HARBOR;var box=new Box(c.getX()+d.x()-16,c.getY()-3,c.getZ()+d.z()-16,c.getX()+d.x()+16,c.getY()+6,c.getZ()+d.z()+16);
  for(var b:w.getEntitiesByClass(BoatEntity.class,box,b->b.getCommandTags().contains("aetheria_atlantis")))b.discard();
  int[][] at={{6,3},{-3,-4}};
  for(int i=0;i<at.length;i++){
   var b=new BoatEntity(w,c.getX()+d.x()+at[i][0]+.5,c.getY()+.6,c.getZ()+d.z()+at[i][1]+.5);
   b.setVariant(i==0?BoatEntity.Type.CHERRY:BoatEntity.Type.MANGROVE);b.setYaw(i*90);b.addCommandTag("aetheria_atlantis");w.spawnEntity(b);
  }
 }

 // ---------------------------------------------------------------- nomes e falas
 static final List<String> MEN=List.of("Tálassos","Nereu","Glauco","Proteu","Tritão","Peleu","Delfino","Coralino","Euríalo","Ândros","Ceto","Halieu","Ponto","Nauplio");
 static final List<String> WOMEN=List.of("Anfitrite","Tétis","Galateia","Calipso","Ondina","Marina","Talia","Iara","Clio","Electra","Doris","Pérola","Neomeris","Eudora");
 static String name(UUID id,Role role,boolean female){
  if(role==Role.QUEEN)return "Nerissa";if(role==Role.ORACLE)return "Thalassa";
  var pool=female?WOMEN:MEN;return pool.get(Math.floorMod(id.hashCode()+role.ordinal()*5,pool.size()));
 }
 static String title(Role role,boolean female,String shop){
  if(shop!=null){var k=AtlantisShops.Kind.of(shop);if(k!=null)return (female?k.woman:k.man)+" de Atlântida";}
  return switch(role){case QUEEN->"Rainha de Atlântida";case ORACLE->"Oráculo do Coração";case GUARD->female?"Guardiã das Cúpulas":"Guarda das Cúpulas";
   case SCHOLAR->female?"Erudita da Academia":"Erudito da Academia";default->female?"Atlante":"Atlante";};
 }
 private static final String[][] GUARD={
  {"Bem-vindo a Atlântida, viajante da superfície. Aqui o mar respira por nós.","Nossos tridentes guardam as cúpulas. Enquanto o Coração brilhar, nada do abismo entra.","Respire fundo: dentro das cúpulas o ar é doce. Lá fora, só com a bênção da maré."},
  {"Os afogados rondam as ruínas além do Grande Portão. Não os traga até as eclusas.","As portas de cobre seguram o mar como uma cortina. Passe por elas sem medo.","Os conduítes dos santuários espantam os guardiões selvagens. Fique perto da luz."}};
 private static final String[][] SCHOLAR={
  {"Shh... a Academia das Marés guarda dez mil anos de canções do mar.","Estudamos as correntes como vocês estudam as estrelas. São parecidas, sabia?","O anel de ametista flutua porque nós pedimos com educação."},
  {"O Oráculo diz que a superfície esqueceu o nosso nome. Por isso ainda estamos vivos.","Os conduítes bebem a luz do mar e a devolvem ao Coração. Sem eles, as cúpulas apagariam.","Vendem mapas de Atlântida no Mercado. Dizem que marinheiros acham pérolas-guia em naufrágios."}};
 private static final String[][] FOLK={
  {"Um terrestre! Que pernas engraçadas você tem.","As luzes do jardim suspenso nunca se apagam. É por isso que dormimos tão bem.","Já provou sopa de alga com pérola moída? Não? Melhor assim."},
  {"À noite todos voltamos aos Jardins Suspensos. As bagas brilham como lanternas.","No porto ainda guardamos o velho submarino de cobre da rainha.","Dizem que a Rainha Nerissa conversa com as baleias. Eu acredito."}};

 static void talk(ServerPlayerEntity p,AtlanteanEntity e){DialogueService.open(p,e,()->tree(p,e),"root");}
 private static DialogueService.Tree tree(ServerPlayerEntity p,AtlanteanEntity e){
  var nodes=new LinkedHashMap<String,Node>();var back=new Choice("Entendi.","root");
  var st=AtlantisState.get(p.getServer().getOverworld());int seed=Math.floorMod(e.getUuid().hashCode(),3);
  var profile=com.aetheria.character.CharacterService.get(p);
  boolean seaKind="hydromancer".equals(profile.vocation())||"atlantean".equals(profile.lineage())||"abyssal".equals(profile.lineage());
  String name=name(e.getUuid(),e.role(),e.female());float voice=e.role()==Role.GUARD?.9F:e.female()?1.25F:1.1F;
  switch(e.role()){
   case ORACLE->{
    int stage=st.oracle.getOrDefault(p.getUuid(),0);
    String seaNote=seaKind?" "+net.minecraft.text.Text.translatable("dialogue.aetheria.atlantis.sea_kin").getString():"";
    if(stage>=2){
     nodes.put("root",new Node("O mar lembra de você agora, filho da superfície. A estrela que você acendeu brilha no Coração."+seaNote,List.of(
      new Choice("Renovar Bênção das Marés (10 min)","shrine","atlantis_shrine"),
      new Choice("Fale-me sobre o Leviatã.","leviathan"),
      new Choice("O que o mar te mostra?","vision"),
      new Choice("Até logo.","bye"))));
    }else{
     nodes.put("root",new Node("Eu vi você chegar antes de você nascer. O mar me mostra tudo... menos o que vem de cima."+seaNote,List.of(
      new Choice("Que lugar é este?","place"),
      new Choice("Posso ajudar Atlântida?","task"),
      new Choice("Renovar Bênção das Marés (10 min)","shrine","atlantis_shrine"),
      new Choice("Fale-me sobre o Leviatã.","leviathan"),
      new Choice("Até logo.","bye"))));
     nodes.put("place",Node.say("Atlântida afundou quando a superfície quebrou o pacto com o mar. Não morremos: aprendemos a respirar a luz. O Coração, aqui atrás de mim, é um conduíte antigo que guarda o ar de todas as cúpulas.",back));
     nodes.put("task",Node.say("Traga-me seis cristais de prismarinho, arrancados dos guardiões do templo afundado. Com eles acendo uma nova estrela no Coração... e te dou o que o mar não dá a ninguém. Fale comigo quando os tiver.",back));
    }
    nodes.put("leviathan",Node.say(net.minecraft.text.Text.translatable("dialogue.aetheria.atlantis.leviathan").getString(),back));
    nodes.put("vision",Node.say(List.of("Vejo um dragão de cristal sobre muralhas de pedra... e uma maré que sobe sem lua.","Vejo naufrágios guardando pérolas que cantam o caminho até nós.","Vejo você, mais velho, ensinando outros a respirar debaixo d'água.").get(seed),back));
    nodes.put("shrine",Node.say("Que a maré te carregue e ilumine seu caminho nas profundezas!",back));
    nodes.put("fail",Node.say("O Coração ainda recolhe luz para uma nova bênção. Volte em instantes.",back));
    nodes.put("bye",Node.say("As correntes nos trarão de volta um ao outro."));
   }
   case QUEEN->{
    boolean done=st.oracle.getOrDefault(p.getUuid(),0)>=2;
    String seaGreet=seaKind?" "+net.minecraft.text.Text.translatable("dialogue.aetheria.atlantis.queen_sea_kin").getString():"";
    var qChoices=new ArrayList<>(List.of(
     new Choice("Como Atlântida sobrevive aqui?","how"),
     new Choice("Quem são os atlantes?","who"),
     new Choice("Fale-me sobre o Leviatã e as marés.","leviathan"),
     new Choice("Defender o Porto das Correntes (3 ondas)","defense_go","atlantis_defense"),
     new Choice("Com sua licença, Majestade.","bye")));
    nodes.put("root",new Node((done?"O Oráculo me contou da estrela nova no Coração. Atlântida não esquece quem a ajuda.":"Então a superfície ainda envia filhos ao fundo. Sou Nerissa, rainha de Atlântida. Seja bem-vindo às cúpulas.")+seaGreet,qChoices));
    nodes.put("how",Node.say("Cinco cúpulas, um só Coração. Os conduítes dos santuários bebem a luz do mar e o Coração a transforma em ar. Há também um Marco de Viagem na entrada norte para ligar nossas águas a Maré-Vela.",back));
    nodes.put("who",Node.say("Somos o que restou de um reino que preferiu afundar a se curvar. Eruditos, guardas, mercadores de pérolas... e um povo que dança quando as bagas do jardim acendem.",back));
    nodes.put("leviathan",Node.say(net.minecraft.text.Text.translatable("dialogue.aetheria.atlantis.leviathan").getString(),back));
    nodes.put("defense_go",Node.say("Nossos tridentes estão com você! Corra ao Porto das Correntes a sudeste e contenha as três ondas abissais!",new Choice("A caminho!","bye")));
    nodes.put("fail",Node.say("As águas ao redor do porto estão calmas agora ou a defesa já está em curso.",back));
    nodes.put("bye",Node.say("Vá em paz, e volte com histórias da superfície."));
   }
   default->{
    String[][] lines=e.role()==Role.GUARD?GUARD:e.role()==Role.SCHOLAR?SCHOLAR:FOLK;
    var choices=new ArrayList<Choice>();
    if(e.role()==Role.GUARD&&"guard_harbor".equals(e.slot())){
     choices.add(new Choice("Iniciar Defesa dos Domos (3 ondas)","defense_go","atlantis_defense"));
     nodes.put("defense_go",Node.say("Sinal dado! Afogados e guardiões estão avançando sobre o Porto — prepare-se!",new Choice("Vamos lutar!","bye")));
     nodes.put("fail",Node.say("O porto já está em combate ou recém-defendido. Aguarde a próxima maré.",back));
    }
    choices.add(new Choice("Alguma novidade?","news"));
    choices.add(new Choice("Onde fica cada lugar?","where"));
    choices.add(new Choice("Até mais.","bye"));
    nodes.put("root",new Node(lines[0][seed],choices));
    nodes.put("news",Node.say(lines[1][seed],back));
    nodes.put("where",Node.say("O Templo do Coração fica no centro, com a rainha, o Oráculo e o Marco de Viagem. A noroeste, a Academia; a nordeste, o Mercado das Pérolas; a sudoeste, os Jardins Suspensos; a sudeste, o Porto das Correntes.",back));
    nodes.put("bye",Node.say(e.role()==Role.GUARD?"Que a maré te guarde.":"Até a próxima maré!"));
   }
  }
  return new DialogueService.Tree(name,voice,nodes,"","DEFAULT");
 }
 private AtlantisPeople(){}
}
