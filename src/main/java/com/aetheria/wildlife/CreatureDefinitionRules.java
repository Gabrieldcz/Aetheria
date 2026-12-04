package com.aetheria.wildlife;
import java.util.*;

/** Growth is allowed; invalid registrations and accidental ID reuse are not. */
public final class CreatureDefinitionRules {
    public static List<CreatureCatalog.Spec> validate(List<CreatureCatalog.Spec> entries){
        if(entries==null||entries.isEmpty())throw new IllegalArgumentException("Empty creature catalog");
        var ids=new HashSet<String>();
        for(var s:entries){
            if(s==null||s.id()==null||!s.id().matches("[a-z][a-z0-9_]*")||!ids.add(s.id()))throw new IllegalArgumentException("Invalid or duplicate creature ID: "+s);
            if(!Set.of("ground","fly","swim").contains(s.movement())||!Set.of("passive","neutral","hostile","elite").contains(s.role()))throw new IllegalArgumentException("Invalid creature role/movement: "+s.id());
            for(float v:new float[]{s.width(),s.height(),s.scale(),s.health(),s.speed()})if(!Float.isFinite(v)||v<=0)throw new IllegalArgumentException("Invalid creature dimensions/attributes: "+s.id());
            if(!Float.isFinite(s.damage())||s.damage()<0||s.license()==null||s.license().isBlank()||s.source()==null||s.source().isBlank())throw new IllegalArgumentException("Invalid damage/provenance: "+s.id());
        }
        return List.copyOf(entries);
    }
    private CreatureDefinitionRules(){}
}
