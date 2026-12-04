package com.aetheria.util;

import com.aetheria.util.ChampionPoses.Frame;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** O movimento dos quatro campeões elementais, conferido contra os corpos a que se destina, sem jogo. */
class ChampionPosesTest {
    /** Ossos que giram sem parar: os aros e o funil do Senhor da Ventania. Todo o resto fica dentro de meia volta. */
    private static final Set<String> SPINNING=Set.of("ring1","ring2","ring3","funnel");

    private static Set<String> bones(String id)throws Exception{
        try(var in=ChampionPosesTest.class.getResourceAsStream("/assets/aetheria/geometry/"+id+".json")){
            assertNotNull(in,id+" has no geometry");
            var json=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
            var out=new HashSet<String>();collect(json.getAsJsonArray("nodes"),out);return out;
        }
    }
    private static void collect(JsonArray nodes,Set<String> out){
        for(var e:nodes){JsonObject n=e.getAsJsonObject();out.add(n.get("name").getAsString());collect(n.getAsJsonArray("children"),out);}
    }
    /** Registra uma pose e recusa qualquer osso que o corpo não tenha. Por osso: pitch, yaw, roll, x, y, z e as três escalas. */
    private static final class Recorder implements ChampionPoses.Rig {
        final Set<String> bones;final String id;final Map<String,float[]> pose=new HashMap<>();
        Recorder(String id,Set<String> bones){this.id=id;this.bones=bones;}
        private float[] of(String bone){
            assertTrue(bones.contains(bone),id+" has no bone '"+bone+"' for the animation to move");
            return pose.computeIfAbsent(bone,k->new float[]{0,0,0,0,0,0,1,1,1});
        }
        @Override public void turn(String bone,float pitch,float yaw,float roll){var p=of(bone);p[0]+=pitch;p[1]+=yaw;p[2]+=roll;}
        @Override public void move(String bone,float x,float y,float z){var p=of(bone);p[3]+=x;p[4]+=y;p[5]+=z;}
        @Override public void scale(String bone,float x,float y,float z){var p=of(bone);p[6]*=x;p[7]*=y;p[8]*=z;}
        void sane(String when){
            pose.forEach((bone,p)->{
                for(float v:p)assertTrue(Float.isFinite(v),id+"/"+bone+" "+when);
                if(!SPINNING.contains(bone))for(int i=0;i<3;i++)assertTrue(Math.abs(p[i])<3.4F,id+"/"+bone+" turns "+p[i]+" rad "+when);
                for(int i=3;i<6;i++)assertTrue(Math.abs(p[i])<8,id+"/"+bone+" moves "+p[i]+" px "+when);
                for(int i=6;i<9;i++)assertTrue(p[i]>.35F&&p[i]<2.6F,id+"/"+bone+" scales to "+p[i]+" "+when);
            });
        }
    }
    private static Recorder pose(String id,Set<String> bones,Frame f,String when){var r=new Recorder(id,bones);ChampionPoses.pose(id,r,f);r.sane(when);return r;}
    /**
     * O quanto duas poses estão distantes: todo ângulo, deslocamento (em pixels, com peso menor) e escala que diferem, somados. O quanto
     * um aro de vento já girou fica de fora: ele gira para sempre, mais rápido durante um golpe, e não tem pose a que voltar.
     */
    private static float distance(Recorder a,Recorder b){
        var all=new HashSet<>(a.pose.keySet());all.addAll(b.pose.keySet());float sum=0;
        for(String bone:all){
            float[] x=a.pose.getOrDefault(bone,new float[]{0,0,0,0,0,0,1,1,1}),y=b.pose.getOrDefault(bone,new float[]{0,0,0,0,0,0,1,1,1});
            for(int i=0;i<9;i++)if(i!=1||!SPINNING.contains(bone))sum+=Math.abs(x[i]-y[i])*(i>=3&&i<6?.1F:1);
        }
        return sum;
    }
    private static Frame frame(float age){var f=new Frame();f.seed=.7F;return f.idle(age);}

    @Test void theAnimationOnlyMovesBonesTheBodyHas()throws Exception{
        for(String id:ChampionPoses.RIGS){
            var bones=bones(id);
            for(boolean calm:new boolean[]{false,true}){
                for(float age=0;age<=240;age+=7){var f=frame(age);f.calm=calm;pose(id,bones,f,"idle at "+age);}
                for(float limb=0;limb<12;limb+=.6F){var f=frame(40+limb);f.calm=calm;f.limb=limb;f.walk=1;f.yaw=50;f.pitch=-40;pose(id,bones,f,"walking at "+limb);}
                {var f=frame(60);f.calm=calm;f.hurt=1;pose(id,bones,f,"hurt");}
                for(int action:new int[]{ChampionPoses.MELEE,ChampionPoses.CAST,ChampionPoses.SIGNATURE_A,ChampionPoses.SIGNATURE_B}){
                    int length=ChampionPoses.signature(action)?ChampionPoses.ticks(id,action):action==ChampionPoses.MELEE?24:46;
                    // Todo tick da ação, e alguns depois do fim (um cliente pode mostrar um tick que o servidor já encerrou).
                    for(float t=0;t<=length+6;t+=.5F){var f=frame(100+t).acting(action,t,length);f.calm=calm;f.walk=.4F;f.limb=t*.3F;f.hurt=t<3?.5F:0;pose(id,bones,f,"action "+action+" at "+t);}
                }
                // Uma ação que ele nunca viu não é motivo para desmontar: ele simplesmente fica de pé.
                {var f=frame(30).acting(3,5,40);f.calm=calm;pose(id,bones,f,"feeding action");}
            }
        }
        assertThrows(IllegalArgumentException.class,()->ChampionPoses.pose("moss_troll",new Recorder("moss_troll",Set.of()),frame(0)));
    }

