package com.aetheria.city;
import org.junit.jupiter.api.Test;
import com.google.gson.Gson;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class CityBlueprintTest {
 private CityBlueprint read(String id)throws Exception{return new Gson().fromJson(Files.readString(Path.of("src/main/resources/data/aetheria/cities/"+id+".json")),CityBlueprint.class);}
 @Test void productionBlueprintsKeepRequiredContentAndBuriedFoundation()throws Exception{
  for(var id:List.of("limiar","vidral","forjaluto","mare_vela")){var b=read(id);assertEquals(12,b.pieces().size());assertEquals(7,b.pieces().stream().filter(p->p.role().startsWith("house_")).count());assertEquals(4,b.pieces().stream().filter(p->p.role().startsWith("house_")).map(CityBlueprint.Piece::role).distinct().count());
   assertTrue(b.pieces().stream().allMatch(p->p.y()==-16));assertEquals(64,b.wall().radius());assertEquals(32,b.wall().approachLength());
   for(var p:b.pieces())assertTrue(Files.exists(Path.of("src/main/resources/data/aetheria/structure/"+p.template().substring("aetheria:".length())+".nbt")),p.template());
   assertTrue(b.residents().stream().allMatch(r->Set.of("iara","nilo","vespera","orun","elian","salvia","brasa","mael").contains(r.type())));
  }
  assertEquals(4,read("limiar").residents().size());assertEquals(3,read("vidral").residents().size());
 }
 @Test void fixedSitesStayInRequestedRangesEvenAfterThreeWaterSteps()throws Exception{
  var a=read("limiar");var b=read("vidral");assertEquals(224,a.offsetX());assertEquals(0,a.offsetZ());assertEquals(0,b.offsetX());assertEquals(-736,b.offsetZ());
  assertTrue(a.offsetX()+3*a.waterStep()<=300);assertTrue(-b.offsetZ()+3*b.waterStep()<=900);
 }
 @Test void houseIdsSelectAllSixThemesDeterministically()throws Exception{
  var themes=List.of("smith","alchemist","innkeeper","weaver","hunter","scholar");
  for(var id:List.of("limiar","vidral","forjaluto","mare_vela")){
   var b=read(id);var used=new HashSet<String>();var ids=new HashSet<String>();
   for(var p:b.pieces()){
    assertTrue(ids.add(p.id()),"Duplicate house/service ID");
    if(p.role().startsWith("house_")){var theme=themes.get(Math.floorMod(p.id().hashCode(),6));used.add(theme);assertTrue(p.template().endsWith("_"+theme));}
   }
   assertEquals(6,used.size());
  }
 }
 @Test void newDirectionsStayFiveHundredBlocksFromEveryOtherCityForAllWaterCandidates()throws Exception{
  var all=List.of(read("limiar"),read("vidral"),read("forjaluto"),read("mare_vela"));
  assertEquals(-832,all.get(2).offsetX());assertEquals(960,all.get(3).offsetZ());
  for(int i=0;i<all.size();i++)for(int j=i+1;j<all.size();j++)for(int a=0;a<4;a++)for(int b=0;b<4;b++){
   var c=all.get(i);var d=all.get(j);
   double dx=c.offsetX()+Integer.signum(c.offsetX())*a*c.waterStep()-d.offsetX()-Integer.signum(d.offsetX())*b*d.waterStep();
   double dz=c.offsetZ()+Integer.signum(c.offsetZ())*a*c.waterStep()-d.offsetZ()-Integer.signum(d.offsetZ())*b*d.waterStep();
   assertTrue(Math.hypot(dx,dz)>=500,c.id()+" / "+d.id());
  }
 }
 @Test void flexibleValidationAcceptsEveryShippedTownAndNamesEachProblem()throws Exception{
  for(var id:List.of("limiar","vidral","forjaluto","mare_vela"))assertEquals(List.of(),CityBlueprint.problems(id,read(id)),id);
  var b=read("limiar");
  // A smaller town with a wider street and lots pulled in is fine now; the old lock refused it.
  var smaller=new CityBlueprint(b.id(),b.name(),b.subtitle(),b.offsetX(),b.offsetZ(),b.waterStep(),48,b.plaza(),
   b.pieces().stream().map(p->new CityBlueprint.Piece(p.id(),p.template(),p.x()*40/56,p.y(),p.z()*40/56,p.role())).toList(),
   new CityBlueprint.Streets(b.streets().x(),b.streets().z(),5),new CityBlueprint.Wall(48,b.wall().height(),b.wall().gateHalfWidth(),b.wall().approachLength()),b.lamps(),b.gardens(),b.residents(),b.districts());
  assertEquals(List.of(),CityBlueprint.problems("limiar",smaller));
  // Past the ground the generator levels, too small, or a lot through the wall: each is named.
  var huge=new CityBlueprint(b.id(),b.name(),b.subtitle(),b.offsetX(),b.offsetZ(),b.waterStep(),80,b.plaza(),b.pieces(),b.streets(),b.wall(),b.lamps(),b.gardens(),b.residents(),b.districts());
  assertTrue(CityBlueprint.problems("limiar",huge).stream().anyMatch(s->s.startsWith("raio 80")));
  var outside=new ArrayList<>(b.pieces());outside.set(0,new CityBlueprint.Piece("fora","aetheria:x",60,-16,0,"house_x"));
  var through=new CityBlueprint(b.id(),b.name(),b.subtitle(),b.offsetX(),b.offsetZ(),b.waterStep(),b.radius(),b.plaza(),outside,b.streets(),b.wall(),b.lamps(),b.gardens(),b.residents(),b.districts());
  assertTrue(CityBlueprint.problems("limiar",through).contains("lote fora fora do raio 56"));
  var twice=new ArrayList<>(b.pieces());twice.add(b.pieces().get(1));
  var repeated=new CityBlueprint(b.id(),b.name(),b.subtitle(),b.offsetX(),b.offsetZ(),b.waterStep(),b.radius(),b.plaza(),twice,b.streets(),b.wall(),b.lamps(),b.gardens(),b.residents(),b.districts());
  assertTrue(CityBlueprint.problems("limiar",repeated).contains("lote repetido "+b.pieces().get(1).id()));
  assertEquals(64,CityBlueprint.MAX_RADIUS,"the generator levels 64 blocks of town");
 }
}
