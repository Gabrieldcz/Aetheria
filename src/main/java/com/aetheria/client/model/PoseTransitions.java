package com.aetheria.client.model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.entity.Entity;
import java.util.*;

/** Pequenas transições entre estados preservam o movimento modelado em vez de pular de um clipe para outro. */
final class PoseTransitions {
    /** Dois snapshots reutilizáveis por entidade (seis floats por osso): a pose que está sendo deixada e a última pose desenhada. */
    private static final class State {long name=Long.MIN_VALUE;float changed,lastAge;float[] from=new float[0],last=new float[0];boolean fromValid;}
    private final Map<UUID,State> states=new LinkedHashMap<>(32,.75F,true){
        @Override protected boolean removeEldestEntry(Map.Entry<UUID,State> eldest){return size()>128;}
    };
    void apply(Entity e,List<ModelPart> parts,long name,float age){
        var state=states.computeIfAbsent(e.getUuid(),id->new State());int size=parts.size()*6;
        if(state.last.length!=size){state.last=new float[size];state.from=new float[size];state.fromValid=false;state.lastAge=-1000;}
        if(name!=state.name){
            state.name=name;state.changed=age;state.fromValid=age-state.lastAge<30;
            if(state.fromValid){var swap=state.from;state.from=state.last;state.last=swap;}
        }
        float t=Math.clamp((age-state.changed)/7F,0,1);t=t*t*(3-2*t);boolean blend=state.fromValid&&t<1;var a=state.from;var out=state.last;
        for(int i=0,k=0;i<parts.size();i++,k+=6){
            var p=parts.get(i);
            if(blend){p.pivotX=lerp(a[k],p.pivotX,t);p.pivotY=lerp(a[k+1],p.pivotY,t);p.pivotZ=lerp(a[k+2],p.pivotZ,t);p.pitch=angle(a[k+3],p.pitch,t);p.yaw=angle(a[k+4],p.yaw,t);p.roll=angle(a[k+5],p.roll,t);}
            out[k]=p.pivotX;out[k+1]=p.pivotY;out[k+2]=p.pivotZ;out[k+3]=p.pitch;out[k+4]=p.yaw;out[k+5]=p.roll;
        }
        state.lastAge=age;
    }
    private static float lerp(float a,float b,float t){return a+(b-a)*t;}
    private static float angle(float a,float b,float t){return a+(float)Math.atan2(Math.sin(b-a),Math.cos(b-a))*t;}
}
