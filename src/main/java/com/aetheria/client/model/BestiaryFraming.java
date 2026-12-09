package com.aetheria.client.model;
import com.google.gson.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import java.util.*;
/** Enquadra toda a geometria modelada, incluindo asas/caudas, e não a altura de colisão. */
public final class BestiaryFraming {
    public record Frame(float pixels,float offsetX,float offsetY){}
    private record Key(String id,float scale,float height,boolean fit,float angle,float pitch){}
    private static final Map<Key,Frame> CACHE=new HashMap<>();
    /** Screen pixels a block at most, and the room left around the bounds for what the pose swings out of them. */
    static final float MAX_PIXELS=180F,MARGIN=1.25F;
    public static void invalidate(){CACHE.clear();}
    public static Frame get(String id,float scale,float height,boolean fit){return get(id,scale,height,fit,.95F,.12F);}
    public static Frame get(String id,float scale,float height,boolean fit,float angle){return get(id,scale,height,fit,angle,.12F);}
    public static Frame get(String id,float scale,float height,boolean fit,float angle,float pitch){return CACHE.computeIfAbsent(new Key(id,scale,height,fit,angle,pitch),k->{
        try(var reader=MinecraftClient.getInstance().getResourceManager().getResourceOrThrow(Identifier.of("aetheria","geometry/"+id+".json")).getReader()){
            var d=JsonParser.parseReader(reader).getAsJsonObject();var b=d.getAsJsonArray(d.has("animationBounds")?"animationBounds":"bounds");
            float s=fit?height*d.get("unitHeightScale").getAsFloat():scale;
            float minX=b.get(0).getAsFloat(),minY=b.get(1).getAsFloat(),minZ=b.get(2).getAsFloat(),maxX=b.get(3).getAsFloat(),maxY=b.get(4).getAsFloat(),maxZ=b.get(5).getAsFloat();
            float lowX=Float.POSITIVE_INFINITY,highX=Float.NEGATIVE_INFINITY,lowY=Float.POSITIVE_INFINITY,highY=Float.NEGATIVE_INFINITY;
            for(float x:new float[]{minX,maxX})for(float y:new float[]{minY,maxY})for(float z:new float[]{minZ,maxZ}){
                float yawX=(float)(Math.cos(angle)*x-Math.sin(angle)*z);
                float yawZ=(float)(Math.sin(angle)*x+Math.cos(angle)*z);
                float screenY=(float)(Math.cos(pitch)*y-Math.sin(pitch)*yawZ);
                lowX=Math.min(lowX,yawX);highX=Math.max(highX,yawX);lowY=Math.min(lowY,screenY);highY=Math.max(highY,screenY);
            }
            float unit=s/16F,width=(highX-lowX)*unit,h=(highY-lowY)*unit;
            // Give the 3D preview more of its reserved panel without clipping wide wings, tails or a stride; a body
            // smaller than a cat is not blown up to fill it (a fly became one huge block), it stays small and whole.
            float pixels=Math.min(MAX_PIXELS,Math.min(310/(width*MARGIN),135/(h*MARGIN)));
            float cx=(lowX+highX)*.5F*unit,cy=(lowY+highY)*.5F*unit;
            cy=1.501F*s-cy;
            return new Frame(pixels,-cx,cy);
        }catch(java.io.IOException e){throw new IllegalStateException("Unable to frame "+id,e);}
    });}
    private BestiaryFraming(){}
}
