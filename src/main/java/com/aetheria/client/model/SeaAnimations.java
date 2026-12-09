package com.aetheria.client.model;
import com.google.gson.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.util.Identifier;
import java.io.*;
import java.util.*;

/** Poses modeladas no Tabula, interpoladas casando nomes de ossos e pelos caminhos angulares mais curtos. */
public final class SeaAnimations {
    /** Por clipe, por frame, por osso: {pitch, yaw, roll, pivotX, pivotY, pivotZ}. */
    private static Map<String,List<Map<String,float[]>>> poses;
    public static void invalidate(){poses=null;}
    public static void apply(String bone,ModelPart p,String clip,float seconds){apply(bone,p,clip,seconds,true);}
    /** {@code pivots} false keeps the rig's own joints and takes only the turns: the Tide Serpent wears the Leviathan's
     *  clips on a body imported at 4/7 of its size, and the Leviathan's joints pulled its segments apart. */
    public static void apply(String bone,ModelPart p,String clip,float seconds,boolean pivots){
        if(poses==null)try(var r=MinecraftClient.getInstance().getResourceManager().getResourceOrThrow(Identifier.of("aetheria","geometry/sea_poses.json")).getReader()){poses=bake(JsonParser.parseReader(r).getAsJsonObject());}catch(IOException e){throw new IllegalStateException(e);}
        var frames=poses.get(clip);boolean loop=clip.equals("Swim");float frame=loop?seconds*5:Math.min(seconds*3,frames.size()-1);
        int a=loop?Math.floorMod((int)frame,frames.size()):Math.min((int)frame,frames.size()-1),b=loop?(a+1)%frames.size():Math.min(a+1,frames.size()-1);float t=frame-(int)frame;
        var one=frames.get(a).get(bone);var two=frames.get(b).get(bone);if(one==null||two==null)return;
        p.pitch=turn(one[0],two[0],t);p.yaw=turn(one[1],two[1],t);p.roll=turn(one[2],two[2],t);
        if(!pivots)return;
        p.pivotX=one[3]+(two[3]-one[3])*t;p.pivotY=one[4]+(two[4]-one[4])*t;p.pivotZ=one[5]+(two[5]-one[5])*t;
    }
    private static float turn(float x,float y,float t){return x+(float)Math.atan2(Math.sin(y-x),Math.cos(y-x))*t;}
    private static Map<String,List<Map<String,float[]>>> bake(JsonObject json){
        var out=new HashMap<String,List<Map<String,float[]>>>();
        for(var clip:json.entrySet()){
            var frames=new ArrayList<Map<String,float[]>>();
            for(var element:clip.getValue().getAsJsonArray()){
                var bones=new HashMap<String,float[]>();
                for(var bone:element.getAsJsonObject().entrySet()){
                    var o=bone.getValue().getAsJsonObject();var r=o.getAsJsonArray("rotation");var v=o.getAsJsonArray("pivot");
                    bones.put(bone.getKey(),new float[]{r.get(0).getAsFloat(),r.get(1).getAsFloat(),r.get(2).getAsFloat(),v.get(0).getAsFloat(),v.get(1).getAsFloat(),v.get(2).getAsFloat()});
                }
                frames.add(Map.copyOf(bones));
            }
            out.put(clip.getKey(),List.copyOf(frames));
        }
        return Map.copyOf(out);
    }
    private SeaAnimations(){}
}
