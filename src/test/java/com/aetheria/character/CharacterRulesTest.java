package com.aetheria.character;
import com.aetheria.stats.PlayerStats;
import com.aetheria.stats.StatMath;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CharacterRulesTest {
    @Test void everyBuildHasEqualInitialBudgetAndUsableResources(){
        int builds=0;for(var c:CharacterCatalog.classes())for(var l:CharacterCatalog.lineages()){
            var v=CharacterRules.initial(c,l);assertEquals(39,v.stream().mapToInt(i->i).sum());assertTrue(v.stream().allMatch(i->i>=5&&i<=StatMath.MAX));
            var starter=CharacterCatalog.ability(c.starter());double pool=starter.mana()?CharacterRules.mana(c,l,v.get(3),0):CharacterRules.vigor(c,v.get(2),v.get(1),0);
            assertTrue(pool>=starter.cost()*3,c.id()+" cannot use its starter three times");builds++;
        }assertEquals(CharacterCatalog.classes().size()*CharacterCatalog.lineages().size(),builds);
        assertEquals(21,CharacterCatalog.classes().size());assertEquals(15,CharacterCatalog.lineages().size());
    }
    @Test void mageAndMonkHaveDifferentResourceAdvantages(){
        var mage=CharacterCatalog.vocation("mage");var monk=CharacterCatalog.vocation("monk");var l=CharacterCatalog.lineage("human");var m=CharacterRules.initial(mage,l);var p=CharacterRules.initial(monk,l);
        assertTrue(CharacterRules.mana(mage,l,m.get(3),0)>CharacterRules.mana(monk,l,p.get(3),0)+30);
        assertTrue(CharacterRules.vigor(monk,p.get(2),p.get(1),0)>CharacterRules.vigor(mage,m.get(2),m.get(1),0)+20);
    }
    @Test void migrationPreservesInvestmentsAndRefundsOnlyCapOverflow(){
        var old=new PlayerStats(40,12,8,6,5,9,4321,7,4);var c=CharacterCatalog.vocation("warrior");var l=CharacterCatalog.lineage("human");var result=CharacterRules.migrate(old,c,l);
        assertEquals(40,result.strength());assertEquals(18,result.vitality());assertEquals(9,result.dexterity());assertEquals(6,result.arcane());assertEquals(6,result.luck());
        assertEquals(13,result.statPoints());assertEquals(old.xp(),result.xp());assertEquals(old.level(),result.level());assertEquals(old.skillPoints(),result.skillPoints());
    }
    @Test void classGraphsAreIndependentAcyclicAndShapedTheSame(){
        var ids=new HashSet<String>();for(var c:CharacterCatalog.classes()){
            assertEquals(37,c.nodes().size(),c.id());assertEquals(7,c.skills().size());assertEquals(3,c.branches().size());assertFalse(c.role().isBlank());assertFalse(c.lore().isBlank());
            for(var n:c.nodes()){assertTrue(ids.add(n.id()));assertEquals(c.id(),n.owner());assertTrue(n.col()>=-1&&n.col()<=1);for(var id:n.requires()){var parent=CharacterCatalog.talent(id);assertNotNull(parent);assertEquals(c.id(),parent.owner());assertTrue(parent.row()<n.row());}}
            for(int branch=0;branch<3;branch++){int b=branch;assertEquals(12,c.nodes().stream().filter(t->t.branch()==b).count());assertEquals(2,c.skills().stream().filter(t->t.branch()==b).count());
                assertEquals(2,c.nodes().stream().filter(t->t.branch()==b&&t.kind().equals("keystone")).count());
                var cells=new HashSet<String>();for(var t:c.nodes())if(t.branch()==b)assertTrue(cells.add(t.row()+":"+t.col()),"overlapping nodes "+t.id());}
        }assertEquals(147,CharacterCatalog.abilities().size());
    }
    @Test void theElementalClassesAreWholeAndEveryAbilityIsItsOwnMechanic(){
        var ids=List.of("geomancer","pyromancer","hydromancer","aeromancer","voidblade","cryomancer");
        // Elas vêm depois das quinze classes mais antigas, então nada a que um save antigo se refere mudou de lugar.
        assertEquals(ids,CharacterCatalog.classes().subList(15,21).stream().map(CharacterCatalog.Vocation::id).toList());
        var effects=new HashSet<String>();
        for(String id:ids){
            var c=CharacterCatalog.vocation(id);assertNotNull(c,id);
            assertEquals(id+"_initiate",c.starter());assertEquals(-1,CharacterCatalog.ability(c.starter()).branch());
            for(var a:c.skills()){
                assertTrue(com.aetheria.util.AbilityMath.ELEMENTAL_ENGINE.contains(a.effect()),a.id()+" is not run by the elemental engine");
                assertTrue(effects.add(a.effect()),a.effect()+" is used by two abilities: a clone, not a mechanic");
                assertFalse(com.aetheria.util.AbilityMath.element(a.effect()).isEmpty(),a.effect());
                assertTrue(a.description().length()>=60,a.id()+" needs a description that says what it does");
                assertNotNull(com.aetheria.util.ComboRules.describe(a.effect(),false));
            }
            // Um elemento por classe.
            assertEquals(1,c.skills().stream().map(a->com.aetheria.util.AbilityMath.element(a.effect())).distinct().count(),id);
            // O formato de nó salvo das árvores mais antigas, para que uma migração futura trate todas as classes igualmente.
            for(int b=0;b<3;b++)for(String suffix:List.of("1","2","p","3","a","4","5","b","k1","k2","6","c"))assertNotNull(CharacterCatalog.talent(id+"_b"+b+"_"+suffix),id+"_b"+b+"_"+suffix);
            for(var n:c.nodes())if(n.kind().equals("keystone")){assertTrue(Set.of("haste","vamp","overload","echo").contains(n.skill()),n.id());assertEquals(1,n.excludes().size());}
        }
        assertEquals(com.aetheria.util.AbilityMath.ELEMENTAL_ENGINE,effects,"every effect of the elemental engine belongs to exactly one ability");
        assertEquals(Set.of("earth","fire","water","air","void","ice"),effects.stream().map(com.aetheria.util.AbilityMath::element).collect(java.util.stream.Collectors.toSet()));
    }
    @Test void theSixNewLineagesAreDefinedAndTheirPassivesAreCode(){
        var ids=List.of("cinderborn","terran","atlantean","zephyr","echoborn","titanborn");
        assertEquals(ids,CharacterCatalog.lineages().subList(9,15).stream().map(CharacterCatalog.Lineage::id).toList());
        assertEquals(Set.copyOf(ids),com.aetheria.util.LineageRules.NEW);
        for(String id:ids){var l=CharacterCatalog.lineage(id);assertFalse(l.trait().isBlank());assertTrue(l.description().startsWith(l.trait()+":"),id);assertFalse(l.lore().isBlank());}
        // Os números que as descrições prometem (as partes que não precisam de mundo).
        var r=com.aetheria.util.LineageRules.class;assertNotNull(r);
        assertEquals(1.1F,com.aetheria.util.LineageRules.power("atlantean","tidalwave",false));assertEquals(1F,com.aetheria.util.LineageRules.power("atlantean","firebolt",false));
        assertEquals(1.1F,com.aetheria.util.LineageRules.power("terran","rockthrow",true));assertEquals(1F,com.aetheria.util.LineageRules.power("terran","rockthrow",false),"only with its feet on the ground");
        assertEquals(1.1F,com.aetheria.util.LineageRules.power("terran","smash",true));assertEquals(1F,com.aetheria.util.LineageRules.power("terran","windblade",true));
        assertEquals(1.12F,com.aetheria.util.LineageRules.power("titanborn","smash",false));assertEquals(1.12F,com.aetheria.util.LineageRules.power("titanborn","rockthrow",false));assertEquals(1F,com.aetheria.util.LineageRules.power("titanborn","bolt",false));
        assertEquals(11,com.aetheria.util.LineageRules.range("zephyr","windblade",10),1e-9);assertEquals(11,com.aetheria.util.LineageRules.range("zephyr","dash",10),1e-9);
        assertEquals(10,com.aetheria.util.LineageRules.range("zephyr","firebolt",10),1e-9);assertEquals(10,com.aetheria.util.LineageRules.range("human","windblade",10),1e-9);
        assertEquals(.5F,com.aetheria.util.LineageRules.taken("cinderborn",true,false,false));assertEquals(.45F,com.aetheria.util.LineageRules.taken("cinderborn",true,false,true),1e-6F);assertEquals(.9F,com.aetheria.util.LineageRules.taken("cinderborn",false,false,true));
        assertEquals(.35F,com.aetheria.util.LineageRules.taken("zephyr",false,true,false));assertEquals(1F,com.aetheria.util.LineageRules.taken("zephyr",true,false,false));assertEquals(1F,com.aetheria.util.LineageRules.taken("human",true,true,true));
        assertTrue(com.aetheria.util.LineageRules.kindles("cinderborn","emberlance"));assertFalse(com.aetheria.util.LineageRules.kindles("cinderborn","iceshard"));assertFalse(com.aetheria.util.LineageRules.kindles("human","emberlance"));
    }
    @Test void manaAndVigorRecoveryFollowTheNewClassesResources(){
        var human=CharacterCatalog.lineage("human");
        assertTrue(CharacterRules.regen(CharacterCatalog.vocation("pyromancer"),human,true)>CharacterRules.regen(CharacterCatalog.vocation("geomancer"),human,true));
        assertTrue(CharacterRules.regen(CharacterCatalog.vocation("geomancer"),human,true)>CharacterRules.regen(CharacterCatalog.vocation("aeromancer"),human,true));
        assertTrue(CharacterRules.regen(CharacterCatalog.vocation("aeromancer"),human,false)>CharacterRules.regen(CharacterCatalog.vocation("hydromancer"),human,false));
        // Toda habilidade elemental é paga com a reserva que a classe realmente tem.
        for(String id:List.of("geomancer","pyromancer","hydromancer","cryomancer"))for(var a:CharacterCatalog.vocation(id).skills())assertTrue(a.mana(),a.id());
        for(String id:List.of("aeromancer","voidblade"))for(var a:CharacterCatalog.vocation(id).skills())assertFalse(a.mana(),a.id());
    }
    @Test void savedNodeIdsOfTheOldTreesStillExistWithTheirCosts(){
        // Ids, custos e pré-requisitos das árvores de 19 nós são o que os saves antigos contêm; as árvores maiores só acrescentam a eles.
        for(var c:CharacterCatalog.classes().subList(0,10))for(int b=0;b<3;b++)for(int row=1;row<=6;row++){
            var t=CharacterCatalog.talent(c.id()+"_b"+b+"_"+row);assertNotNull(t);assertEquals(row==1?List.of(c.id()+"_origin"):List.of(c.id()+"_b"+b+"_"+(row-1)),t.requires());
            assertEquals(row<=2?1:row<=5?2:3,t.cost());
        }
    }
    @Test void sharedTreeIsOpenToEveryClassAndUsesKnownKinds(){
        var kinds=Set.of("g_health","g_armor","g_knockback","g_fall","g_bastion","g_speed","g_vigor","g_regen","g_dodge","g_mana","g_cooldown","g_power","g_luck","g_crit","g_kill","g_critdmg");
        assertEquals(28,CharacterCatalog.general().size());assertEquals(4,CharacterCatalog.generalBranches().size());
        for(var t:CharacterCatalog.general()){assertTrue(kinds.contains(t.kind()),t.kind());for(var c:CharacterCatalog.classes())assertTrue(TalentRules.usable(t,c.id()));}
    }
    @Test void profileSurvivesSerializationWithoutDuplicateEquippedSkills(){
        var p=new CharacterProfile("mage","astral",List.of("mage_initiate","mage_0_0","",""),1).equip(2,"mage_0_0");assertEquals("",p.slots().get(1));assertEquals("mage_0_0",p.slots().get(2));
        var json=CharacterProfile.CODEC.encodeStart(JsonOps.INSTANCE,p).result().orElseThrow();assertEquals(p,CharacterProfile.CODEC.parse(JsonOps.INSTANCE,json).result().orElseThrow());
        assertFalse(CharacterProfile.CODEC.parse(JsonOps.INSTANCE,new com.google.gson.JsonObject()).result().orElseThrow().chosen());
        // O slot 4 ficava fora do intervalo; agora é a primeira tecla do conjunto II, e o intervalo termina em SLOTS.
        assertEquals("mage_initiate",p.equip(4,"mage_initiate").slots().get(4));assertEquals("",p.equip(4,"mage_initiate").slots().get(0));
        assertThrows(IllegalArgumentException.class,()->p.equip(CharacterProfile.SLOTS,"mage_initiate"));
    }
    @Test void pointMigrationDoesNotInventOrDestroyLevels(){
        assertEquals(0,CharacterRules.progressionPoints(1));assertEquals(29,CharacterRules.progressionPoints(30));
        for(int level=1;level<=30;level++){int old=level/2;int compensation=CharacterRules.progressionPoints(level)-old;assertEquals(3+level-1,3+old+Math.max(0,compensation));}
    }
    @Test void theAbilityBarHoldsTwoSetsAndFourSlotProfilesStillLoad(){
        assertEquals(8,CharacterProfile.SLOTS);assertEquals(4,CharacterProfile.SET);assertEquals(8,CharacterProfile.empty().slots().size());
        // Um perfil gravado quando a barra tinha quatro slots: as quatro habilidades ficam onde estavam e o conjunto II fica vazio.
        var legacy=com.google.gson.JsonParser.parseString("{\"class\":\"mage\",\"lineage\":\"astral\",\"slots\":[\"mage_initiate\",\"mage_0_0\",\"\",\"mage_1_0\"],\"version\":1}");
        var p=CharacterProfile.CODEC.parse(JsonOps.INSTANCE,legacy).getOrThrow();
        assertEquals(List.of("mage_initiate","mage_0_0","","mage_1_0","","","",""),p.slots());assertEquals("mage",p.vocation());assertEquals(1,p.version());
        // Os saves mais antigos não traziam lista de slots nenhuma.
        assertEquals(8,CharacterProfile.CODEC.parse(JsonOps.INSTANCE,com.google.gson.JsonParser.parseString("{\"class\":\"mage\"}")).getOrThrow().slots().size());
        // Uma habilidade fica em um único slot, somando os dois conjuntos, e o novo layout sobrevive a salvar e carregar.
        var moved=p.equip(6,"mage_0_0");assertEquals("",moved.slots().get(1));assertEquals("mage_0_0",moved.slots().get(6));assertEquals("mage_initiate",moved.slots().get(0));
        assertEquals(moved,CharacterProfile.CODEC.parse(JsonOps.INSTANCE,CharacterProfile.CODEC.encodeStart(JsonOps.INSTANCE,moved).getOrThrow()).getOrThrow());
        assertThrows(IllegalArgumentException.class,()->p.equip(8,"mage_0_0"));assertThrows(IllegalArgumentException.class,()->p.equip(-1,"mage_0_0"));
        // Sete habilidades por classe: com oito slots, todas elas podem ficar numa tecla.
        for(var c:CharacterCatalog.classes())assertTrue(c.skills().size()<=CharacterProfile.SLOTS,c.id());
    }
    @Test void everyClassAndLineageSitsInExactlyOneCreationTab(){
        var classIds=new HashSet<String>();for(var c:CharacterCatalog.classes())classIds.add(c.id());
        var lineageIds=new HashSet<String>();for(var l:CharacterCatalog.lineages())lineageIds.add(l.id());
        int filed=0;for(var g:CharacterGroups.ClassGroup.values()){
            if(g==CharacterGroups.ClassGroup.ALL){for(var id:classIds)assertTrue(g.holds(id));continue;}
            assertFalse(g.ids().isEmpty(),g.name());for(var id:g.ids())assertTrue(classIds.contains(id),g.name()+" files an unknown class "+id);filed+=g.ids().size();
        }
        assertEquals(classIds.size(),filed);
        for(var id:classIds){int n=0;for(var g:CharacterGroups.ClassGroup.values())if(g!=CharacterGroups.ClassGroup.ALL&&g.holds(id))n++;assertEquals(1,n,id);assertNotEquals(CharacterGroups.ClassGroup.ALL,CharacterGroups.ofClass(id),id);}
        filed=0;for(var g:CharacterGroups.LineageGroup.values()){
            if(g==CharacterGroups.LineageGroup.ALL){for(var id:lineageIds)assertTrue(g.holds(id));continue;}
            assertFalse(g.ids().isEmpty(),g.name());for(var id:g.ids())assertTrue(lineageIds.contains(id),g.name()+" files an unknown lineage "+id);filed+=g.ids().size();
        }
        assertEquals(lineageIds.size(),filed);
        for(var id:lineageIds){int n=0;for(var g:CharacterGroups.LineageGroup.values())if(g!=CharacterGroups.LineageGroup.ALL&&g.holds(id))n++;assertEquals(1,n,id);assertNotEquals(CharacterGroups.LineageGroup.ALL,CharacterGroups.ofLineage(id),id);}
        // A aba elemental tem os quatro elementos, gelo e tempestade; as teclas das abas são chaves de tradução distintas.
        assertEquals(Set.of("geomancer","pyromancer","hydromancer","aeromancer","cryomancer","stormcaller"),CharacterGroups.ClassGroup.ELEMENTAL.ids());
        // One classification of the elements: the casters of that tab plus the voidblade (a martial class) have one, and
        // every ability of such a class is of its element; the storm is an element like the others.
        var withElement=new HashSet<>(CharacterGroups.ClassGroup.ELEMENTAL.ids());withElement.add("voidblade");
        assertEquals(withElement,com.aetheria.util.AbilityMath.CLASS_ELEMENT.keySet());
        assertEquals(CharacterGroups.ClassGroup.MARTIAL,CharacterGroups.ofClass("voidblade"));
        assertEquals(Set.copyOf(com.aetheria.util.AbilityMath.ELEMENTS),Set.copyOf(com.aetheria.util.AbilityMath.CLASS_ELEMENT.values()));
        for(var e:com.aetheria.util.AbilityMath.CLASS_ELEMENT.entrySet())for(var a:CharacterCatalog.vocation(e.getKey()).skills())
            assertEquals(e.getValue(),com.aetheria.util.AbilityMath.element(a.effect()),a.id());
        // Storm and void belong to their class alone.
        for(var a:CharacterCatalog.abilities())if(Set.of("storm","void").contains(com.aetheria.util.AbilityMath.element(a.effect())))
            assertEquals(a.owner(),a.owner().equals("stormcaller")?"stormcaller":"voidblade",a.id());
        var keys=new HashSet<String>();for(var g:CharacterGroups.ClassGroup.values())keys.add(g.key());for(var g:CharacterGroups.LineageGroup.values())keys.add(g.key());
        assertEquals(CharacterGroups.ClassGroup.values().length+CharacterGroups.LineageGroup.values().length-1,keys.size());
    }
    @Test void everyClassLeavesItsOwnTrailWhenItDodges(){
        var seen=new HashSet<com.aetheria.util.DodgeRules.Trail>();
        for(var c:CharacterCatalog.classes())seen.add(com.aetheria.util.DodgeRules.trail(c.id()));
        // Os dez estilos estão em uso, e as classes elementais soltam o próprio elemento.
        assertEquals(com.aetheria.util.DodgeRules.Trail.values().length,seen.size());
        assertEquals(com.aetheria.util.DodgeRules.Trail.EMBER,com.aetheria.util.DodgeRules.trail("pyromancer"));assertEquals(com.aetheria.util.DodgeRules.Trail.STONE,com.aetheria.util.DodgeRules.trail("geomancer"));
        assertEquals(com.aetheria.util.DodgeRules.Trail.WATER,com.aetheria.util.DodgeRules.trail("hydromancer"));assertEquals(com.aetheria.util.DodgeRules.Trail.WIND,com.aetheria.util.DodgeRules.trail("aeromancer"));
        assertEquals(com.aetheria.util.DodgeRules.Trail.SHADOW,com.aetheria.util.DodgeRules.trail("voidblade"));assertEquals(com.aetheria.util.DodgeRules.Trail.SHADOW,com.aetheria.util.DodgeRules.trail("assassin"));
        assertEquals(com.aetheria.util.DodgeRules.Trail.LIGHT,com.aetheria.util.DodgeRules.trail("paladin"));assertEquals(com.aetheria.util.DodgeRules.Trail.FROST,com.aetheria.util.DodgeRules.trail("cryomancer"));
        // Quem ainda não tem classe também esquiva, com poeira simples.
        assertEquals(com.aetheria.util.DodgeRules.Trail.STEEL,com.aetheria.util.DodgeRules.trail(null));assertEquals(com.aetheria.util.DodgeRules.Trail.STEEL,com.aetheria.util.DodgeRules.trail("unknown"));
    }
}
