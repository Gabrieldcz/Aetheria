package com.aetheria.client.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

import java.util.Map;

/**
 * The sign of each kind of talent node (a reserve, a rhythm, the crown of an apex, the heart of the common path of
 * health...): painted emblems in an atlas of their own (tools/generate_talent_icons.py), in the look of the ability
 * icons, so that the class tree shows one family of pictures. Keyed by {@code CharacterCatalog.Talent.kind()}.
 */
@Environment(EnvType.CLIENT)
public final class TalentIcons {
    public static final Identifier TEXTURE=Identifier.of("aetheria","textures/gui/hud/talents.png");
    private static final Map<String,HudAtlas.Sprite> ICONS=HudAtlas.table("/assets/aetheria/hud/talents.txt");
    private static final HudBatch BATCH=new HudBatch(TEXTURE);
    private static final HudAtlas.Sprite EMPTY=HudAtlas.get("icon_empty");

    public static boolean has(String kind){return ICONS.containsKey(kind);}
    /** The sign of this kind fitted to a square of {@code size} pixels whose top left is (x, y), as AbilityIcons.draw. */
    public static void draw(DrawContext c,String kind,float x,float y,float size){
        var icon=ICONS.get(kind);
        if(icon==null){var b=HudBatch.shared();b.begin(c);b.draw(EMPTY,x+size/2,y+size/2,size/12F,0xFFB0B8C4);b.finish();return;}
        BATCH.begin(c);BATCH.draw(icon,x+size/2,y+size/2,size/18F,0xFFFFFFFF);BATCH.flush();
    }
    private TalentIcons(){}
}
