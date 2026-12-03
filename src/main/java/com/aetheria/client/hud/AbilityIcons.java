package com.aetheria.client.hud;

import com.aetheria.character.CharacterCatalog;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

import java.util.Map;

/**
 * The picture of each ability: one painted emblem per ability id, in an atlas of its own
 * (tools/generate_ability_icons.py). Drawn in the sockets of the HUD and wherever a screen lists abilities.
 */
@Environment(EnvType.CLIENT)
public final class AbilityIcons {
    public static final Identifier TEXTURE=Identifier.of("aetheria","textures/gui/hud/abilities.png");
    private static final Map<String,HudAtlas.Sprite> ICONS=HudAtlas.table("/assets/aetheria/hud/abilities.txt");
    private static final HudBatch BATCH=new HudBatch(TEXTURE);
    private static final HudAtlas.Sprite EMPTY=HudAtlas.get("icon_empty");

    public static boolean has(String id){return ICONS.containsKey(id);}
    /** Starts a run of icons; {@link #add} each, then {@link #end}. */
    public static void begin(DrawContext c){BATCH.begin(c);}
    /** The ability's emblem centred on (x, y); at scale 1 it is painted for a socket of 24 units. */
    public static void add(CharacterCatalog.Ability a,float x,float y,float scale,int argb){
        var icon=ICONS.get(a.id());if(icon!=null)BATCH.draw(icon,x,y,scale,argb);
    }
    public static void end(){BATCH.flush();}
    /** One icon on its own, fitted to a square of {@code size} pixels whose top left is (x, y). */
    public static void draw(DrawContext c,CharacterCatalog.Ability a,float x,float y,float size){
        if(!has(a.id())){var b=HudBatch.shared();b.begin(c);b.draw(EMPTY,x+size/2,y+size/2,size/12F,0xFFB0B8C4);b.finish();return;}
        begin(c);add(a,x+size/2,y+size/2,size/18F,0xFFFFFFFF);end();
    }
    private AbilityIcons(){}
}
