package com.aetheria.client.model;

import com.aetheria.expansion.RealmBossEntity;
import com.aetheria.util.BossEncounterRules;
import com.aetheria.util.RealmBossClips;
import net.minecraft.client.model.ModelPart;
import net.minecraft.util.math.MathHelper;
import java.util.Map;
import static com.aetheria.client.model.UnderworldAnimations.blow;
import static com.aetheria.client.model.UnderworldAnimations.hump;
import static com.aetheria.client.model.UnderworldAnimations.ramp;

/**
 * The Sentinela do Eclipse's wave, seekers and combo, laid over her idle clip. The three used to share one authored
 * lunge, so a player could not tell them apart. Each contact falls on the tick the server deals the blow
 * ({@link RealmBossClips#blows}). On her rig "right" is the sword arm, at +x.
 */
final class SentinelAnimations {
    static boolean handles(int attack){return attack==BossEncounterRules.WAVE||attack==BossEncounterRules.SEEKER||attack==BossEncounterRules.COMBO;}

    static void pose(Map<String,ModelPart> p,RealmBossEntity boss,float delta){
        int attack=boss.attack(),phase=Math.min(3,BossEncounterRules.phase(boss.getHealth(),boss.getMaxHealth()));
        float t=boss.animationSeconds(delta)*20,w=BossEncounterRules.windup(attack,phase),end=w+RealmBossClips.tail(attack,phase);
        float a=ramp(t,0,w-4),k=ramp(t,0,6)*(1-ramp(t,end-10,end));
        switch(attack){
            case BossEncounterRules.WAVE->{ // Gathers low with the arms crossed, then flings them wide, the blade upright.
                float open=blow(t,w,4),in=a*(1-open);
                add(p,"rightarm",k*-1.2F*in,k*-1.4F*open,k*(.7F*in-1.35F*open));
                add(p,"leftarm",k*-1.2F*in,0,k*(-.7F*in+1.35F*open));
                add(p,"body",k*(.4F*in-.15F*open),0,0);add(p,"head",k*(.3F*in-.25F*open),0,0);
                lift(p,k*(4*in-3*open));legs(p,k*(.5F*in-.1F*open));
            }
            case BossEncounterRules.SEEKER->{ // The free hand calls the bolts down from the sky and throws them.
                float thrown=blow(t,w,4),up=a*(1-thrown);
                add(p,"leftarm",k*(-2.9F*up-1.5F*thrown),0,k*.15F*up);
                add(p,"rightarm",k*(.35F*a),0,k*-.35F*a);
                add(p,"body",k*(-.15F*up+.2F*thrown),k*(.35F*up-.35F*thrown),0);add(p,"head",k*-.35F*up,0,0);
            }
            default->{ // Combo: one cut per arc, the body turning from side to side; the blade is raised again in between.
                int[] blows=RealmBossClips.blows(attack,phase);int i=0;
                for(int n=0;n<blows.length;n++)if(t>=w+blows[n]-7)i=n;
                float hit=w+blows[i],cut=blow(t,hit,4),next=i+1<blows.length?ramp(t,hit+3,w+blows[i+1]-7):0;
                float down=cut*(1-next),raised=(i==0?a:1)*(1-down),side=i%2==0?1:-1,from=-side,to=side;
                float turn=MathHelper.lerp(cut,from,to);
                add(p,"rightarm",k*(-2.6F*raised-.5F*down),k*.35F*turn,k*-.2F*raised);
                add(p,"leftarm",k*.5F*down,0,k*.4F);
                add(p,"body",k*(.3F*down-.1F*raised),k*.6F*turn*(i==0?a:1),0);add(p,"head",0,k*-.4F*turn*(i==0?a:1),0);
                lift(p,k*2*hump(t,hit-4,10));legs(p,k*.3F*down);
            }
        }
    }
    private static void legs(Map<String,ModelPart> p,float pitch){add(p,"rightleg",pitch,0,0);add(p,"leftleg",pitch*.6F,0,0);}
    private static void lift(Map<String,ModelPart> p,float y){var b=p.get("body");if(b!=null)b.pivotY+=y;}
    private static void add(Map<String,ModelPart> p,String name,float pitch,float yaw,float roll){var part=p.get(name);if(part!=null){part.pitch+=pitch;part.yaw+=yaw;part.roll+=roll;}}
    private SentinelAnimations(){}
}
