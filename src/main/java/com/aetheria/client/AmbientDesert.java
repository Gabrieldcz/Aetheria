package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.util.AmbienceRules;
import com.aetheria.util.MirageRules;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;
import org.joml.Matrix4f;

/**
 * F14: the desert's heat, client-only. In the hot hours of a clear day, out on the dunes, a mirage lies on the sand far
 * ahead - a band of sky-coloured light like water, its top edge trembling - and fades as the walker comes near (it is
 * never reached; a new one shows further on a while later). Nearer, a faint strip of air trembles low over the sand.
 * Both thin out with the ambience setting; reduced motion stills the tremor.
 * Heights come from MOTION_BLOCKING: the client is not sent the NO_LEAVES map, and read it as the world's bottom.
 */
@Environment(EnvType.CLIENT)
public final class AmbientDesert {
    private static final Identifier TEX=Identifier.of("aetheria","textures/entity/land/mirage.png");
    private static final TagKey<Biome> DUNES=TagKey.of(RegistryKeys.BIOME,Identifier.of("aetheria","land/dune_land"));
    private static final int COLUMNS=12;
    private static ClientWorld world;
    private static Vec3d mirage;private static int rest;private static boolean heat;private static float level;
    /** QA: the mirage's distance from the camera, or -1 when there is none. */
    public static double qaMirage(){var c=MinecraftClient.getInstance();return mirage==null||c.player==null?-1:Math.sqrt(sqH(mirage,c.player.getEyePos()));}
    public static boolean qaHeat(){return heat;}
    /** QA: each condition of the heat, as last read. */
    public static String qaWhy(){return why;}
    private static String why="";

