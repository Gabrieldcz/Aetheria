package com.aetheria.social;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ClansStateTest {
    @Test void membershipSurvivesASave(){
        var s=new Clans.State();var a=UUID.randomUUID();var b=UUID.randomUUID();
        s.clans.put("Lobos",new ArrayList<>(List.of(a,b)));s.member.put(a,"Lobos");s.member.put(b,"Lobos");
        var nbt=s.writeNbt(new net.minecraft.nbt.NbtCompound(),null);
        var list=nbt.getCompound("clans").getList("Lobos",net.minecraft.nbt.NbtElement.STRING_TYPE);
        assertEquals(2,list.size());assertEquals(a.toString(),list.getString(0));
    }
}
