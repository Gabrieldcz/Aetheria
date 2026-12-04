package com.aetheria.client;

import net.minecraft.util.Identifier;
import java.util.HashMap;
import java.util.Map;

/** Texture ids that renderers would otherwise rebuild from strings on every frame. */
public final class TextureCache {
    private static final Map<String,Identifier> IDS=new HashMap<>();
    /** aetheria:textures/entity/{path}.png, built once per distinct path. Render thread only. */
    public static Identifier entity(String path){
        var id=IDS.get(path);
        if(id==null){id=Identifier.of("aetheria","textures/entity/"+path+".png");IDS.put(path,id);}
        return id;
    }
    private TextureCache(){}
}
