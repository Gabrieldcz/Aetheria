package com.aetheria.client.model;

import com.google.gson.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.util.Identifier;
import com.aetheria.util.KeyframeMath;
import java.io.*;
import java.util.*;

/** Clipes modelados vindos de recursos, convertidos uma vez em trilhas de float. Recarregar os recursos recria todas as instâncias de modelo. */
final class BossAnimations {
    /** Keyframes como linhas de {time, x, y, z}. */
    private record Track(float[][] rotation,float[][] position){}
    private record Clip(float length,Map<String,Track> bones){}
    private static Map<String,Clip> clips;private static Object resources;
    static void invalidate(){clips=null;resources=null;}
    static void apply(String bone,ModelPart part,String name,float time,boolean loop){
        var manager=MinecraftClient.getInstance().getResourceManager();
        if(clips==null||resources!=manager){
            try(Reader r=manager.getResourceOrThrow(Identifier.of("aetheria","animations/arcane_bosses.json")).getReader()){clips=bake(JsonParser.parseReader(r).getAsJsonObject());resources=manager;}
            catch(IOException e){throw new IllegalStateException(e);}
        }
        var clip=clips.get(name);if(clip==null)return;
        float length=clip.length();float t=loop?Math.floorMod((long)(time*10000),(long)(length*10000))/10000F:Math.clamp(time,0,length);
        var track=clip.bones().get(bone);if(track==null)return;
        // Uma busca de keyframe por trilha, compartilhada pelos seus três eixos.
        if(track.rotation()!=null){var v=track.rotation();int k=bracket(v,t);float[] a=v[k>>16],b=v[k&0xFFFF];float f=KeyframeMath.fraction(t,a[0],b[0]);part.pitch+=lerp(a,b,f,1);part.yaw+=lerp(a,b,f,2);part.roll+=lerp(a,b,f,3);}
        if(track.position()!=null){var v=track.position();int k=bracket(v,t);float[] a=v[k>>16],b=v[k&0xFFFF];float f=KeyframeMath.fraction(t,a[0],b[0]);part.pivotX+=lerp(a,b,f,1);part.pivotY+=lerp(a,b,f,2);part.pivotZ+=lerp(a,b,f,3);}
    }
    private static Map<String,Clip> bake(JsonObject json){
        var out=new HashMap<String,Clip>();
        for(var entry:json.entrySet()){
            var clip=entry.getValue().getAsJsonObject();var bones=new HashMap<String,Track>();
            for(var bone:clip.getAsJsonObject("bones").entrySet()){var b=bone.getValue().getAsJsonObject();bones.put(bone.getKey(),new Track(frames(b.getAsJsonArray("rotation")),frames(b.getAsJsonArray("position"))));}
            out.put(entry.getKey(),new Clip(clip.get("length").getAsFloat(),Map.copyOf(bones)));
        }
        return Map.copyOf(out);
    }
    private static float[][] frames(JsonArray frames){
        if(frames==null)return null;float[][] out=new float[frames.size()][4];
        for(int i=0;i<frames.size();i++){var v=frames.get(i).getAsJsonArray();for(int j=0;j<4;j++)out[i][j]=v.get(j).getAsFloat();}
        return out;
    }
    /** A mesma escolha de keyframe de antes (último frame em ou antes de t, primeiro frame em ou depois de t), empacotada como a<<16|b. */
    private static int bracket(float[][] frames,float t){
        int a=0,b=0;
        for(int i=0;i<frames.length;i++){var v=frames[i];if(v[0]<=t)a=i;if(v[0]>=t){b=i;break;}b=i;}
        return a<<16|b;
    }
    private static float lerp(float[] a,float[] b,float f,int column){return a[column]+(b[column]-a[column])*f;}
}