    public static void tick(MinecraftClient c){
        if(c.world!=world){world=c.world;mirage=null;rest=0;heat=false;}
        if(c.world==null||c.player==null||c.isPaused()||c.world.getTime()%10!=0)return;
        var w=c.world;var eye=c.player.getEyePos();var at=BlockPos.ofFloored(eye);
        var prefs=ClientPreferences.get();
        level=w.getRegistryKey()==net.minecraft.world.World.OVERWORLD?AmbienceRules.level(prefs.ambience,prefs.reducedMotion):0;
        int ground=w.getTopY(Heightmap.Type.MOTION_BLOCKING,at.getX(),at.getZ());
        heat=level>0&&MirageRules.hot(w.getTimeOfDay(),w.isRaining())&&w.getBiome(at).isIn(DUNES)&&w.isSkyVisible(at)&&eye.y-ground<8;
        why="level="+level+" hot="+MirageRules.hot(w.getTimeOfDay(),w.isRaining())+" time="+w.getTimeOfDay()+" rain="+w.isRaining()+" dunes="+w.getBiome(at).isIn(DUNES)
            +" biome="+w.getBiome(at).getKey().map(k->k.getValue().toString()).orElse("?")+" sky="+w.isSkyVisible(at)+" above="+(eye.y-ground);
        if(!heat){mirage=null;return;}
        if(mirage!=null){
            double d=Math.sqrt(sqH(mirage,eye));
            if(d<MirageRules.NEAR||d>MirageRules.FAR+10){mirage=null;rest=12;} // reached (so gone) or left behind
            return;
        }
        if(rest>0){rest--;return;}
        // Far ahead where the camera looks, a little to one side, on sand no higher than the eye.
        double yaw=Math.toRadians(c.player.getYaw()+(w.random.nextFloat()-.5F)*30);
        double x=eye.x-Math.sin(yaw)*MirageRules.PLACE,z=eye.z+Math.cos(yaw)*MirageRules.PLACE;
        var p=BlockPos.ofFloored(x,0,z);
        if(!w.isChunkLoaded(p.getX()>>4,p.getZ()>>4)||!w.getBiome(p.withY(ground)).isIn(DUNES))return;
        // On the line of the horizon, where the ground meets the sky: the steepest rise of the ground seen along the way,
        // carried out to the mirage's distance. Lying on the sand it was hidden by every dune between (heat5); at a fixed
        // height under the eye it floated in the sky when seen from a hill (heat6).
        double rise=-1;
        for(double d=8;d<=MirageRules.PLACE;d+=4){
            int gx=MathHelper.floor(eye.x-Math.sin(yaw)*d),gz=MathHelper.floor(eye.z+Math.cos(yaw)*d);
            if(!w.isChunkLoaded(gx>>4,gz>>4))return;
            rise=Math.max(rise,(w.getTopY(Heightmap.Type.MOTION_BLOCKING,gx,gz)-eye.y)/d);
        }
        if(rise>=0)return; // a dune higher than the eye in the way: it would be behind it
        int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING,p.getX(),p.getZ());
        mirage=new Vec3d(x,Math.max(y+.05,eye.y+rise*MirageRules.PLACE-.4),z);
    }

    public static void render(WorldRenderContext ctx){
        if(world==null||!heat)return;
        var c=MinecraftClient.getInstance();float delta=ctx.tickCounter().getTickDelta(true);Vec3d cam=ctx.camera().getPos();
        var immediate=c.getBufferBuilders().getEntityVertexConsumers();var layer=RenderLayer.getEntityTranslucentEmissive(TEX);
        VertexConsumer v=immediate.getBuffer(layer);Matrix4f m=new Matrix4f();
        Vec3d sky=world.getSkyColor(cam,delta);long t=world.getTime();boolean still=ClientPreferences.get().reducedMotion;
        // Water-pale blue with a little of the sky in it (the Dunas' sky is sand-coloured: all sky, and it vanished in the haze).
        int r=(int)(MathHelper.clamp(sky.x*.3+.75*.7,0,1)*255),g=(int)(MathHelper.clamp(sky.y*.3+.85*.7,0,1)*255),b=(int)(MathHelper.clamp(sky.z*.3+.95*.7,0,1)*255);
        if(mirage!=null){
            float fade=MirageRules.fade(Math.sqrt(sqH(mirage,cam)))*level;
            if(fade>0)band(v,m,mirage,cam,36,3F,(int)(fade*.85F*255),r,g,b,t,delta,still);
        }
        // The heat itself: a faint trembling strip of air low over the sand, 16 blocks ahead of the eye.
        var look=ctx.camera().getHorizontalPlane();
        double hx=cam.x+look.x()*16,hz=cam.z+look.z()*16;
        int hy=world.getTopY(Heightmap.Type.MOTION_BLOCKING,MathHelper.floor(hx),MathHelper.floor(hz));
        if(hy<=cam.y)band(v,m,new Vec3d(hx,Math.max(hy+.1,cam.y-2.5),hz),cam,40,1.2F,(int)(.14F*level*255),255,250,235,t+40,delta,still);
        immediate.draw(layer);
    }

    /** A band facing the camera, standing on the sand at {@code at}, its top edge trembling column by column. */
    private static void band(VertexConsumer v,Matrix4f m,Vec3d at,Vec3d cam,float width,float height,int alpha,int r,int g,int b,long t,float delta,boolean still){
        double dx=at.x-cam.x,dz=at.z-cam.z,l=Math.max(1e-3,Math.hypot(dx,dz));float sx=(float)(-dz/l),sz=(float)(dx/l);
        float x0=(float)(at.x-cam.x),y0=(float)(at.y-cam.y),z0=(float)(at.z-cam.z);int argb=(alpha<<24)|(r<<16)|(g<<8)|b;
        int light=LightmapTextureManager.MAX_LIGHT_COORDINATE;
        for(int i=0;i<COLUMNS;i++){
            float a=-width/2+width*i/COLUMNS,e=-width/2+width*(i+1)/COLUMNS;
            float ta=height+(still?0:MirageRules.shimmer(t,delta,i)),te=height+(still?0:MirageRules.shimmer(t,delta,i+1));
            float u0=i/(float)COLUMNS,u1=(i+1)/(float)COLUMNS;
            vert(v,m,x0+sx*a,y0,z0+sz*a,u0,1,argb,light);vert(v,m,x0+sx*e,y0,z0+sz*e,u1,1,argb,light);
            vert(v,m,x0+sx*e,y0+te,z0+sz*e,u1,0,argb,light);vert(v,m,x0+sx*a,y0+ta,z0+sz*a,u0,0,argb,light);
            // and its back: this layer culls, and which face is towards the camera depends on the side it is seen from
            vert(v,m,x0+sx*a,y0+ta,z0+sz*a,u0,0,argb,light);vert(v,m,x0+sx*e,y0+te,z0+sz*e,u1,0,argb,light);
            vert(v,m,x0+sx*e,y0,z0+sz*e,u1,1,argb,light);vert(v,m,x0+sx*a,y0,z0+sz*a,u0,1,argb,light);
        }
    }
    private static void vert(VertexConsumer v,Matrix4f m,float x,float y,float z,float u,float t,int argb,int light){
        v.vertex(m,x,y,z).color(argb).texture(u,t).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(0,1,0);
    }
    private static double sqH(Vec3d a,Vec3d b){double x=a.x-b.x,z=a.z-b.z;return x*x+z*z;}
    private AmbientDesert(){}
}
