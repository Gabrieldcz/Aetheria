package com.aetheria.character;

import com.aetheria.resources.ResourceService;
import com.aetheria.resources.ResourcesAttachment;
import com.aetheria.stats.StatsService;
import com.aetheria.util.ComboRules;
import com.aetheria.util.LineageRules;
import com.aetheria.worldcontent.ElementalTerrainService;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import java.util.*;

/**
 * Os passivos das seis linhagens que chegaram com as classes elementais. Cada linha das suas descrições é código
 * aqui (ou um atributo definido em {@link #refresh}): nada é só texto decorativo.
 *
 * <ul>
 * <li><b>cinderborn</b> Forjado nas Cinzas: metade do dano de fogo e lava, queima pela metade do tempo, 10% menos dano
 *     de todo tipo no Nether; um golpe de arma ou uma habilidade de fogo tem uma chance em quatro de deixar o alvo Em Chamas.</li>
 * <li><b>terran</b> Terrígeno: com os pés em terra, pedra ou areia: +2 de armadura, +25% de resistência a repulsão e +10% de poder
 *     em habilidades de terra e golpes esmagadores.</li>
 * <li><b>atlantean</b> Atlante: nada muito mais rápido, prende a respiração por muito mais tempo, se recupera devagar na água ou na chuva, +10%
 *     de poder em habilidades de água.</li>
 * <li><b>zephyr</b> Zéfiro: +10% de velocidade de movimento, pulo mais alto, 65% menos dano de queda, +10% de alcance em habilidades de ar e
 *     de mobilidade.</li>
 * <li><b>echoborn</b> Eco-Nascido: disparar qualquer reação elemental devolve 12% da mana máxima (uma vez a cada 3 s);
 *     Wither, Escuridão e Lentidão duram um terço a menos.</li>
 * <li><b>titanborn</b> Titânico: +4 de vida máxima, +15% de resistência a repulsão, +12% de dano em golpes pesados e esmagadores.</li>
 * </ul>
 */
