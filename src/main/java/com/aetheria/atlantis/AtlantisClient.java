package com.aetheria.atlantis;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;

/**
 * Lado do cliente de Atlântida: o renderizador dos atlantes e a ambientação da cidade assim que o servidor diz onde ela fica -
 * partículas luminosas subindo dentro das cúpulas, bolhas em volta de quem nada, cascatas de luz sobre as quatro bacias do
 * palácio e um brilho em cada eclusa. Um punhado de partículas por tick, só a até 120 blocos da cidade.
 */
@Environment(EnvType.CLIENT)
public final class AtlantisClient {
 private static AtlantisSitePayload site;
 /** O último aviso do servidor sobre Atlântida, ou null (o QA lê). */
 public static AtlantisSitePayload site(){return site;}
 public static void init(){
  EntityRendererRegistry.register(Atlantis.ATLANTEAN,AtlanteanRenderer::new);
  ClientPlayNetworking.registerGlobalReceiver(AtlantisSitePayload.ID,(p,ctx)->ctx.client().execute(()->site=p));
  ClientPlayConnectionEvents.DISCONNECT.register((h,c)->site=null);
  ClientTickEvents.END_CLIENT_TICK.register(AtlantisClient::tick);
 }
 /** True quando a câmera está dentro do ar de uma das cúpulas (QA). */
 public static boolean insideDome(BlockPos p){
  if(site==null)return false;var c=site.center();return AtlantisLayout.inside(p.getX()-c.getX(),p.getY()-c.getY(),p.getZ()-c.getZ());
 }
 private static void tick(MinecraftClient c){
  if(site==null||!site.built()||c.world==null||c.player==null||c.isPaused())return;
  var o=site.center();var pl=c.player;double dx=pl.getX()-o.getX(),dz=pl.getZ()-o.getZ();
  if(dx*dx+dz*dz>120*120||pl.getY()>c.world.getSeaLevel()+4)return;
  var r=c.world.random;
  for(int i=0;i<3;i++){
   double x=pl.getX()+(r.nextDouble()-.5)*14,y=pl.getY()+(r.nextDouble()-.3)*8,z=pl.getZ()+(r.nextDouble()-.5)*14;
   var at=BlockPos.ofFloored(x,y,z);
   if(c.world.getFluidState(at).isEmpty()){if(AtlantisLayout.inside(at.getX()-o.getX(),at.getY()-o.getY(),at.getZ()-o.getZ())&&r.nextInt(3)==0)c.world.addParticle(ParticleTypes.GLOW,x,y,z,0,.015,0);}
   else c.world.addParticle(r.nextInt(4)==0?ParticleTypes.GLOW:ParticleTypes.BUBBLE,x,y,z,0,.04,0);
  }
  if(Math.abs(dx)<40&&Math.abs(dz)<40)for(int[] b:AtlantisDistricts.BASINS){
   double x=o.getX()+b[0]+.5+(r.nextDouble()-.5)*1.4,z=o.getZ()+b[1]+.5+(r.nextDouble()-.5)*1.4;
   c.world.addParticle(ParticleTypes.END_ROD,x,o.getY()+4+r.nextDouble()*16,z,0,-.08,0);
  }
  if(c.world.getTime()%3==0)for(var d:AtlantisLayout.DOMES){
   int a=d.r()+4;double x=o.getX()+d.x()+d.door().getOffsetX()*(a+.5)+.5,z=o.getZ()+d.z()+d.door().getOffsetZ()*(a+.5)+.5;
   if(pl.squaredDistanceTo(x,pl.getY(),z)>24*24)continue;
   double lat=(r.nextDouble()-.5)*3;
   c.world.addParticle(ParticleTypes.GLOW,x+d.door().getOffsetZ()*lat,o.getY()+1+r.nextDouble()*2,z+d.door().getOffsetX()*lat,0,.01,0);
  }
 }
 private AtlantisClient(){}
}
