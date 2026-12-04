package com.aetheria.character;
import java.util.*;

/**
 * Everything combat asks of a talent list, folded once. Server code reads it several times per hit, so it is built
 * only when the (immutable) skill data or the vocation changes.
 */
public final class TalentSummary {
    public static final TalentSummary EMPTY=new TalentSummary("",List.of());
    private final String vocation;
    private final Map<String,Integer> counts=new HashMap<>();
    private final Map<String,Double> general=new HashMap<>();
    private final Set<String> augments=new HashSet<>();
    private final String[] keystones={"","",""};
    private final boolean[] capstones=new boolean[3];
    public TalentSummary(String vocation,Collection<String> nodes){
        this.vocation=vocation==null?"":vocation;
        for(String id:nodes){var t=CharacterCatalog.talent(id);if(t==null)continue;
            if(t.general()){general.merge(t.kind(),t.value(),Double::sum);continue;}
            if(!t.owner().equals(this.vocation))continue;
            counts.merge(t.kind()+"#"+t.branch(),1,Integer::sum);counts.merge(t.kind()+"#*",1,Integer::sum);
            if(t.kind().equals("augment"))augments.add(t.skill());
            if(t.branch()>=0&&t.branch()<3){if(t.kind().equals("keystone"))keystones[t.branch()]=t.skill();if(t.kind().equals("capstone"))capstones[t.branch()]=true;}
        }
    }
    public String vocation(){return vocation;}
    /** Class talents of a kind in a branch; branch &lt; 0 counts every branch. */
    public int count(String kind,int branch){return counts.getOrDefault(kind+"#"+(branch<0?"*":Integer.toString(branch)),0);}
    public double general(String kind){return general.getOrDefault(kind,0D);}
    public boolean augmented(String ability){return augments.contains(ability);}
    public String keystone(int branch){return branch>=0&&branch<3?keystones[branch]:"";}
    public boolean capstone(int branch){return branch>=0&&branch<3&&capstones[branch];}
    /** Damage factor of every class/shared talent that scales an ability of this branch. */
    public double powerFactor(int branch){
        double f=(1+.08*count("power",branch))*(1+general("g_power"));
        f*=switch(keystone(branch)){case "overload"->1.25;case "haste"->.9;default->1;};
        return capstone(branch)?f*1.1:f;
    }
    public double costFactor(int branch){return keystone(branch).equals("overload")?1.15:1;}
    public double cooldownFactor(int branch){return (keystone(branch).equals("haste")?.8:1)*Math.max(.7,1-general("g_cooldown"));}
}
