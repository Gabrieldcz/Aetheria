package com.aetheria.client;
import com.aetheria.character.*;
import com.aetheria.network.*;
import net.fabricmc.api.*;
import java.util.*;
@Environment(EnvType.CLIENT)
public final class ClientCharacter {
    private static CharacterSyncPayload state=new CharacterSyncPayload("","",List.of());
    /** Qual dos dois conjuntos de habilidade as quatro teclas lançam agora (0 = I, 1 = II), e quando foi trocado por último. */
    private static int set;private static long swapped=Long.MIN_VALUE;
    public static int set(){return set;}
    public static long swappedAt(){return swapped;}
    public static void swapSet(long now){set=1-set;swapped=now;}
    /** A habilidade na tecla 0-3 do conjunto ativo. */
    public static String active(int key){return state.slots().get(set*CharacterProfile.SET+key);}
    /** Se o conjunto II tem algo: até ter, a barra não mostra etiqueta de conjunto nenhuma. */
    public static boolean secondSetUsed(){for(int i=CharacterProfile.SET;i<CharacterProfile.SLOTS;i++)if(!state.slots().get(i).isEmpty())return true;return false;}
    private static final Map<String,Long> COOLDOWNS=new HashMap<>();private static final Map<String,Integer> TOTALS=new HashMap<>();private static boolean received,prompted;
    public static void update(CharacterSyncPayload p){state=p;received=true;COOLDOWNS.clear();COOLDOWNS.putAll(p.cooldowns());}
    public static boolean chosen(){return CharacterCatalog.vocation(state.vocation())!=null;}
    public static CharacterSyncPayload get(){return state;}
    public static String slot(int i){return state.slots().get(i);}
    public static void cast(SkillCastVisualPayload p){var c=net.minecraft.client.MinecraftClient.getInstance();if(c.player!=null&&c.player.getUuid().equals(p.player())){var a=CharacterCatalog.ability(p.ability());if(a!=null){COOLDOWNS.put(a.id(),p.started()+p.cooldown());TOTALS.put(a.id(),Math.max(1,p.cooldown()));}}CharacterAnimations.cast(p);}
    public static int cooldown(String id,long now){return (int)Math.max(0,COOLDOWNS.getOrDefault(id,0L)-now);}
    /** Fração do último cooldown conhecido que ainda falta, para a varredura da barra de habilidades. */
    public static float cooldownFraction(String id,long now){int left=cooldown(id,now);if(left<=0)return 0;var a=CharacterCatalog.ability(id);int total=TOTALS.getOrDefault(id,a==null?left:a.cooldown());return Math.clamp(left/(float)Math.max(left,total),0,1);}
    public static void tick(net.minecraft.client.MinecraftClient c){if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.ecologySpawnCapture"))return;if(received&&!chosen()&&!prompted&&c.player!=null&&c.player.age>40&&c.currentScreen==null){prompted=true;c.setScreen(new CharacterScreen());}}
    public static void reset(){state=new CharacterSyncPayload("","",List.of());set=0;swapped=Long.MIN_VALUE;received=false;prompted=false;COOLDOWNS.clear();TOTALS.clear();CharacterAnimations.reset();}
    private ClientCharacter(){}
}