    @Test void aSignatureBlowIsAnticipatedStruckAndRecoveredFrom()throws Exception{
        for(String id:ChampionPoses.RIGS){
            var bones=bones(id);Recorder[] wound=new Recorder[2];int n=0;
            for(int action:new int[]{ChampionPoses.SIGNATURE_A,ChampionPoses.SIGNATURE_B}){
                int blow=ChampionPoses.blow(id,action),length=ChampionPoses.ticks(id,action);
                float age=200;
                var rest=pose(id,bones,frame(age),"rest");
                // No fim do aviso, o corpo está claramente fazendo algo que não faz em repouso.
                var anticipation=pose(id,bones,frame(age).acting(action,blow-3,length),"anticipation");
                assertTrue(distance(rest,anticipation)>1.2F,id+" does not telegraph blow "+action+": "+distance(rest,anticipation));
                // O golpe em si é outra forma ainda, alcançada em poucos ticks.
                var strike=pose(id,bones,frame(age).acting(action,blow+3,length),"strike");
                assertTrue(distance(anticipation,strike)>1.0F,id+" does not strike on blow "+action+": "+distance(anticipation,strike));
                // O aviso cresce: na metade dele o corpo já está a caminho, e mais adiante no fim.
                var early=pose(id,bones,frame(age).acting(action,blow*.4F,length),"early");
                assertTrue(distance(rest,early)>.3F,id+" starts blow "+action+" too late");
                // Quando a ação termina, o corpo volta para onde estava, sem nada pendurado.
                var after=pose(id,bones,frame(age).acting(action,length,length),"after");
                assertTrue(distance(rest,after)<.05F,id+" does not recover from blow "+action+": "+distance(rest,after));
                wound[n++]=anticipation;
            }
            // Os dois golpes se distinguem antes de qualquer um acertar.
            assertTrue(distance(wound[0],wound[1])>1.0F,id+" winds up both blows alike: "+distance(wound[0],wound[1]));
        }
    }

    @Test void theBodyIsNeverFrozenAndReducedMotionCalmsItWithoutHidingTheBlows()throws Exception{
        for(String id:ChampionPoses.RIGS){
            var bones=bones(id);
            float lively=0,calm=0;
            for(float age=0;age<200;age+=9){
                lively+=distance(pose(id,bones,frame(age),"a"),pose(id,bones,frame(age+11),"b"));
                var a=frame(age);a.calm=true;var ra=pose(id,bones,a,"a");var b=frame(age+11);b.calm=true;calm+=distance(ra,pose(id,bones,b,"b"));
            }
            assertTrue(lively>.5F,id+" stands frozen: "+lively);
            assertTrue(calm<lively*.6F,id+" is not calmed by reduced motion: "+calm+" against "+lively);
            // As pernas de quem anda o carregam; os dois sem pernas se inclinam para onde vão.
            var still=pose(id,bones,frame(50),"still");var moving=frame(50);moving.walk=1;moving.limb=2.3F;
            assertTrue(distance(still,pose(id,bones,moving,"moving"))>.4F,id+" does not show that it is moving");
            // Movimento reduzido nunca tira o aviso.
            int length=ChampionPoses.ticks(id,ChampionPoses.SIGNATURE_A);
            var rest=frame(120);rest.calm=true;var wound=frame(120).acting(ChampionPoses.SIGNATURE_A,ChampionPoses.WARN-3,length);wound.calm=true;
            assertTrue(distance(pose(id,bones,rest,"rest"),pose(id,bones,wound,"wound"))>1.2F,id+" hides its warning when motion is reduced");
            // Ferido, ele se encolhe.
            var struck=frame(50);struck.hurt=1;assertTrue(distance(still,pose(id,bones,struck,"struck"))>.1F,id+" does not flinch");
        }
    }

