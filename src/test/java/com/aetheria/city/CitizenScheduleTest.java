package com.aetheria.city;
import com.aetheria.LangLines;
import com.aetheria.city.CitizenSchedule.Activity;
import com.aetheria.city.CitizenSchedule.Duty;
import com.aetheria.city.CitizenSchedule.Ledger;
import com.aetheria.city.CitizenSchedule.Persona;
import com.aetheria.city.CitizenSchedule.Verdict;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CitizenScheduleTest {
 static final Persona PLAIN=new Persona(0,true,false,false),HOMEBODY=new Persona(0,false,false,false);
 @Test void aTownsfolkDay(){
  assertEquals(Activity.WAKE,CitizenSchedule.townsfolk(500,1,PLAIN,"baker"));
  assertEquals(Activity.WORK,CitizenSchedule.townsfolk(3000,1,PLAIN,"baker"));
  assertEquals(Activity.LUNCH,CitizenSchedule.townsfolk(6000,1,PLAIN,"baker"));
  assertEquals(Activity.WORK,CitizenSchedule.townsfolk(8000,1,PLAIN,"baker"));
  assertEquals(Activity.ERRAND,CitizenSchedule.townsfolk(8000,1,PLAIN,"laborer"));
  assertEquals(Activity.SOCIAL,CitizenSchedule.townsfolk(10000,1,PLAIN,"baker"));
  assertEquals(Activity.EVENING,CitizenSchedule.townsfolk(15000,1,PLAIN,"baker"));
  assertEquals(Activity.HOME,CitizenSchedule.townsfolk(15000,1,HOMEBODY,"baker"));
  assertEquals(Activity.SLEEP,CitizenSchedule.townsfolk(21000,1,PLAIN,"baker"));
  assertEquals(Activity.SLEEP,CitizenSchedule.townsfolk(-1000,1,PLAIN,"baker")); // antes do amanhecer, qualquer contagem de dias
  assertEquals(Activity.TEMPLE,CitizenSchedule.townsfolk(10000,1,new Persona(0,true,true,false),"baker"));
  assertEquals(Activity.EVENING,CitizenSchedule.townsfolk(19000,1,new Persona(0,true,false,true),"baker"));
 }
 @Test void festaBringsEveryoneOut(){
  long festa=-1;for(long d=0;d<8;d++)if(CitizenSchedule.festa(d)){festa=d;break;}
  assertTrue(festa>=0);assertFalse(CitizenSchedule.festa(festa+1));
  assertEquals(Activity.FESTA,CitizenSchedule.townsfolk(festa*24000+15000,festa,HOMEBODY,null));
  assertEquals(Activity.FESTA,CitizenSchedule.merchant(festa*24000+15000,festa,HOMEBODY));
 }
 @Test void personasSpreadTheDayAndMostEveningsAreInThePlaza(){
  var rnd=new Random(7);int sociable=0,early=0,late=0;
  for(int i=0;i<2000;i++){var p=Persona.of(rnd.nextLong());assertTrue(Math.abs(p.offset())<=600);if(p.sociable())sociable++;if(p.offset()<-300)early++;if(p.offset()>300)late++;}
  assertTrue(sociable>1200&&sociable<1600,"about 70% sociable: "+sociable);assertTrue(early>300&&late>300);
  // O QA de vida urbana conta os moradores na praça à meia-noite: a maioria ainda precisa estar na rua.
  int out=0;rnd=new Random(3);for(int i=0;i<1000;i++){var a=CitizenSchedule.townsfolk(18000,1,Persona.of(rnd.nextLong()),"baker");if(a==Activity.EVENING||a==Activity.FESTA)out++;}
  assertTrue(out>500,"in the plaza at midnight: "+out);
  // Ao meio-dia ninguém está dormindo, e poucos estão parados no trabalho (as ruas precisam se mexer).
  rnd=new Random(5);for(int i=0;i<1000;i++){var a=CitizenSchedule.townsfolk(6000,1,Persona.of(rnd.nextLong()),"farmer");assertNotEquals(Activity.SLEEP,a);assertNotEquals(Activity.HOME,a);}
 }
 @Test void merchantsMindTheStallByDayAndGoHomeAtNight(){
  for(long t=600;t<12000;t+=500)if(t<5500||t>=6500)assertEquals(Activity.WORK,CitizenSchedule.merchant(t,1,PLAIN),"t="+t);
  assertEquals(Activity.LUNCH,CitizenSchedule.merchant(6000,1,new Persona(2,true,false,false)));
  assertEquals(Activity.SLEEP,CitizenSchedule.merchant(21000,1,PLAIN));
  assertEquals(Activity.HOME,CitizenSchedule.merchant(15000,1,HOMEBODY));
 }
 @Test void workplaces(){
  assertEquals("market",CitizenSchedule.workplace("baker"));assertEquals("temple",CitizenSchedule.workplace("priest"));
  assertEquals("special",CitizenSchedule.workplace("glassblower"));assertEquals("plaza",CitizenSchedule.workplace(null));
  for(var t:List.of("farmer","baker","smith","fisher","scholar","washer","herbalist","burgher","laborer","weaver","lamplighter","glassblower","foundryman","sailor","priest"))
   assertTrue(Set.of("market","temple","special","park","tavern","plaza","streets").contains(CitizenSchedule.workplace(t)),t);
 }
 @Test void theWatchChangesAtDawnAndDusk(){
  assertEquals(0,CitizenSchedule.watch(100));assertEquals(1,CitizenSchedule.watch(12000));assertEquals(0,CitizenSchedule.watch(24000+11999));
  for(int watch=0;watch<2;watch++){long t=watch*12000+100;int gates=0,patrols=0,rest=0;
   for(int slot=0;slot<8;slot++){var d=CitizenSchedule.guard(slot,t,true);if(d==Duty.GATE)gates++;if(d==Duty.PATROL_INNER||d==Duty.PATROL_OUTER)patrols++;if(d==Duty.REST)rest++;}
   assertTrue(gates>=2&&patrols>=3&&rest==1,"watch "+watch);
   // Uma cidade sem a muralha externa não tem rondas externas.
   for(int slot=0;slot<8;slot++)assertNotEquals(Duty.PATROL_OUTER,CitizenSchedule.guard(slot,t,false));
   // Os seis primeiros guardas de uma cidade pequena mantêm pelo menos um portão e três em movimento.
   int g6=0,m6=0;for(int slot=0;slot<6;slot++){var d=CitizenSchedule.guard(slot,t,false);if(d==Duty.GATE)g6++;if(d==Duty.PATROL_INNER)m6++;}
   assertTrue(g6>=1&&m6>=2,"six guards, watch "+watch);
  }
  // O turno de alguém muda entre as vigílias (uma troca de turno), e os portões continuam no alcance.
  int changed=0;for(int slot=0;slot<8;slot++){if(CitizenSchedule.guard(slot,100,true)!=CitizenSchedule.guard(slot,12100,true))changed++;for(long t:new long[]{100,12100}){int g=CitizenSchedule.gate(slot,t,8);assertTrue(g>=0&&g<8);assertTrue(CitizenSchedule.gate(slot,t,4)<4);}}
  assertTrue(changed>=4);
 }
 @Test void warningsThenTheGuardsThenForgiveness(){
  var l=new Ledger();long t=1000;
  assertEquals(Verdict.WARNING,l.offend(t,1));assertFalse(l.hostile(t));
  assertEquals(Verdict.LAST_WARNING,l.offend(t+40,1));assertFalse(l.hostile(t+40));
  assertEquals(Verdict.HOSTILE,l.offend(t+80,1));assertTrue(l.hostile(t+81));
  assertTrue(l.hostile(t+80+Ledger.HOSTILE_TICKS-1));assertFalse(l.hostile(t+80+Ledger.HOSTILE_TICKS));
  // Enquanto é caçado, nada é esquecido; depois, uma infração some a cada minuto.
  assertEquals(3,l.offences(t+80+Ledger.HOSTILE_TICKS/2));
  assertFalse(l.clean(t+80+Ledger.HOSTILE_TICKS));
  assertTrue(l.clean(t+80+Ledger.HOSTILE_TICKS+3*Ledger.FORGIVE_TICKS));
  // Golpear um guarda conta em dobro: direto para o último aviso.
  var g=new Ledger();assertEquals(Verdict.LAST_WARNING,g.offend(0,2));
  // Uma infração antiga já sumiu: um primeiro aviso novo.
  var f=new Ledger();f.offend(0,1);assertEquals(Verdict.WARNING,f.offend(Ledger.FORGIVE_TICKS+5,1));
  // A multa limpa tudo.
  g.offend(10,2);assertTrue(g.hostile(11));g.pardon();assertFalse(g.hostile(11));assertTrue(g.clean(11));
 }
 @Test void everyLineIsThereAndInPortuguese(){
  // the lines are language keys now (F17): read them as a Portuguese and an English client would; a missing key fails
  java.util.function.Consumer<String> both=l->{assertFalse(LangLines.pt(l).isBlank(),l);assertFalse(LangLines.en(l).isBlank(),l);};
  for(long s=0;s<40;s++){
   for(int kind=0;kind<3;kind++)for(long t:new long[]{1000,8000,15000})both.accept(CitizenTalk.greet(kind,t,s,"limiar"));
   for(var city:List.of("limiar","vidral","forjaluto","mare_vela","valcoroa","outra")){var l=CitizenTalk.smallTalk(city,s);assertEquals(2,l.length);both.accept(l[0]);both.accept(l[1]);both.accept(CitizenTalk.merchantCall(city,s));}
   for(var v:Verdict.values())both.accept(CitizenTalk.warning(v,s));
   both.accept(CitizenTalk.help(s));both.accept(CitizenTalk.guardCall(s));both.accept(CitizenTalk.retreat(s));
  }
  boolean morning=false,evening=false;for(long s=0;s<20;s++){morning|=LangLines.pt(CitizenTalk.greet(2,1000,s,"limiar")).contains("Bom dia");evening|=LangLines.pt(CitizenTalk.greet(0,15000,s,"limiar")).contains("Boa noite");}
  assertTrue(morning&&evening);
  for(int ph=0;ph<3;ph++)for(boolean festa:new boolean[]{false,true}){assertTrue(LangLines.pt(CitizenTalk.watchCall(ph,"vidral",festa)).contains("Vidral"));assertTrue(LangLines.en(CitizenTalk.watchCall(ph,"mare_vela",festa)).contains("Maré-Vela"));}
  for(var a:Activity.values())both.accept(CitizenTalk.doing(a,false,Duty.GATE));
  for(var d:Duty.values())both.accept(CitizenTalk.doing(Activity.WORK,true,d));
 }
 @org.junit.jupiter.api.Test void ledgerSurvivesARestart(){
  var l=new Ledger();long t=5000;l.offend(t,2);l.offend(t+40,1);l.hunted=true;
  var back=Ledger.load(l.save());
  assertTrue(back.hostile(t+100));assertTrue(back.hunted);assertEquals(l.offences(t+100),back.offences(t+100));
  assertFalse(back.hostile(t+40+Ledger.HOSTILE_TICKS+1));
 }
}