final class Lineages {
    private static final Map<UUID,Long> ECHO=new HashMap<>();
    /** Eco-Nascido: a maior duração restante já encurtada, por debuff, para que cada aplicação seja cortada uma vez. */
    private static final Map<UUID,int[]> SHORTENED=new HashMap<>();
    private static final Set<UUID> GROUNDED=new HashSet<>();
    private static final List<RegistryEntry<StatusEffect>> DEBUFFS=List.of(StatusEffects.WITHER,StatusEffects.DARKNESS,StatusEffects.SLOWNESS);
    private static Identifier id(String path){return Identifier.of("aetheria","lineage/"+path);}
    /** Pés em terra, pedra, ardósia profunda, basalto, areia e afins. */
    static boolean grounded(ServerPlayerEntity p){
        return p.isOnGround()&&ElementalTerrainService.earthen(p.getWorld().getBlockState(p.getSteppingPos()));
    }
    /** Multiplicador sobre o que uma habilidade causa. */
    static float power(ServerPlayerEntity p,String lineage,String effect){
        return LineageRules.NEW.contains(lineage)?LineageRules.power(lineage,effect,lineage.equals("terran")&&grounded(p)):1F;
    }
    static double range(String lineage,String effect,double base){return LineageRules.range(lineage,effect,base);}
    /** Depois que uma habilidade acertou. */
    static void struck(ServerPlayerEntity p,String lineage,String effect,LivingEntity e,long now){
        if(LineageRules.kindles(lineage,effect)&&p.getRandom().nextFloat()<LineageRules.BURN_CHANCE){ClassCombat.state(e,ComboRules.State.BURN,now);e.setOnFireFor(4);}
    }
    /** Depois que um golpe de arma simples acertou. */
    static void weapon(ServerPlayerEntity p,LivingEntity e){
        if(!"cinderborn".equals(CharacterService.get(p).lineage())||p.getRandom().nextFloat()>=LineageRules.BURN_CHANCE||!ClassCombat.enemy(p,e))return;
        ClassCombat.state(e,ComboRules.State.BURN,p.getServerWorld().getTime());e.setOnFireFor(3);
    }
    static float taken(ServerPlayerEntity p,String lineage,DamageSource source,float amount){
        if(!LineageRules.NEW.contains(lineage))return amount;
        return amount*LineageRules.taken(lineage,source.isIn(DamageTypeTags.IS_FIRE),source.isIn(DamageTypeTags.IS_FALL),p.getWorld().getRegistryKey()==World.NETHER);
    }
    /** Uma reação foi disparada por este jogador. */
    static void reacted(ServerPlayerEntity p,long now){
        UUID uuid=p.getUuid();
        if(!"echoborn".equals(CharacterService.get(p).lineage())||now<ECHO.getOrDefault(uuid,0L))return;
        ECHO.put(uuid,now+LineageRules.ECHO_COOLDOWN);
        var res=ResourcesAttachment.get(p);double max=ResourceService.maxMana(p);
        ResourcesAttachment.set(p,res.withMana(res.mana()+max*LineageRules.ECHO_MANA,max));
        AbilityFx.burst(p.getServerWorld(),p.getPos().add(0,1,0),.7,0xC9A2FF);
    }
    /** Os atributos que uma linhagem carrega o tempo todo; chamado junto com o resto dos modificadores do personagem. */
    static void refresh(ServerPlayerEntity p,String lineage){
        StatsService.setModifier(p,EntityAttributes.GENERIC_MOVEMENT_SPEED,id("zephyr"),lineage.equals("zephyr")?LineageRules.ZEPHYR_SPEED:0);
        StatsService.setModifier(p,EntityAttributes.GENERIC_JUMP_STRENGTH,id("zephyr_leap"),lineage.equals("zephyr")?LineageRules.ZEPHYR_JUMP:0);
        StatsService.setModifier(p,EntityAttributes.GENERIC_WATER_MOVEMENT_EFFICIENCY,id("atlantean"),lineage.equals("atlantean")?LineageRules.ATLANTEAN_SWIM:0);
        StatsService.setModifier(p,EntityAttributes.GENERIC_OXYGEN_BONUS,id("atlantean_breath"),lineage.equals("atlantean")?LineageRules.ATLANTEAN_BREATH:0);
        StatsService.setModifier(p,EntityAttributes.GENERIC_MAX_HEALTH,id("titanborn"),lineage.equals("titanborn")?LineageRules.TITAN_HEALTH:0);
        StatsService.setModifier(p,EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,id("titanborn_footing"),lineage.equals("titanborn")?LineageRules.TITAN_FOOTING:0);
        StatsService.setModifier(p,EntityAttributes.GENERIC_BURNING_TIME,id("cinderborn"),lineage.equals("cinderborn")?-.5:0,EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if(!lineage.equals("terran"))unground(p);
    }
    private static void ground(ServerPlayerEntity p){
        if(!GROUNDED.add(p.getUuid()))return;
        temp(p,EntityAttributes.GENERIC_ARMOR,id("terran"),LineageRules.TERRAN_ARMOR);temp(p,EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,id("terran_footing"),LineageRules.TERRAN_FOOTING);
    }
    private static void unground(ServerPlayerEntity p){
        if(!GROUNDED.remove(p.getUuid()))return;
        StatsService.clearModifier(p,EntityAttributes.GENERIC_ARMOR,id("terran"));StatsService.clearModifier(p,EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,id("terran_footing"));
    }
    private static void temp(ServerPlayerEntity p,RegistryEntry<net.minecraft.entity.attribute.EntityAttribute> attribute,Identifier id,double value){
        var inst=p.getAttributeInstance(attribute);if(inst==null)return;
        inst.removeModifier(id);inst.addTemporaryModifier(new EntityAttributeModifier(id,value,EntityAttributeModifier.Operation.ADD_VALUE));
    }
    /** Duas vezes por segundo por jogador: o apoio do Terrígeno, a recuperação do Atlante e as maldições encurtadas do Eco-Nascido. */
    static void tick(MinecraftServer server){
        if(server.getTicks()%10!=0)return;
        for(var p:server.getPlayerManager().getPlayerList()){
            var profile=CharacterService.get(p);if(!profile.chosen())continue;
            switch(profile.lineage()){
                case "terran" -> {if(grounded(p))ground(p);else unground(p);}
                case "atlantean" -> {if(server.getTicks()%40==0&&p.isTouchingWaterOrRain()&&p.getHealth()<p.getMaxHealth()&&p.isAlive())p.heal(LineageRules.ATLANTEAN_MEND);}
                case "echoborn" -> shorten(p);
                default -> {}
            }
        }
    }
    private static void shorten(ServerPlayerEntity p){
        int[] seen=SHORTENED.computeIfAbsent(p.getUuid(),k->new int[DEBUFFS.size()]);
        for(int i=0;i<DEBUFFS.size();i++){
            var effect=p.getStatusEffect(DEBUFFS.get(i));
            if(effect==null||effect.isInfinite()){seen[i]=0;continue;}
            int left=effect.getDuration();
            // Uma duração maior que a última vista é uma aplicação nova: corta um terço dela, uma vez.
            if(left>seen[i]+12&&left>30){
                int cut=Math.round(left*LineageRules.CURSE_KEPT);
                p.removeStatusEffect(DEBUFFS.get(i));
                p.addStatusEffect(new StatusEffectInstance(DEBUFFS.get(i),cut,effect.getAmplifier(),effect.isAmbient(),effect.shouldShowParticles(),effect.shouldShowIcon()));
                left=cut;
            }
            seen[i]=left;
        }
    }
    static void forget(UUID id){ECHO.remove(id);SHORTENED.remove(id);GROUNDED.remove(id);}
    static void clear(){ECHO.clear();SHORTENED.clear();GROUNDED.clear();}
    private Lineages(){}
}
