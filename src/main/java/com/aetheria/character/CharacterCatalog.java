package com.aetheria.character;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import com.aetheria.tree.*;
import com.aetheria.skills.SkillPath;

/** Definições imutáveis compartilhadas: as regras do servidor e as prévias do cliente usam números idênticos. */
public final class CharacterCatalog {
    /** Dono da árvore compartilhada em que toda classe pode investir. */
    public static final String GENERAL="general";
    /** {@code weight}: how heavy a blow of the ability feels when it lands (1 light, 2 medium, 3 heavy: the hit-stop, the thud and
     *  the shake, see {@code Impact}). It is the catalog's own number, apart from {@code power}, so tuning the damage never changes the feel. */
    public record Ability(String id,String owner,String name,String effect,float power,int weight,double cost,int cooldown,double range,int branch,String icon,String description,boolean mana){}
    /** col posiciona o nó à esquerda/centro/direita dentro da coluna do ramo; excludes lista irmãos mutuamente exclusivos (keystones). */
    public record Talent(String id,String owner,int branch,int row,int col,int cost,int level,List<String> requires,String kind,String skill,String name,String description,double value,List<String> excludes){
        public Talent{requires=requires==null?List.of():List.copyOf(requires);excludes=excludes==null?List.of():List.copyOf(excludes);skill=skill==null?"":skill;description=description==null?"":description;}
        public boolean general(){return GENERAL.equals(owner);}
        public TreeNode node(){return new TreeNode(id,general()?SkillPath.values()[1+Math.floorMod(branch,3)]:branch<0?SkillPath.CORE:branch==0?SkillPath.IRON:branch==1?SkillPath.ETHER:SkillPath.VEIL,requires.isEmpty()?0:row,cost,level,requires,kind.equals("skill")?NodeEffect.grantSkill(skill):NodeEffect.NONE);}
    }
    public record Vocation(String id,String name,List<Integer> stats,String affinity,int mana,int vigor,int color,String description,String icon,List<String> branches,String starter,List<Ability> skills,List<Talent> nodes,String role,String lore){
        public Vocation{role=role==null?"":role;lore=lore==null?"":lore;}
    }
    public record Lineage(String id,String name,List<Integer> stats,int mana,String description,int color,String icon,String trait,String lore){
        public Lineage{trait=trait==null?name:trait;lore=lore==null?"":lore;}
    }
    private record Catalog(List<Vocation> classes,List<Lineage> lineages,List<Talent> general,List<String> generalBranches){}
    private static final Catalog DATA=read();
    private static final Map<String,Vocation> CLASSES=new LinkedHashMap<>();
    private static final Map<String,Lineage> LINEAGES=new LinkedHashMap<>();
    private static final Map<String,Talent> TALENTS=new LinkedHashMap<>();
    private static final Map<String,Ability> ABILITIES=new LinkedHashMap<>();
    private static final List<Talent> GENERAL_TREE=DATA.general()==null?List.of():List.copyOf(DATA.general());
    static {
        for(var c:DATA.classes()){
            if(CLASSES.put(c.id(),c)!=null||c.stats().size()!=5||c.stats().stream().mapToInt(i->i).sum()!=35||c.skills().size()!=7||c.branches().size()!=3||c.id().equals(GENERAL))throw new IllegalStateException("Invalid class "+c.id());
            c.nodes().forEach(n->{if(TALENTS.put(n.id(),n)!=null||!n.owner().equals(c.id()))throw new IllegalStateException(n.id());});
            c.skills().forEach(s->{if(ABILITIES.put(s.id(),s)!=null||s.weight()<1||s.weight()>3)throw new IllegalStateException(s.id());});
        }
        GENERAL_TREE.forEach(n->{if(TALENTS.put(n.id(),n)!=null||!n.general())throw new IllegalStateException(n.id());});
        for(var l:DATA.lineages()){
            if(LINEAGES.put(l.id(),l)!=null||l.stats().size()!=5||l.stats().stream().mapToInt(i->i).sum()!=4)throw new IllegalStateException("Invalid lineage "+l.id());
        }
        for(var t:TALENTS.values()){
            for(var req:t.requires()){var parent=TALENTS.get(req);if(parent==null||!parent.owner().equals(t.owner())||parent.row()>=t.row())throw new IllegalStateException("Bad prerequisite "+t.id());}
            for(var ex:t.excludes()){var other=TALENTS.get(ex);if(other==null||!other.excludes().contains(t.id()))throw new IllegalStateException("Asymmetric exclusion "+t.id());}
            if((t.kind().equals("skill")||t.kind().equals("augment"))&&(ABILITIES.get(t.skill())==null||!ABILITIES.get(t.skill()).owner().equals(t.owner())))throw new IllegalStateException("Talent skill "+t.id());
        }
        if(CLASSES.size()<10||LINEAGES.size()<4)throw new IllegalStateException("Catalog lost classes or lineages");
    }
    private static Catalog read(){try(var in=CharacterCatalog.class.getResourceAsStream("/aetheria_classes.json")){
        if(in==null)throw new IllegalStateException("Missing character catalog");return new Gson().fromJson(new InputStreamReader(in,StandardCharsets.UTF_8),Catalog.class);
    }catch(IOException e){throw new IllegalStateException(e);}}
    public static List<Vocation> classes(){return List.copyOf(CLASSES.values());}
    public static List<Lineage> lineages(){return List.copyOf(LINEAGES.values());}
    public static Vocation vocation(String id){return CLASSES.get(id);}
    public static Lineage lineage(String id){return LINEAGES.get(id);}
    public static Talent talent(String id){return TALENTS.get(id);}
    public static Ability ability(String id){return ABILITIES.get(id);}
    public static List<Ability> abilities(){return List.copyOf(ABILITIES.values());}
    /** A árvore compartilhada "Caminhos Comuns". */
    public static List<Talent> general(){return GENERAL_TREE;}
    public static List<String> generalBranches(){return DATA.generalBranches()==null?List.of():List.copyOf(DATA.generalBranches());}
    private CharacterCatalog(){}
}
