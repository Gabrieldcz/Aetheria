package com.aetheria.character;
import com.aetheria.stats.*;
import java.util.*;

/** Aritmética pura e migração. Investimentos antigos acima da base legada sobrevivem à criação de classe. */
public final class CharacterRules {
    public static List<Integer> initial(CharacterCatalog.Vocation c,CharacterCatalog.Lineage l){var out=new ArrayList<Integer>();for(int i=0;i<5;i++)out.add(c.stats().get(i)+l.stats().get(i));return List.copyOf(out);}
    public static PlayerStats migrate(PlayerStats old,CharacterCatalog.Vocation c,CharacterCatalog.Lineage l){
        var b=initial(c,l);int[] oldValues={old.strength(),old.vitality(),old.dexterity(),old.arcane(),old.luck()};int[] v=new int[5];int overflow=0;
        for(int i=0;i<5;i++){int total=b.get(i)+Math.max(0,oldValues[i]-StatMath.BASE);v[i]=Math.min(StatMath.MAX,total);overflow+=Math.max(0,total-StatMath.MAX);}
        return new PlayerStats(v[0],v[1],v[2],v[3],v[4],old.level(),old.xp(),old.statPoints()+overflow,old.skillPoints());
    }
    public static double mana(CharacterCatalog.Vocation c,CharacterCatalog.Lineage l,int arcane,int capacities){return Math.max(35,StatMath.maxMana(arcane)+(c==null?0:c.mana())+(l==null?0:l.mana())+capacities*8);}
    public static double vigor(CharacterCatalog.Vocation c,int dexterity,int vitality,int capacities){return Math.max(75,100+(c==null?0:c.vigor())+Math.max(0,dexterity-5)*1.2+Math.max(0,vitality-5)*.4+capacities*8);}
    public static double regen(CharacterCatalog.Vocation c,CharacterCatalog.Lineage l,boolean mana){
        double factor=1;
        // Mana: conjuradores recuperam mais rápido, os dois conjuradores de vitalidade (paladino, geomante) na taxa normal. Vigor: as
        // classes que o gastam a cada golpe o recuperam mais rápido.
        if(c!=null)factor=mana?(c.affinity().equals("arcane")?1.2:Set.of("paladin","geomancer").contains(c.id())?1:.85):(Set.of("warrior","berserker","monk","lancer","aeromancer","voidblade").contains(c.id())?1.15:c.id().equals("mage")?.9:1);
        if(l!=null){if(l.id().equals("human"))factor*=1.05;if(mana&&l.id().equals("astral"))factor*=1.1;}return factor;
    }
    public static int progressionPoints(int level){return Math.max(0,level-1);}
    private CharacterRules(){}
}
