package com.aetheria.city;

import com.aetheria.Aetheria;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.MapColor;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * F11 QA, only in disposable QA servers ({@code -Daetheria.isolatedQa=true}): {@code /aetheria citymap <id>} draws a
 * town and the land round it seen from above (map colours, shaded by height like a vanilla map) into
 * {@code qa-citymap/<id>.png} of the run folder, and logs how the town meets its land: the steps in the ground at the
 * edge of the reshaped apron against the same steps in untouched land further out, how much of the town floor is
 * level, and (for the port) how much water lies just outside it.
 */
final class CityMapQa {
    static void init(){
        if(!Boolean.getBoolean("aetheria.isolatedQa"))return;
        CommandRegistrationCallback.EVENT.register((d,reg,env)->d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2))
            .then(literal("citymap").then(argument("id",com.mojang.brigadier.arguments.StringArgumentType.word())
                .executes(c->{var w=c.getSource().getServer().getOverworld();String id=com.mojang.brigadier.arguments.StringArgumentType.getString(c,"id");
                    var r=CityWorldState.get(w).cities.get(id);if(r==null||!r.built())return 0;
                    try{return draw(w,r);}catch(Exception e){Aetheria.LOGGER.error("[CityMapQa] failed id={}",id,e);return 0;}})))));
    }

    static int draw(ServerWorld w,CityRegion r) throws Exception{
        var reach=CityTerrain.reachOf(r);
        // The shaped land reaches this far out of the town floor (town 8 + apron 56; outskirts 52; capital 48).
        int apron=r.id().equals(CapitalCity.ID)?48:CityOutskirts.expanded(r)?52:64;
        int half=r.radius()+apron+48,n=2*half+1;
        int[] ground=new int[n*n];var img=new BufferedImage(n,n,BufferedImage.TYPE_INT_RGB);var m=new BlockPos.Mutable();
        // Heights of an unloaded chunk read as the bottom of the world: load the whole square first (QA servers only).
        for(int cx=(r.x()-half)>>4;cx<=(r.x()+half)>>4;cx++)for(int cz=(r.z()-half)>>4;cz<=(r.z()+half)>>4;cz++)w.getChunk(cx,cz);
        for(int x=-half;x<=half;x++)for(int z=-half;z<=half;z++){
            int wx=r.x()+x,wz=r.z()+z;
            ground[(x+half)*n+(z+half)]=CityTerrain.survey(w,wx,wz).y();
        }
        for(int x=-half;x<=half;x++)for(int z=-half;z<=half;z++){
            int wx=r.x()+x,wz=r.z()+z;int top=w.getTopY(Heightmap.Type.WORLD_SURFACE,wx,wz)-1;m.set(wx,top,wz);
            var st=w.getBlockState(m);var mc=st.getMapColor(w,m);
            int north=z>-half?w.getTopY(Heightmap.Type.WORLD_SURFACE,wx,wz-1)-1:top;
            var b=top>north?MapColor.Brightness.HIGH:top<north?MapColor.Brightness.LOW:MapColor.Brightness.NORMAL;
            if(mc==MapColor.WATER_BLUE){int depth=top-ground[(x+half)*n+(z+half)];b=depth<2?MapColor.Brightness.HIGH:depth<5?MapColor.Brightness.NORMAL:MapColor.Brightness.LOW;}
            int abgr=mc==MapColor.CLEAR?0xFF000000:mc.getRenderColor(b);
            int rgb=((abgr&0xFF)<<16)|(abgr&0xFF00)|((abgr>>16)&0xFF);
            // A thin mark where the shaped land ends, so the edge can be judged by eye.
            double d=reach.at(x,z);if(Math.abs(d-apron)<0.5&&((x+z)&3)==0)rgb=0xFF00FF;
            img.setRGB(x+half,z+half,rgb);
        }
        var dir=Path.of("qa-citymap");Files.createDirectories(dir);ImageIO.write(img,"png",dir.resolve(r.id()+".png").toFile());
        // Steps between neighbouring columns: over the whole reshaped ring (and a little past it), and in untouched land beyond.
        // Columns under the town's builds (walls, towers, houses, crypt entrance) are not ground: their steps are left out.
        var built=CityTerrain.builtOf(w,r);
        var edge=new ArrayList<Integer>();var wild=new ArrayList<Integer>();int floor=0,level=0,water=0,ring=0;
        for(int x=-half;x<half;x++)for(int z=-half;z<half;z++){
            double d=reach.at(x,z);int g=ground[(x+half)*n+(z+half)];
            int wx=r.x()+x,wz=r.z()+z;
            boolean onBuild=built.test(wx,wz)||built.test(wx+1,wz)||built.test(wx,wz+1);
            int step=Math.max(Math.abs(g-ground[(x+1+half)*n+(z+half)]),Math.abs(g-ground[(x+half)*n+(z+1+half)]));
            if(!onBuild){if(d>0&&d<=apron+6)edge.add(step);else if(d>=apron+16)wild.add(step);}
            if(d<=0&&Math.abs(x)<=r.radius()-4&&Math.abs(z)<=r.radius()-4){floor++;if(g==r.y())level++;}
            if(d>0&&d<=apron+40&&!onBuild){ring++;m.set(r.x()+x,g,r.z()+z);if(!w.getFluidState(m).isEmpty())water++;}
        }
        String line=String.format(Locale.ROOT,"[CityMapQa] id=%s center=%d %d %d biome=%s slopeP95=%d slopeMax=%d slopeSteep=%.3f wildP95=%d wildSteep=%.3f levelFloor=%.3f waterRing=%.3f relief=%d",
            r.id(),r.x(),r.y(),r.z(),w.getBiome(new BlockPos(r.x(),r.y(),r.z())).getKey().map(k->k.getValue().toString()).orElse("?"),
            pct(edge,.95),edge.stream().mapToInt(i->i).max().orElse(0),steep(edge),pct(wild,.95),steep(wild),floor==0?0:(double)level/floor,ring==0?0:(double)water/ring,
            Arrays.stream(ground).max().orElse(0)-Arrays.stream(ground).min().orElse(0));
        Aetheria.LOGGER.info(line);
        return 1;
    }
    private static int pct(List<Integer> v,double q){if(v.isEmpty())return 0;var s=new ArrayList<>(v);Collections.sort(s);return s.get(Math.min(s.size()-1,(int)(q*s.size())));}
    /** Share of neighbour steps of three blocks or more (a step the player cannot walk up). */
    private static double steep(List<Integer> v){return v.isEmpty()?0:v.stream().filter(i->i>=3).count()/(double)v.size();}
    private CityMapQa(){}
}