    @Test void theBodiesAreToldApartByWhatTheyAreMadeOf()throws Exception{
        var colossus=bones(ChampionPoses.COLOSSUS);var flame=bones(ChampionPoses.FLAME);var guardian=bones(ChampionPoses.GUARDIAN);var gale=bones(ChampionPoses.GALE);
        // Dois andam sobre pernas; o fogo e a tempestade não têm nenhuma.
        assertTrue(colossus.contains("leg_left")&&guardian.contains("leg_left"));assertFalse(flame.contains("leg_left")||gale.contains("leg_left"));
        // O que só cada um carrega: colunas de basalto, línguas de fogo, carapaça com garra e escudo, aros de vento sobre um funil.
        assertTrue(colossus.contains("crag"));assertTrue(flame.containsAll(Set.of("tongue1","tongue4","lick1","back_flame","base")));
        assertTrue(guardian.containsAll(Set.of("shell","claw","pincer","shield","fluke","crest")));assertTrue(gale.containsAll(Set.of("ring1","ring3","funnel4","mantle","plume","blade_right")));
        for(var other:java.util.List.of(flame,guardian,gale))assertFalse(other.contains("crag"));
        for(var other:java.util.List.of(colossus,guardian,gale))assertFalse(other.contains("tongue1"));
        for(var other:java.util.List.of(colossus,flame,gale))assertFalse(other.contains("shell"));
        for(var other:java.util.List.of(colossus,flame,guardian))assertFalse(other.contains("ring1"));
    }

    @Test void theBodyActsThroughTheVeryTicksTheWarningIsDrawn(){
        assertEquals(28,ChampionPoses.WARN);
        assertEquals(java.util.List.of("basalt_colossus","living_flame","tide_guardian","gale_lord"),ChampionPoses.RIGS);
        for(String id:ChampionPoses.RIGS)for(int action:new int[]{ChampionPoses.SIGNATURE_A,ChampionPoses.SIGNATURE_B}){
            int blow=ChampionPoses.blow(id,action),length=ChampionPoses.ticks(id,action);
            // Todo golpe acerta no fim do aviso; só o funil do Senhor da Ventania é lançado antes por uma faixa curta.
            assertEquals(id.equals(ChampionPoses.GALE)&&action==ChampionPoses.SIGNATURE_B?16:ChampionPoses.WARN,blow);
            assertTrue(length>=blow+12&&length<=80,id+" "+action);
        }
        // As ações próprias nunca colidem com as da criatura (1 corpo a corpo, 2 feitiço, 3 alimentação).
        assertEquals(1,ChampionPoses.MELEE);assertEquals(2,ChampionPoses.CAST);
        assertTrue(ChampionPoses.SIGNATURE_A>3&&ChampionPoses.SIGNATURE_B>3&&ChampionPoses.SIGNATURE_A!=ChampionPoses.SIGNATURE_B);
        assertTrue(ChampionPoses.signature(ChampionPoses.SIGNATURE_A)&&ChampionPoses.signature(ChampionPoses.SIGNATURE_B));
        assertFalse(ChampionPoses.signature(0)||ChampionPoses.signature(ChampionPoses.MELEE)||ChampionPoses.signature(ChampionPoses.CAST));
        // As formas de que as poses são feitas.
        assertEquals(0,ChampionPoses.ramp(1,2,6),1e-6);assertEquals(.5F,ChampionPoses.ramp(4,2,6),1e-6);assertEquals(1,ChampionPoses.ramp(9,2,6),1e-6);
        assertEquals(0,ChampionPoses.hump(1,2,4),1e-6);assertEquals(1,ChampionPoses.hump(4,2,4),1e-6);assertEquals(0,ChampionPoses.hump(7,2,4),1e-6);
        assertEquals(0,ChampionPoses.snap(2,2,3),1e-6);assertEquals(1,ChampionPoses.snap(5,2,3),1e-6);assertTrue(ChampionPoses.snap(3,2,3)>ChampionPoses.ramp(3,2,5));
    }

    @Test void theLightOfTheBodySwellsWithTheBlowAndHoldsStillWhenMotionIsReduced(){
        for(String id:ChampionPoses.RIGS){
            int low=255,high=0;
            for(float age=0;age<400;age+=3){int a=ChampionPoses.glow(id,0,0,age,.4F,false);low=Math.min(low,a);high=Math.max(high,a);assertTrue(a>=150&&a<=255);}
            assertTrue(high-low>=30,id+" does not breathe");
            for(float age=0;age<60;age+=5)assertEquals(226,ChampionPoses.glow(id,0,0,age,.4F,true));
            for(int action:new int[]{ChampionPoses.SIGNATURE_A,ChampionPoses.SIGNATURE_B}){
                int blow=ChampionPoses.blow(id,action);
                // No golpe o corpo arde o mais forte que pode, também com movimento reduzido; muito depois, volta ao repouso.
                assertTrue(ChampionPoses.glow(id,action,blow,50,.4F,false)>=245);assertEquals(255,ChampionPoses.glow(id,action,blow,50,.4F,true));
                assertEquals(226,ChampionPoses.glow(id,action,blow+20,50,.4F,true));
                int last=0;for(float t=0;t<=blow;t+=2){int a=ChampionPoses.glow(id,action,t,50,.4F,true);assertTrue(a>=last,id+" dims during its warning");last=a;}
            }
            // O corpo a corpo da própria criatura não é ação própria: a luz fica com o sopro.
            assertEquals(226,ChampionPoses.glow(id,ChampionPoses.MELEE,5,50,.4F,true));
        }
    }
}
