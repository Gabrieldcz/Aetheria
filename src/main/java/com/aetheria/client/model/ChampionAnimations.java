package com.aetheria.client.model;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.util.ChampionPoses;
import com.aetheria.wildlife.AetherCreatureEntity;
import net.minecraft.client.model.ModelPart;
import java.util.Map;
import java.util.Set;

/**
 * Puts the poses of the four elemental champions (com.aetheria.util.ChampionPoses, held against their geometry by the
 * unit tests) on the original box rigs of tools/generate_champion_models.py. The action shown, and how far into it the
 * body is, come from the creature's own synced action, so the anticipation of a signature blow runs through the very
 * ticks the server draws its warning on the ground.
 */
final class ChampionAnimations {
    static final Set<String> RIGS=Set.copyOf(ChampionPoses.RIGS);
    /** One adapter and one frame for every champion drawn: the render thread reuses them, so a frame allocates nothing. */
    private static final class Adapter implements ChampionPoses.Rig {
        Map<String,ModelPart> parts=Map.of();
        @Override public void turn(String bone,float pitch,float yaw,float roll){var p=parts.get(bone);if(p!=null){p.pitch+=pitch;p.yaw+=yaw;p.roll+=roll;}}
        @Override public void move(String bone,float x,float y,float z){var p=parts.get(bone);if(p!=null){p.pivotX+=x;p.pivotY+=y;p.pivotZ+=z;}}
        @Override public void scale(String bone,float x,float y,float z){var p=parts.get(bone);if(p!=null){p.xScale*=x;p.yScale*=y;p.zScale*=z;}}
    }
    private static final Adapter RIG=new Adapter();
    private static final ChampionPoses.Frame FRAME=new ChampionPoses.Frame();
    private static float seed(AetherCreatureEntity e){return (e.getId()*37%100)*.1F;}

    static void pose(String id,Map<String,ModelPart> parts,AetherCreatureEntity e,float limb,float amount,float age,float yaw,float pitch,float delta){
        var f=FRAME;
        f.limb=limb;f.walk=Math.clamp(amount*1.5F,0,1);f.age=age;f.seed=seed(e);f.yaw=yaw;f.pitch=pitch;
        f.action=e.action();f.t=e.actionAge(delta);f.duration=e.actionDuration();
        var ecology=e.ecology();f.windup=ecology==null?8:ecology.windup();
        float hurt=e.hurtTime>0?e.hurtTime/(float)Math.max(1,e.maxHurtTime):0;f.hurt=hurt*hurt;
        f.calm=ClientPreferences.get().reducedMotion;
        RIG.parts=parts;
        ChampionPoses.pose(id,RIG,f);
        RIG.parts=Map.of();
    }
    /** The alpha of the glow layer this frame: it swells through the warning of a signature blow (see ChampionPoses.glow). */
    static int glow(String id,AetherCreatureEntity e,float age,float delta){
        return ChampionPoses.glow(id,e.action(),e.actionAge(delta),age,seed(e),ClientPreferences.get().reducedMotion);
    }
    private ChampionAnimations(){}
}
