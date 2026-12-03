package com.aetheria.util;

/**
 * The timing of a creature's blow, shared by every rig that draws one. A blow gathers (anticipation), is thrown in a
 * few fast ticks, is at full stretch on the tick the server lands the damage, holds there and recovers:
 *
 * <pre>
 *   0 ............ windup-throw .... windup .... windup+HOLD ............ duration
 *   gather 0 -> 1        gather 1 -> 0        hit 1                hit 1 -> 0
 *                        hit    0 -> 1
 * </pre>
 *
 * {@link #gather} and {@link #hit} are the weights of the anticipation pose and of the contact pose; a rig adds
 * {@code gather*anticipation + hit*contact} to each bone, so the limb goes straight from one to the other while the
 * blow is thrown. Mutable and reused: the render thread fills one per frame.
 */
public final class StrikeBeat {
    /** Ticks the contact pose is held: the server may land a lunging blow up to this long after its due tick. */
    public static final float HOLD=3;
    /** Weight of the anticipation pose and of the contact pose, 0 to 1. */
    public float gather,hit;
    /** How wide jaws and claws are parted: open through the anticipation, snapping shut as the blow arrives. */
    public float open;
    /** 0, up to 1 in the middle of the throw and back to 0: the small hop of a body that swipes. */
    public float arc;
    /** Turns of the whole body for a blow that spins: a little way back while it gathers, one whole turn by the contact. */
    public float turn;
    private float t,windup,duration;

    /** Ticks the blow itself takes, at the end of the windup: two for the quick, four for the heavy. */
    public static float throwTicks(float windup){return Math.clamp(windup*.28F,2,4);}
    private static float sq(float x){return x*x;}

    /** {@code t} ticks into a swing whose damage falls at {@code windup} and that is over at {@code duration}. */
    public void strike(float t,float windup,float duration){
        this.t=t;this.windup=windup;this.duration=duration;
        float thrown=throwTicks(windup),start=windup-thrown;
        if(t<start){
            float u=start<=0?1:Math.max(0,t)/start,e=1-(1-u)*(1-u)*(1-u);
            gather=e;hit=0;open=e;arc=0;turn=-.06F*e;
        }else if(t<windup){
            float u=(t-start)/thrown,e=u*u;
            gather=1-e;hit=e;open=u<.6F?1:1-sq((u-.6F)/.4F);arc=(float)Math.sin(Math.PI*u);turn=-.06F*(1-e)+e;
        }else if(t<windup+HOLD){
            gather=0;hit=1;open=0;arc=0;turn=1;
        }else{
            float v=Math.clamp((t-windup-HOLD)/Math.max(1,duration-windup-HOLD),0,1),e=v*v*(3-2*v);
            gather=0;hit=1-e;open=0;arc=0;turn=1;
        }
    }
    /** A body leap: gathered on the haunches for {@code crouch} ticks, stretched out in the air, then down again. */
    public void pounce(float t,float crouch){
        this.t=t;this.windup=crouch;this.duration=crouch+18;arc=0;turn=0;
        if(t<crouch){float u=Math.max(0,t)/crouch,e=1-(1-u)*(1-u);gather=e;hit=0;open=0;return;}
        float up=Math.clamp((t-crouch)/3F,0,1),down=Math.clamp((t-crouch-9)/5F,0,1);
        gather=1-up;hit=up*(1-down*down*(3-2*down));open=hit;
    }
    /**
     * The time in an authored clip {@code ticks} long, whose own contact frame is at {@code contact}, for the tick of
     * the swing last given to {@link #strike}: the clip's contact frame falls on the damage tick whatever their lengths.
     */
    public float warp(float contact,float ticks){
        if(t<=windup)return windup<=0?contact:Math.max(0,t)/windup*contact;
        return Math.min(ticks,contact+(t-windup)/Math.max(1,duration-windup)*(ticks-contact));
    }
}
