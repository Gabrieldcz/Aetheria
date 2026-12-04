package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import com.aetheria.atlantis.AtlanteanEntity;
import com.aetheria.atlantis.AtlantisClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.MusicSound;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import java.util.*;

/**
 * QA de Atlântida (tag do diretório de execução "atlantis-"): encontra o local, ergue a cidade (forçado) e, quando ela fica de pé, confere o
 * ar dentro dos domos, o povo, o título e o tema de entrada, e tira fotos de fora e de dentro.
 * Linhas de log: [AtlantisQA] PASS/FAIL ..., depois [AtlantisQA] COMPLETE failed=N.
 */
final class AtlantisSmokeTest {
 private int age,phase,since,failed;private final Set<String> shots=new HashSet<>();
 private void command(MinecraftClient c,String s){c.getNetworkHandler().sendChatCommand(s);}
 private void check(boolean ok,String what){if(!ok)failed++;Aetheria.LOGGER.info("[AtlantisQA] {} {}",ok?"PASS":"FAIL",what);}
 private void capture(MinecraftClient c,String name){
  if(!shots.add(name))return;c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();
  ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),m->Aetheria.LOGGER.info("[AtlantisQA] screenshot {}",m.getString()));
 }
 private void stop(MinecraftClient c){Aetheria.LOGGER.info("[AtlantisQA] COMPLETE failed={}",failed);c.scheduleStop();phase=99;}
 private void next(){phase++;since=age;}
 void tick(MinecraftClient c){
  age++;int b=age-since;
  if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
  if(phase==99)return;
  if(age==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
  if(age==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");
   command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");command(c,"effect give @s night_vision infinite 0 true");command(c,"effect give @s water_breathing infinite 0 true");}
  if(age<80)return;
  if(age==80){since=80;b=0;} // as fases contam a partir daqui, para que o primeiro tick delas (b==1) seja realmente alcançado
  if(c.player.getAbilities().allowFlying&&phase<6)c.player.getAbilities().flying=true;
  var site=AtlantisClient.site();
  switch(phase){
   // O servidor pode ainda estar procurando (alguns segundos depois do início): pergunta de novo a cada 10 s, desiste só depois de 5 min.
   case 0->{if(b%200==1)command(c,"aetheria atlantis locate");if(site!=null){
     int depth=c.world.getSeaLevel()-site.center().getY();double dist=Math.hypot(site.center().getX()-c.player.getX(),site.center().getZ()-c.player.getZ());
     check(depth>=30,"site is deep (depth "+depth+")");check(dist>=1500,"site is far from spawn ("+(int)dist+" blocks)");
     Aetheria.LOGGER.info("[AtlantisQA] site {} depth={} dist={}",site.center(),depth,(int)dist);next();}
    else if(b>6000){check(false,"atlantis locate answered");stop(c);}}
   case 1->{if(b==1||b%2400==0&&(site==null||!site.built()&&site.progress()==0))command(c,"aetheria atlantis tp");
    if(b%200==100)command(c,"aetheria atlantis status");
    if(b%200==150&&site!=null)Aetheria.LOGGER.info("[AtlantisQA] building progress={} leaks={} tick={}",site.progress(),site.leaks(),b);
    if(site!=null&&site.built()&&b>200){check(site.leaks()==0,"no water left inside the domes (leaks "+site.leaks()+")");check(b<24000,"built in "+b+" ticks");next();}
    else if(b>48000){check(false,"city finished building (progress "+(site==null?-1:site.progress())+")");stop(c);}}
   case 2->{var o=site.center();
    if(b==1)command(c,"tp @s "+(o.getX()+.5)+" "+(o.getY()+12)+" "+(o.getZ()-104.5)+" 0 8");
    if(b==200){c.options.hudHidden=true;}
    if(b==205)capture(c,"atlantis-gate.png");
    if(b==210)command(c,"tp @s "+(o.getX()-72.5)+" "+(o.getY()+26)+" "+(o.getZ()-72.5)+" -45 18");
    if(b==400)capture(c,"atlantis-aerial.png");
    if(b==405)command(c,"tp @s "+(o.getX()+.5)+" "+(o.getY()+3)+" "+(o.getZ()-46.5)+" 0 2");
    if(b==580)capture(c,"atlantis-door.png");
    if(b==460){
     var title=com.aetheria.client.CityTitleHud.current();check("Atlântida".equals(title),"entrance title shown ("+title+")");
     var entry=net.minecraft.registry.Registries.SOUND_EVENT.getEntry(Identifier.of("aetheria","music.city_atlantida"));
     check(entry.isPresent()&&c.getMusicTracker().isPlayingType(new MusicSound(entry.get(),0,0,true)),"entrance theme city_atlantida playing");
     check(c.player.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.CONDUIT_POWER),"blessing of the tide (conduit power)");
    }
    if(b==590){c.options.hudHidden=false;check(!AtlantisClient.insideDome(c.player.getBlockPos())&&c.player.isSubmergedInWater(),"door shot taken from the open water");next();}}
   case 3->{var o=site.center();
    if(b==1){c.player.getAbilities().flying=false;command(c,"aetheria atlantis tp");}
    if(b==100){
     var at=c.player.getBlockPos();check(AtlantisClient.insideDome(at),"teleported inside the palace dome");
     check(c.world.getFluidState(at).isEmpty()&&c.world.getFluidState(at.up()).isEmpty()&&!c.player.isSubmergedInWater(),"player stands in air");
     int air=0,wet=0;
     for(int dx=-14;dx<=14;dx++)for(int dz=-14;dz<=14;dz++)for(int dy=1;dy<=8;dy++){var p=new BlockPos(o.getX()+dx,o.getY()+dy,o.getZ()-18+dz);
      if(!AtlantisClient.insideDome(p))continue;air++;if(!c.world.getFluidState(p).isEmpty()&&!c.world.getBlockState(p).isOf(net.minecraft.block.Blocks.WATER))wet++;}
     // água dentro do palácio só existe no canal (y=0), nas bacias (y=1, muradas) e no globo do coração: qualquer outra conta como vazamento
     int loose=0;for(int dx=-24;dx<=24;dx++)for(int dz=-24;dz<=24;dz++)for(int dy=2;dy<=4;dy++){var p=new BlockPos(o.getX()+dx,o.getY()+dy,o.getZ()+dz);if(AtlantisClient.insideDome(p)&&!c.world.getFluidState(p).isEmpty()&&Math.abs(dx)+Math.abs(dz)>4)loose++;}
     check(air>500&&loose==0,"palace air is dry (cells "+air+", loose water "+loose+", waterlogged "+wet+")");
    }
    if(b==400){
     var people=c.world.getEntitiesByClass(AtlanteanEntity.class,c.player.getBoundingBox().expand(110),e->e.isAlive());
     var roles=new EnumMap<AtlanteanEntity.Role,Integer>(AtlanteanEntity.Role.class);for(var e:people)roles.merge(e.role(),1,Integer::sum);
     Aetheria.LOGGER.info("[AtlantisQA] people={} roles={}",people.size(),roles);
     check(people.size()>=18&&people.size()<=24,"atlanteans present and capped ("+people.size()+")");
     check(roles.containsKey(AtlanteanEntity.Role.QUEEN)&&roles.containsKey(AtlanteanEntity.Role.ORACLE)&&roles.getOrDefault(AtlanteanEntity.Role.GUARD,0)>=4&&roles.getOrDefault(AtlanteanEntity.Role.MERCHANT,0)>=4,"queen, oracle, guards and merchants present");
     c.options.hudHidden=true;
    }
    if(b==405)capture(c,"atlantis-heart.png");
    if(b==410)command(c,"tp @s "+(o.getX()+.5)+" "+(o.getY()+3)+" "+(o.getZ()+15.5)+" 180 -18");
    if(b==520)capture(c,"atlantis-dome-ceiling.png");
    if(b==525)command(c,"tp @s "+(o.getX()+40.5)+" "+(o.getY()+1)+" "+(o.getZ()-27.5)+" 180 6");
    if(b==660)capture(c,"atlantis-market.png");
    if(b==665)command(c,"tp @s "+(o.getX()-35.5)+" "+(o.getY()+1)+" "+(o.getZ()+33.5)+" 30 -12");
    if(b==800)capture(c,"atlantis-gardens.png");
    if(b==805)command(c,"tp @s "+(o.getX()+40.5)+" "+(o.getY()+2)+" "+(o.getZ()+52.5)+" 180 12");
    if(b==940)capture(c,"atlantis-harbor.png");
    if(b==945)command(c,"tp @s "+(o.getX()-40.5)+" "+(o.getY()+2)+" "+(o.getZ()-30.5)+" 180 4");
    if(b==1080)capture(c,"atlantis-academy.png");
    if(b==1100){c.options.hudHidden=false;stop(c);}
   }
   default->{}
  }
 }
}
