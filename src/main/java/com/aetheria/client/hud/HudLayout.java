package com.aetheria.client.hud;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the pieces of the HUD go, for each layout, on a screen of any size: pure arithmetic in GUI units, shared by
 * the drawing code and by the tests that check nothing overlaps or leaves the screen.
 *
 * <ul>
 * <li>{@link #BRASAO} (the default): a crest over the hotbar. The orb of life in the middle, the wing of mana on its
 *     left and of vigor on its right, two abilities on each side, hunger and armour beneath them.</li>
 * <li>{@link #CANTOS}: the orb and two long vessels in the top left corner, the abilities in a row over the hotbar.</li>
 * <li>{@link #MINIMO}: four thin lines over the hotbar and small ability sockets.</li>
 * </ul>
 */
public final class HudLayout {
    public static final int BRASAO=0,CANTOS=1,MINIMO=2,PRESETS=3;
    public static final String[] NAMES={"brasao","cantos","minimo"};
    /** Offsets of the four ability sockets from the middle of the screen, per layout, in units of the plan's scale. */
    private static final float[][] SLOT_X={{-71,-45,45,71},{-39,-13,13,39},{-30,-10,10,30}};
    public static final float[] SLOT_SCALE={1,1,.72F},CHIP_X={91,60,48};
    public record Rect(String name,float x0,float y0,float x1,float y1){
        public boolean overlaps(Rect o){return x0<o.x1&&o.x0<x1&&y0<o.y1&&o.y0<y1;}
        public boolean inside(float w,float h){return x0>=0&&y0>=0&&x1<=w&&y1<=h;}
    }
    /**
     * @param scale    the scale everything is drawn at (the player's choice, held back on a small screen)
     * @param base     the line the bottom group stands on: just over the experience number, or over the hotbar when the game shows none
     * @param orbX     centre of the orb of life (Mínimo has none: the middle of its lines)
     * @param skillY   centre line of the ability sockets
     * @param stackTop the top of everything standing over the hotbar: the game's item name and messages go above it
     * @param cornerBottom the bottom of what sits in the top left corner (0 when nothing does)
     * @param corner   the scale of that corner group
     */
    public record Plan(int preset,int width,int height,float scale,float base,float orbX,float orbY,float skillY,float stackTop,float cornerBottom,float corner){
        public float centre(){return width/2F;}
        public float slotX(int i){return centre()+SLOT_X[preset][i]*scale;}
        public float slotScale(){return SLOT_SCALE[preset]*scale;}
        public float chipX(int side){return centre()+side*CHIP_X[preset]*scale;}
    }
    public static int preset(String name){for(int i=0;i<PRESETS;i++)if(NAMES[i].equals(name))return i;return BRASAO;}

    public static Plan plan(int preset,int width,int height,float wanted,boolean experienceBar){
        float base=height-(experienceBar?39:26),cx=width/2F;
        // Room between the crosshair and the bottom group for the two lines of text the game puts there.
        float room=base-height/2F-34;
        switch(preset){
            case CANTOS->{
                float corner=Math.max(.5F,Math.min(wanted,(width-12)/176F)),s=Math.max(.5F,Math.min(wanted,Math.min((width-8)/134F,room/33F)));
                // the corner group is drawn at its own scale, the row over the hotbar at `s`; the plan carries the row's
                return new Plan(preset,width,height,s,base,6+26*corner,6+26*corner,base-15*s,base-33*s,6+(26+31)*corner,corner);
            }
            case MINIMO->{
                float s=Math.max(.5F,Math.min(wanted,Math.min((width-8)/212F,room/38F)));
                return new Plan(preset,width,height,s,base,cx,base-4*s,base-23*s,base-38*s,0,s);
            }
            default->{
                float s=Math.max(.5F,Math.min(wanted,Math.min((width-8)/198F,room/60F)));
                return new Plan(BRASAO,width,height,s,base,cx,base-27*s,base-27*s,base-60*s,0,s);
            }
        }
    }
    /** How far up the game's item name (drawn at {@code vanillaY}) must move to clear the bottom group. */
    // ---- the row of states and effects in the top right corner (client/hud/EffectRow)
    public static final int EFFECT_PITCH=29,EFFECT_ROW=38,EFFECT_TOP=18,EFFECT_RIGHT=18;
    /** Emblems that fit side by side without reaching past the middle of the screen. */
    public static int effectColumns(int width){return Math.max(2,(width/2-EFFECT_RIGHT)/EFFECT_PITCH);}
    public static float effectX(int cell,int width,int columns){return width-EFFECT_RIGHT-(cell%columns)*EFFECT_PITCH;}
    public static float effectY(int cell,int columns){return EFFECT_TOP+(cell/columns)*EFFECT_ROW;}
    /** Where the row ends (0 with nothing in it): the emblems, the time written under them and a little air. */
    public static int effectBottom(int count,int width){return count<=0?0:((count-1)/effectColumns(width)+1)*EFFECT_ROW+4;}
    public static float lift(Plan p,float vanillaY,int row){return Math.max(0,vanillaY-(p.stackTop()-12*(row+1)));}

    /** How far from the middle of the screen the bottom group reaches, to each side. */
    public static float halfWidth(Plan p){float half=91;for(var z:zones(p))if(z.y0()>p.height()/2F)half=Math.max(half,Math.max(z.x1()-p.centre(),p.centre()-z.x0()));return half;}
    /** Everything the layout draws, as boxes, for the tests: sockets, chips, orb, wings, measures. */
    public static List<Rect> zones(Plan p){
        var out=new ArrayList<Rect>();float s=p.scale(),ss=p.slotScale(),cx=p.centre();
        for(int i=0;i<4;i++)out.add(box("slot"+i,p.slotX(i),p.skillY(),12*ss,12*ss));
        for(int side=-1;side<=1;side+=2)out.add(box(side<0?"set":"dodge",p.chipX(side),p.skillY(),5.5F*ss,12*ss));
        switch(p.preset()){
            case BRASAO->{
                out.add(box("crest",p.orbX(),p.orbY(),28*s,28*s));
                out.add(box("hunger",cx-57*s,p.base()-6.5F*s,27*s,5*s));
                out.add(box("armor",cx+57*s,p.base()-6.5F*s,27*s,5*s));
            }
            case CANTOS->{
                float c=p.corner();
                // the vessels start where the ring ends (their tails are tucked under it)
                out.add(box("orb",p.orbX(),p.orbY(),19.5F*c,19.5F*c));
                out.add(new Rect("level",p.orbX()-11*c,p.orbY()+19.5F*c,p.orbX()+11*c,p.orbY()+27.5F*c));
                out.add(new Rect("vessels",p.orbX()+19.5F*c,p.orbY()-22*c,p.orbX()+120*c,p.orbY()+12*c));
                out.add(new Rect("measures",p.orbX()+24*c,p.orbY()+18*c,p.orbX()+140*c,p.orbY()+28*c));
            }
            default->{
                out.add(new Rect("lines",cx-104*s,p.base()-12*s,cx+104*s,p.base()));
            }
        }
        return out;
    }
    private static Rect box(String name,float x,float y,float hw,float hh){return new Rect(name,x-hw,y-hh,x+hw,y+hh);}
    private HudLayout(){}
}
