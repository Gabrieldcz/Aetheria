package com.aetheria.util;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import com.google.gson.JsonParser;
class BossMusicResourceTest {
    @ParameterizedTest @ValueSource(strings={"boss_battle","sentinel_battle","archon_battle","tide_battle","root_battle","void_battle","region_prism","region_cinder","region_moonlit","city_theme","victory","final_1","final_2","final_3","final_4","hades_battle","zeus_battle","cronos_battle",
        "cerberus_battle","charon_battle","medusa_battle","brood_battle","headless_battle","wendigo_battle","hag_battle","scorpion_battle","leviathan_battle","warden_battle","lair_battle","dragon_battle","elemental_battle"})
    void streamedEventResolvesToEmbeddedVorbisStereo44100(String track) throws Exception {
        try(var json=getClass().getResourceAsStream("/assets/aetheria/sounds.json");var ogg=getClass().getResourceAsStream("/assets/aetheria/sounds/music/"+track+".ogg")){
            assertNotNull(json);assertNotNull(ogg,track);
            var event=JsonParser.parseString(new String(json.readAllBytes(),StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("music."+track).getAsJsonArray("sounds").get(0).getAsJsonObject();
            assertEquals("aetheria:music/"+track,event.get("name").getAsString());assertTrue(event.get("stream").getAsBoolean());
            // As peças compostas duram 17-120 s; acima de 100 KiB descarta placeholders vazios ou só com cabeçalho.
            byte[] data=ogg.readAllBytes();assertTrue(data.length>100_000,"Reject empty/short placeholders");assertEquals("OggS",new String(data,0,4,StandardCharsets.US_ASCII));
            byte[] signature={1,'v','o','r','b','i','s'};int found=-1;
            outer:for(int i=0;i<Math.min(256,data.length-signature.length);i++){for(int j=0;j<signature.length;j++)if(data[i+j]!=signature[j])continue outer;found=i;break;}
            assertTrue(found>=0,"OGG must contain a Vorbis identification packet");assertEquals(2,data[found+11]);assertEquals(44100,ByteBuffer.wrap(data,found+12,4).order(ByteOrder.LITTLE_ENDIAN).getInt());
        }
    }
}
