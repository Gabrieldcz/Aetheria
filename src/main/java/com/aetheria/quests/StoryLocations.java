package com.aetheria.quests;

import com.aetheria.city.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.Vec3d;
import java.util.*;

/** Âncoras nomeadas resolvem apenas locais persistidos. Nenhuma busca por bioma/estrutura. */
public final class StoryLocations {
    public record Anchor(String dimension,double x,double y,double z){public Vec3d position(){return new Vec3d(x,y,z);}}
    public static Map<String,Anchor> anchors(MinecraftServer s){
        var result=new LinkedHashMap<String,Anchor>();var state=CityWorldState.get(s.getOverworld());
        for(var r:state.cities.values())if(r.built())result.put("aetheria:city_"+r.id(),new Anchor("minecraft:overworld",r.x(),r.y(),r.z()));
        for(var r:state.seals.values())if(r.built())result.put("aetheria:"+r.id(),new Anchor(r.subtitle(),r.x(),r.y(),r.z()));
        var temple=com.aetheria.underworld.OlympusTemple.center(s);
        if(temple!=null)result.put("aetheria:olympus",new Anchor("minecraft:overworld",temple.getX()+.5,temple.getY()+1,temple.getZ()+.5));
        if(com.aetheria.underworld.OlympusSky.ready(s)){var top=com.aetheria.underworld.OlympusSky.SUMMIT;result.put("aetheria:olympus_summit",new Anchor("aetheria:olympus",top.getX()+.5,top.getY()+1,top.getZ()+.5));}
        var hall=com.aetheria.underworld.AsphodelCitadel.center(s);
        if(hall!=null){result.put("aetheria:asphodel",new Anchor("minecraft:the_nether",hall.getX()+.5,hall.getY()+1,hall.getZ()+.5));result.put("npc:persefone",new Anchor("minecraft:the_nether",hall.getX()-9.5,hall.getY()+1,hall.getZ()-12.5));}
        var atlantis=com.aetheria.atlantis.AtlantisSite.known(s);
        if(atlantis!=null)result.put("aetheria:atlantis",new Anchor("minecraft:overworld",atlantis.getX()+.5,atlantis.getY()+1,atlantis.getZ()+.5));
        // The last chapter is fought in the End: the dragon over the main island, then Herobrine on the Sanctuary of the
        // End that rises south of the exit portal (EndDescent starts it at 0,y,24). A fixed place in every world.
        result.put("aetheria:end_sanctuary",new Anchor("minecraft:the_end",.5,64,24.5));
        var vault=com.aetheria.underworld.TartarusPit.center(s);
        if(vault!=null)result.put("aetheria:tartarus",new Anchor("minecraft:the_nether",vault.getX()+.5,vault.getY()+1,vault.getZ()+.5));
        for(String city:List.of("limiar","vidral","forjaluto","mare_vela")){
            var r=state.cities.get(city);if(r==null||!r.built())continue;
            var b=CityBlueprint.load(s.getOverworld(),city);
            for(var npc:b.residents())result.putIfAbsent("npc:"+npc.type(),new Anchor("minecraft:overworld",r.x()+npc.x()+.5,r.y()+1,r.z()+npc.z()+.5));
        }
        return Map.copyOf(result);
    }
    public static Anchor resolve(String target,Map<String,Anchor> anchors){
        var parts=target.split(";");if(parts.length!=5)return null;
        double x=Double.parseDouble(parts[1]),y=Double.parseDouble(parts[2]),z=Double.parseDouble(parts[3]);
        if(parts[0].startsWith("aetheria:seal_")||parts[0].startsWith("aetheria:city_")||parts[0].equals("aetheria:asphodel")||parts[0].equals("aetheria:olympus")||parts[0].equals("aetheria:tartarus")||parts[0].equals("aetheria:atlantis")){
            var base=anchors.get(parts[0]);return base==null?null:new Anchor(base.dimension(),base.x()+x,base.y()+y,base.z()+z);
        }
        return new Anchor(parts[0],x,y,z);
    }
    public static String navigation(Anchor a,String dimension,double x,double z){
        if(a==null)return "Destino em preparação";
        if(!a.dimension().equals(dimension))return "Destino: "+(a.dimension().equals("minecraft:the_end")?"End":a.dimension().equals("minecraft:the_nether")?"Nether":a.dimension().equals("aetheria:olympus")?"Olimpo":"Overworld");
        double dx=a.x()-x,dz=a.z()-z;
        String direction=(dz< -3?"N":dz>3?"S":"")+(dx>3?"L":dx< -3?"O":"");
        return (direction.isEmpty()?"Aqui":direction)+" · "+Math.round(Math.hypot(dx,dz))+" blocos";
    }
    private StoryLocations(){}
}
