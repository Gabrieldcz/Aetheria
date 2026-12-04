package com.aetheria.wildlife;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CreatureDefinitionRulesTest {
    private static CreatureCatalog.Spec creature(String id,float height){return new CreatureCatalog.Spec(id,id,"forest","ground","passive","forage",.6F,height,1,12,0,.2F,"MIT","test");}
    @Test void acceptsGrowthWithoutHardcodedThirtyLimit(){var many=new ArrayList<CreatureCatalog.Spec>();for(int i=0;i<120;i++)many.add(creature("animal_"+i,1));assertEquals(120,CreatureDefinitionRules.validate(many).size());}
    @Test void rejectsDuplicatedPersistentIds(){assertThrows(IllegalArgumentException.class,()->CreatureDefinitionRules.validate(List.of(creature("same",1),creature("same",2))));}
    @Test void rejectsNonFiniteOrEmptyGeometry(){for(float v:new float[]{0,-1,Float.NaN,Float.POSITIVE_INFINITY})assertThrows(IllegalArgumentException.class,()->CreatureDefinitionRules.validate(List.of(creature("invalid",v))));}
    @Test void returnsAnImmutableCatalog(){var source=new ArrayList<>(List.of(creature("one",1)));var validated=CreatureDefinitionRules.validate(source);source.clear();assertEquals(1,validated.size());assertThrows(UnsupportedOperationException.class,()->validated.clear());}
}
