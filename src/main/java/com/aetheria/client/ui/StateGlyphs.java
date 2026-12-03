package com.aetheria.client.ui;

import com.aetheria.client.hud.HudAtlas;
import com.aetheria.client.hud.HudBatch;
import com.aetheria.util.ComboRules;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;

/**
 * The emblem of each elemental state, so the states on an enemy are told apart by shape and not by colour alone:
 * flame, snowflake, bolt, broken ring, stars, drop, cracked stone, wind. Painted into the HUD atlas
 * (tools/generate_hud_textures.py: states) and drawn under a locked target, in the ability pages and on the runes
 * above heads.
 */
@Environment(EnvType.CLIENT)
public final class StateGlyphs {
    private static final HudAtlas.Sprite[] SPRITES=new HudAtlas.Sprite[ComboRules.State.values().length];
    private static final HudAtlas.Sprite BACK=HudAtlas.get("state_back");
    private static String piece(ComboRules.State state){return "state_"+state.name().toLowerCase(java.util.Locale.ROOT);}
    /** Whether the atlas holds an emblem for the state (a state added later shows as a plain rune until it is painted). */
    public static boolean known(ComboRules.State state){return HudAtlas.has(piece(state));}
    public static HudAtlas.Sprite sprite(ComboRules.State state){
        var s=SPRITES[state.ordinal()];
        if(s==null)SPRITES[state.ordinal()]=s=HudAtlas.get(piece(state));
        return s;
    }
    /** The emblem on its dark ground, centred on (x, y), about 11 pixels across at scale 1. */
    public static void emblem(DrawContext g,float x,float y,float scale,ComboRules.State state){
        var b=HudBatch.shared();b.begin(g);
        b.draw(BACK,x,y,scale,0xFF000000|state.color);b.draw(sprite(state),x,y,.72F*scale,0xFFFFFFFF);b.finish();
    }
    private StateGlyphs(){}
}
