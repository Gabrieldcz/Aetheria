package com.aetheria.character;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;

/**
 * Um registro de criação oficial; mudanças de slot nunca alteram uma classe nem suas concessões iniciais.
 *
 * <p>A barra de habilidades tem dois conjuntos de quatro: os slots 0-3 são o conjunto I e 4-7 o conjunto II, lançados pelas mesmas
 * quatro teclas (a tecla de troca do cliente escolhe qual conjunto está ativo). Um perfil salvo quando a barra tinha quatro slots carrega com o conjunto II vazio.</p>
 */
public record CharacterProfile(String vocation,String lineage,List<String> slots,int version){
    /** Teclas por conjunto, e slots no total. */
    public static final int SET=4,SLOTS=8;
    public static final Codec<CharacterProfile> CODEC=RecordCodecBuilder.create(i->i.group(
        Codec.STRING.optionalFieldOf("class","").forGetter(CharacterProfile::vocation),
        Codec.STRING.optionalFieldOf("lineage","").forGetter(CharacterProfile::lineage),
        Codec.STRING.listOf().optionalFieldOf("slots",List.of("","","","")).forGetter(CharacterProfile::slots),
        Codec.INT.optionalFieldOf("version",0).forGetter(CharacterProfile::version)
    ).apply(i,CharacterProfile::new));
    public CharacterProfile {var safe=new ArrayList<String>();for(int j=0;j<SLOTS;j++)safe.add(j<slots.size()&&slots.get(j)!=null?slots.get(j):"");slots=List.copyOf(safe);}
    public static CharacterProfile empty(){return new CharacterProfile("","",List.of(),0);}
    public boolean chosen(){return CharacterCatalog.vocation(vocation)!=null&&CharacterCatalog.lineage(lineage)!=null&&version>0;}
    public CharacterProfile equip(int slot,String id){if(slot<0||slot>=SLOTS)throw new IllegalArgumentException("Slot");var s=new ArrayList<>(slots);for(int i=0;i<s.size();i++)if(s.get(i).equals(id))s.set(i,"");s.set(slot,id);return new CharacterProfile(vocation,lineage,s,version);}
}
