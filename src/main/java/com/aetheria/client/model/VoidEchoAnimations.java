package com.aetheria.client.model;
import com.aetheria.expansion.RealmBossEntity;
import com.aetheria.util.BossEncounterRules;
import net.minecraft.client.model.ModelPart;
import net.minecraft.util.math.MathHelper;
import java.util.Map;

/**
 * Movimento procedural para o construto original Eco do Vazio (tools/generate_void_echo_model.py): ele flutua, seus halos
 * giram em sentidos opostos, seis fragmentos orbitam e se abrem enquanto um padrão carrega, e explodem para fora na liberação; a espinha balança.
 */
final class VoidEchoAnimations {
    static void pose(Map<String,ModelPart> parts,RealmBossEntity boss,float age,float delta){
        int attack=boss.attack(),phase=Math.min(3,BossEncounterRules.phase(boss.getHealth(),boss.getMaxHealth()));
        float t=boss.animationSeconds(delta)*20,w=attack==0?1:BossEncounterRules.windup(Math.min(6,attack),phase);
        // Each blow bursts the body, not only the release: the beam's later pulses and the combo's arcs 2-4 too.
        float since=attack==0?-1:BossEncounterRules.sinceBlow(Math.min(6,attack),phase,t);
        float charge=attack==0?0:smooth(t/w),burst=since<0?0:Math.max(0,1-since/12F),spin=1+2.5F*charge+3*burst;
        float bob=MathHelper.sin(age*.06F)*1.6F;
        var core=parts.get("core");
        if(core!=null){
            core.pivotY+=bob;core.yaw+=age*.02F*spin;if(attack==2)core.pitch-=.4F*charge;
            float s=1+.12F*charge+.25F*burst+.03F*MathHelper.sin(age*.2F);core.xScale=core.yScale=core.zScale=s;
        }
        var halo=parts.get("halo");
        if(halo!=null){halo.pivotY+=bob;halo.yaw=age*.045F*spin;halo.pitch=.15F*MathHelper.sin(age*.03F)+(attack==5?MathHelper.sin(t*.4F)*.5F*charge:0);}
        var halo2=parts.get("halo2");
        if(halo2!=null){halo2.pivotY+=bob;halo2.pitch=-age*.035F*spin;}
        var shards=parts.get("shards");
        if(shards!=null){shards.pivotY+=bob;shards.yaw=-age*.025F*spin;}
        float spread=1+.5F*charge+.9F*burst;
        for(int i=0;i<6;i++){
            var shard=parts.get("shard"+i);if(shard==null)continue;
            shard.pivotX*=spread;shard.pivotZ*=spread;shard.yaw+=age*.05F;
            shard.pivotY+=MathHelper.sin(age*.08F+i)*1.5F+(attack==1?-6*charge:attack==3?8*charge:0);
        }
        var crown=parts.get("crown");
        if(crown!=null){crown.pivotY+=bob-3*charge;crown.yaw=-age*.01F;}
        for(int k=1;k<=4;k++){
            var seg=parts.get("tail"+k);if(seg==null)continue;
            if(k==1)seg.pivotY+=bob;
            seg.roll=MathHelper.sin(age*.07F-k*.6F)*.12F*(1+charge);seg.pitch=MathHelper.cos(age*.05F-k*.6F)*.08F;
        }
    }
    private static float smooth(float x){x=Math.clamp(x,0,1);return x*x*(3-2*x);}
    private VoidEchoAnimations(){}
}
