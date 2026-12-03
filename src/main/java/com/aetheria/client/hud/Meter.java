package com.aetheria.client.hud;

/**
 * One measure of the HUD as it is shown: a loss snaps the filling down, leaves a pale ghost of the lost part that
 * holds for a beat and then drains, and flashes; a gain eases in. All in fractions of the maximum.
 */
public final class Meter {
    public static final float HOLD=.45F,POP_LIFE=.9F;
    public float shown,ghost,target,hold,flash,popAge=POP_LIFE,calm;
    public double popAmount;
    private double last,lastMax;private boolean ready;
    /** @return true when this update saw a real loss (a hit, not a trickle) */
    public boolean update(double value,double max,float dt,boolean motion){
        float t=max<=0?0:(float)Math.clamp(value/max,0,1);
        popAge+=dt;flash=Math.max(0,flash-dt*4);calm+=dt;
        if(!ready||max!=lastMax||!motion){shown=ghost=target=t;hold=flash=0;last=value;lastMax=max;ready=true;return false;}
        double lost=last-value;last=value;boolean hit=false;
        if(Math.abs(t-target)>1e-4F)calm=0;
        if(t<target-1e-4F){
            float before=Math.max(shown,t);
            ghost=Math.max(ghost,before);hold=HOLD;flash=1;shown=Math.min(shown,t);
            // Steady drains (sprinting, regeneration jitter) never count as a hit; quick follow-ups add to the last one.
            if(lost>0&&(popAge<.35F||lost>=Math.max(1,max*.04))){popAmount=popAge<.35F?popAmount+lost:lost;popAge=0;hit=true;}
        }else shown=Math.abs(t-shown)<.002F?t:shown+(t-shown)*(1-(float)Math.exp(-8*dt));
        target=t;
        if(hold>0)hold-=dt;
        else ghost=Math.max(shown,ghost-(ghost-shown)*(1-(float)Math.exp(-5*dt))-.08F*dt);
        return hit;
    }
    /** How far the ghost has cooled, 0 while it is held to 1 when it is about to go. */
    public float cooled(){return Math.clamp(1-hold/HOLD,0,1);}
    public void reset(){ready=false;popAge=POP_LIFE;flash=0;hold=0;}
}
