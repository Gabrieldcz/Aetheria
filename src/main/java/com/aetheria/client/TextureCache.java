package com.aetheria.client;

import net.minecraft.util.Identifier;
import java.util.HashMap;
import java.util.Map;

/** Ids de textura que os renderers, de outro modo, remontariam a partir de strings a cada frame. */
public final class TextureCache {
    private static final Map<String,Identifier> IDS=new HashMap<>();
    /** aetheria:textures/entity/{path}.png, montado uma vez por caminho distinto. Só na thread de renderização. */
    public static Identifier entity(String path){
        var id=IDS.get(path);
        if(id==null){id=Identifier.of("aetheria","textures/entity/"+path+".png");IDS.put(path,id);}
        return id;
    }
    private TextureCache(){}
}
