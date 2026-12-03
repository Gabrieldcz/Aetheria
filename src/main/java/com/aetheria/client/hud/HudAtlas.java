package com.aetheria.client.hud;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * The table of the HUD atlas painted by tools/generate_hud_textures.py: where every piece lies in the picture and
 * where it sits from its own origin. Sizes and offsets are in GUI units (the atlas holds {@link #density} texels to
 * the unit). Pure Java, so that the tests can read the same table the game does.
 */
public final class HudAtlas {
    /** One piece: its corner in the atlas (0..1), its size in units and where its top left sits from its origin. */
    public record Sprite(String name,float u0,float v0,float u1,float v1,float w,float h,float ox,float oy){}
    public static final String TABLE="/assets/aetheria/hud/atlas.txt";
    private static int density=4,frames=1;
    private static final Map<String,Sprite> SPRITES=table(TABLE);
    static{if(SPRITES.isEmpty())throw new IllegalStateException("missing "+TABLE+" (run tools/generate_hud_textures.py)");}
    /**
     * Reads a table of pieces from the classpath: "density N", "size W H", then one "name x y w h ox oy" a line
     * (x y w h in texels, the offset in units). A table that is not there reads as empty.
     */
    public static Map<String,Sprite> table(String path){
        var out=new HashMap<String,Sprite>();
        try(var in=HudAtlas.class.getResourceAsStream(path)){
            if(in==null)return out;
            var reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8));
            float width=1,height=1;int per=4;
            for(String line;(line=reader.readLine())!=null;){
                String[] p=line.trim().split(" ");
                if(line.startsWith("#")||p.length<2)continue;
                switch(p[0]){
                    case "density"->{per=Integer.parseInt(p[1]);if(path.equals(TABLE))density=per;}
                    case "frames"->{if(path.equals(TABLE))frames=Integer.parseInt(p[1]);}
                    case "size"->{width=Float.parseFloat(p[1]);height=Float.parseFloat(p[2]);}
                    default->{
                        float x=Float.parseFloat(p[1]),y=Float.parseFloat(p[2]),w=Float.parseFloat(p[3]),h=Float.parseFloat(p[4]);
                        out.put(p[0],new Sprite(p[0],x/width,y/height,(x+w)/width,(y+h)/height,w/per,h/per,Float.parseFloat(p[5]),Float.parseFloat(p[6])));
                    }
                }
            }
        }catch(java.io.IOException error){throw new IllegalStateException("unreadable "+path,error);}
        return out;
    }
    /** The piece of that name; a name the atlas does not hold is a mistake in the code or a stale atlas, and says so. */
    public static Sprite get(String name){
        var s=SPRITES.get(name);if(s==null)throw new IllegalStateException("the HUD atlas has no piece named "+name+" (run tools/generate_hud_textures.py)");return s;
    }
    public static boolean has(String name){return SPRITES.containsKey(name);}
    public static int frames(){return frames;}
    public static int density(){return density;}
    public static java.util.Set<String> names(){return java.util.Collections.unmodifiableSet(SPRITES.keySet());}
    /** The frames of a looping piece ("liquid_health" gives liquid_health_0 ...). */
    public static Sprite[] loop(String name){var out=new Sprite[frames];for(int i=0;i<frames;i++)out[i]=get(name+"_"+i);return out;}
    private HudAtlas(){}
}
