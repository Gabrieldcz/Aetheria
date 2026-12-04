package com.aetheria.util;

import com.aetheria.character.CharacterCatalog;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CastMotionTest {
    @Test void everyCatalogAbilityHasFiniteContinuousBoundedChoreography() {
        var styles=new java.util.HashSet<CastMotion.Style>();
        for(var ability:CharacterCatalog.abilities()) {
            styles.add(CastMotion.style(ability.effect()));
            int release=AbilityMath.windupTicks(ability.effect()),end=AbilityMath.visualTicks(ability.effect());
            assertEquals(0,CastMotion.sample(ability.effect(),0).weight());
            assertEquals(0,CastMotion.sample(ability.effect(),end).weight());
            assertEquals(1,CastMotion.sample(ability.effect(),release).weight(),1e-6);
            for(float t=0;t<=end;t+=.1F) {
                var pose=CastMotion.sample(ability.effect(),t);
                assertTrue(pose.weight()>=0&&pose.weight()<=1,ability.id());
                for(var rotation:java.util.List.of(pose.main(),pose.support(),pose.torso())) {
                    assertTrue(Float.isFinite(rotation.pitch())&&Math.abs(rotation.pitch())<Math.PI);
                    assertTrue(Float.isFinite(rotation.yaw())&&Math.abs(rotation.yaw())<Math.PI);
                    assertTrue(Float.isFinite(rotation.roll())&&Math.abs(rotation.roll())<Math.PI);
                }
            }
            var before=CastMotion.sample(ability.effect(),release-.001F);
            var after=CastMotion.sample(ability.effect(),release+.001F);
            assertEquals(before.main().pitch(),after.main().pitch(),.001F,ability.id());
            assertEquals(before.weight(),after.weight(),.001F,ability.id());
        }
        assertEquals(java.util.EnumSet.allOf(CastMotion.Style.class),styles);
    }
    @Test void distinctActionsDoNotCollapseToTheSameManaPose() {
        var bow=CastMotion.sample("arrow",6);
        var ritual=CastMotion.sample("meteor",14);
        var guard=CastMotion.sample("guard",3);
        assertNotEquals(bow.support(),ritual.support());assertNotEquals(guard.main(),ritual.main());
        assertEquals(0,CastMotion.sample("bolt",-1).weight());
        assertEquals(0,CastMotion.sample("bolt",Float.NaN).weight());
    }
    @Test void comboHandsAlternateAtServerHitTicksAndReturnOnlyAfterLastHit() {
        assertEquals(java.util.List.of(5,11),AbilityMath.followUpTicks("flurry"));
        assertEquals(26,AbilityMath.visualTicks("flurry"));
        var first=CastMotion.sample("flurry",3);var second=CastMotion.sample("flurry",8);var third=CastMotion.sample("flurry",14);
        assertEquals(first.main().pitch(),second.support().pitch());assertEquals(first.main().yaw(),-second.support().yaw());assertEquals(first.support().pitch(),second.main().pitch());assertEquals(first.main(),third.main());
        for(int tick:new int[]{3,8,14}) {
            assertEquals(1,CastMotion.sample("flurry",tick).weight(),1e-6);
            assertEquals(CastMotion.sample("flurry",tick-.001F).main().pitch(),CastMotion.sample("flurry",tick+.001F).main().pitch(),.002F);
        }
        assertNotEquals(CastMotion.sample("lunge",3).main(),CastMotion.sample("lunge",10).main());
        assertEquals(22,AbilityMath.visualTicks("lunge"));
    }
    @Test void firstPersonOffsetsAreBoundedAndNeutralAfterRecovery() {
        for(var ability:CharacterCatalog.abilities())for(float t=0;t<=AbilityMath.visualTicks(ability.effect());t+=.25F)for(boolean main:new boolean[]{true,false}){
            var view=CastMotion.view(ability.effect(),t,main);
            assertTrue(Float.isFinite(view.x())&&Math.abs(view.x())<=.15F);
            assertTrue(Float.isFinite(view.y())&&Math.abs(view.y())<=.15F);
            assertTrue(Float.isFinite(view.z())&&Math.abs(view.z())<=.15F);
            assertTrue(Math.abs(view.rotation().pitch())<=.4F&&Math.abs(view.rotation().yaw())<=.4F&&Math.abs(view.rotation().roll())<=.5F);
        }
        var end=CastMotion.view("flurry",26,true);assertEquals(0,end.x(),1e-6);assertEquals(0,end.y(),1e-6);assertEquals(0,end.z(),1e-6);
    }
}
