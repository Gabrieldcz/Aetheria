package com.aetheria.city;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import java.util.List;

/**
 * Where the cities will stand before they are built: each one sits at a fixed offset from the world spawn, moved a few
 * steps away from water (CityGenerator.site, CapitalCity.site). Worldgen asks this so that the Forgotten Crypt never
 * starts under a town (CityCryptExclusionMixin). Pure geometry, tested in CitySitesTest.
 */
public final class CitySites {
    /** A candidate line: the first site and the step taken (up to three times) when it is wet. */
    record Line(int x,int z,int stepX,int stepZ,int steps,int clear){}
    /**
     * Limiar, Vidral, Forjaluto, Maré-Vela (offset, water step; outskirts radius 104), then Valcoroa's six candidates
     * (radius 112). `clear` adds the crypt's own reach (max_distance_from_center 100) to the town's radius.
     */
    static final List<Line> LINES=List.of(
        new Line(224,0,16,0,3,104+110),new Line(0,-736,0,-32,3,104+110),new Line(-832,0,-32,0,3,104+110),new Line(0,960,0,32,3,104+110),
        new Line(-480,0,0,0,0,112+110),new Line(-480,176,0,0,0,112+110),new Line(-480,-176,0,0,0,112+110),
        new Line(-656,176,0,0,0,112+110),new Line(-656,-176,0,0,0,112+110),new Line(-656,0,0,0,0,112+110));
    private static volatile MinecraftServer server;
    public static void init(){
        ServerLifecycleEvents.SERVER_STARTING.register(s->server=s);
        ServerLifecycleEvents.SERVER_STOPPED.register(s->server=null);
    }
    public static boolean active(){var s=server;return s!=null&&s.getOverworld()!=null;}
    /** True when a block column (x, z) of the overworld is kept for a city. */
    public static boolean reserved(int x,int z){
        var s=server;if(s==null)return false;var w=s.getOverworld();if(w==null)return false;
        var spawn=w.getLevelProperties().getSpawnPos();
        return reserved(x-spawn.getX(),z-spawn.getZ(),LINES);
    }
    static boolean reserved(int dx,int dz,List<Line> lines){
        for(var l:lines)for(int k=0;k<=l.steps();k++){
            long ox=dx-(l.x()+(long)k*l.stepX()),oz=dz-(l.z()+(long)k*l.stepZ());
            if(Math.abs(ox)<=l.clear()&&Math.abs(oz)<=l.clear())return true;
        }
        return false;
    }
    /** Deterministic planned surface coordinates for a named city before it is built. */
    public static net.minecraft.util.math.BlockPos plannedPos(net.minecraft.server.world.ServerWorld w, String cityId) {
        if (w == null || cityId == null) return null;
        int idx = switch (cityId) {
            case "limiar" -> 0;
            case "vidral" -> 1;
            case "forjaluto" -> 2;
            case "mare_vela" -> 3;
            case "valcoroa" -> 4;
            default -> -1;
        };
        if (idx < 0 || idx >= LINES.size()) return null;
        var spawn = w.getLevelProperties().getSpawnPos();
        var line = LINES.get(idx);
        return new net.minecraft.util.math.BlockPos(spawn.getX() + line.x(), w.getSeaLevel() + 4, spawn.getZ() + line.z());
    }

    private CitySites(){}
}
