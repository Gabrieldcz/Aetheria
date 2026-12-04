package com.aetheria.audit;

import com.aetheria.Aetheria;
import com.aetheria.arsenal.*;
import com.aetheria.character.*;
import com.aetheria.resources.*;
import com.aetheria.skills.*;
import com.google.gson.GsonBuilder;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.world.*;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;

/** Dois clientes de rede de verdade numa rodada de QA explicitamente isolada. Nunca inicializado no jogo normal. */
public final class ArsenalMultiplayerTest {
    private static int tick,waiting,warmup;
    private static float health;
    private static boolean done;
    private static final Map<String,Object> results=new LinkedHashMap<>();
    private static void check(boolean condition,String reason){if(!condition)throw new IllegalStateException(reason);results.put(reason,"pass");}
    private static void cast(ServerPlayerEntity p,String name){
        var s=Arsenal.SPECS.stream().filter(v->v.id().equals(name)).findFirst().orElseThrow();
        p.setStackInHand(Hand.MAIN_HAND,new ItemStack(Arsenal.ITEMS.get(name)));ResourceService.refill(p);
        SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(s.cooldownGroup(),0));
        check(ArsenalCombat.cast(p,s,Hand.MAIN_HAND),"cast_"+name+"_"+tick);
    }
    public static void init(){ServerTickEvents.END_SERVER_TICK.register(server->{
        if(done)return;
        var first=server.getPlayerManager().getPlayer("AetheriaArsenal");var second=server.getPlayerManager().getPlayer("AetheriaObserver");
        if(first==null||second==null)return;
        // Jogadores recém-conectados têm um período de proteção contra dano vanilla; mede o combate comum depois disso.
        if(tick==0&&warmup++<150)return;
        try{
            var world=first.getServerWorld();
            switch(tick){
                case 0->{
                    check(server.getCurrentPlayerCount()>=2,"two_real_network_clients");
                    // Reinicia o estande de exibição anterior: senão a parede dele cruza a origem do lançamento.
                    for(int x=-14;x<=14;x++)for(int z=-14;z<=14;z++)for(int y=101;y<=106;y++)world.setBlockState(new net.minecraft.util.math.BlockPos(x,y,z),net.minecraft.block.Blocks.AIR.getDefaultState(),3);
                    for(var p:List.of(first,second)){p.changeGameMode(GameMode.SURVIVAL);p.clearStatusEffects();p.getInventory().clear();for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))p.equipStack(slot,ItemStack.EMPTY);p.getHungerManager().setFoodLevel(12);}
                    if(!CharacterService.get(first).chosen())check(CharacterService.create(first,"mage","human"),"mage_creation");
                    if(!CharacterService.get(second).chosen())check(CharacterService.create(second,"warrior","human"),"warrior_creation");
                    first.teleport(world,.5,101,.5,0,0);second.teleport(world,.5,101,4.5,180,0);second.setHealth(second.getMaxHealth());health=second.getHealth();
                    world.getGameRules().get(ArsenalGameRules.FRIENDLY_FIRE).set(false,server);
                    check(!ArsenalCombat.enemy(first,second),"default_ability_pvp_protected");
                }
                case 10->cast(first,"ember_staff");
                case 45->{check(second.getHealth()==health,"no_damage_with_friendly_fire_disabled");world.getGameRules().get(ArsenalGameRules.FRIENDLY_FIRE).set(true,server);check(ArsenalCombat.enemy(first,second),"opt_in_ability_pvp");check(!second.isInvulnerableTo(first.getDamageSources().indirectMagic(first,first)),"remote_player_spawn_grace_expired");check(ArsenalCombat.target(first,first.getEyePos(),first.getRotationVector(),20)==second,"clear_line_to_remote_player");cast(first,"rime_staff");}
                case 80->{check(second.getHealth()<health,"actual_remote_player_damage");second.clearStatusEffects();second.setHealth(second.getMaxHealth());health=second.getHealth();
                    com.aetheria.social.Clans.force(server,"qa_party",first,second);check(!ArsenalCombat.enemy(first,second),"clanmates_protected_even_with_pvp");cast(first,"ember_staff");}
                case 115->{check(second.getHealth()==health,"teammate_untouched_by_cast");first.setHealth(4);second.setHealth(4);second.teleport(world,.5,101,2.5,180,0);cast(first,"briar_staff");}
                case 210->{check(first.getHealth()>=12&&second.getHealth()>=12,"four_real_party_healing_pulses");world.getGameRules().get(GameRules.KEEP_INVENTORY).set(true,server);second.getInventory().clear();second.setStackInHand(Hand.MAIN_HAND,new ItemStack(Arsenal.ITEMS.get("ivy_talisman")));SkillDataAttachment.set(second,SkillDataAttachment.get(second).withCooldown("arsenal:supply",server.getOverworld().getTime()+600));second.damage(second.getDamageSources().outOfWorld(),10000);}
                case 230->{if(!second.isAlive()){if(++waiting<400)return;throw new IllegalStateException("Observer did not respawn through the real client");}
                    check(CharacterService.get(second).vocation().equals("warrior"),"class_preserved_on_actual_death");check(SkillDataAttachment.get(second).remainingCooldown("arsenal:supply",server.getOverworld().getTime())>0,"cooldown_preserved_on_actual_death");
                    int count=0;for(int i=0;i<second.getInventory().size();i++)if(second.getInventory().getStack(i).isOf(Arsenal.ITEMS.get("ivy_talisman")))count+=second.getInventory().getStack(i).getCount();check(count==1,"kept_inventory_not_duplicated");}
                case 240->{
                    var victim=new net.minecraft.entity.mob.PillagerEntity(net.minecraft.entity.EntityType.PILLAGER,world);victim.refreshPositionAndAngles(3.5,101,.5,0,0);victim.setAiDisabled(true);world.spawnEntity(victim);
                    var arrow=new net.minecraft.entity.projectile.ArrowEntity(world,first,new ItemStack(net.minecraft.item.Items.ARROW),new ItemStack(Arsenal.ITEMS.get("rime_bow")));arrow.addCommandTag("aetheria_power_bow_frost");
                    arrow.setAttached(BowPowerOrigin.ORIGIN,new BowPowerOrigin(1000,101,1000,world.getRegistryKey().getValue().toString()));
                    victim.damage(first.getDamageSources().arrow(arrow,first),1);check(!victim.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS),"bow_extra_power_stops_at_displayed_range");
                    BowPowerOrigin.capture(arrow);victim.timeUntilRegen=0;victim.damage(first.getDamageSources().arrow(arrow,first),1);check(victim.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS),"bow_extra_power_works_inside_range");
                    var nbt=new net.minecraft.nbt.NbtCompound();arrow.writeNbt(nbt);var copy=new net.minecraft.entity.projectile.ArrowEntity(world,first,new ItemStack(net.minecraft.item.Items.ARROW),new ItemStack(Arsenal.ITEMS.get("rime_bow")));copy.readNbt(nbt);check(Objects.equals(arrow.getAttached(BowPowerOrigin.ORIGIN),copy.getAttached(BowPowerOrigin.ORIGIN)),"exact_arrow_origin_survives_native_nbt_roundtrip");victim.discard();arrow.discard();copy.discard();
                }
                case 250->{world.getGameRules().get(ArsenalGameRules.FRIENDLY_FIRE).set(false,server);com.aetheria.social.Clans.force(server,null,first,second);ResourceService.refill(first);ResourceService.refill(second);second.changeGameMode(GameMode.CREATIVE);second.teleport(world,-7,102,-7,-50,5);first.changeGameMode(GameMode.CREATIVE);save(false);done=true;Aetheria.LOGGER.info("[ArsenalMPQA] PASS two clients: offensive protection, PvP, party healing, actual death, cooldown and inventory persistence");}
            }
            tick++;
        }catch(Exception e){first.getWorld().getGameRules().get(ArsenalGameRules.FRIENDLY_FIRE).set(false,server);results.put("failure",e.toString());save(true);done=true;Aetheria.LOGGER.error("[ArsenalMPQA] FAIL",e);}
    });}
    private static void save(boolean failed){try{var path=Path.of("../docs/runtime-audit/arsenal-multiplayer-test.json");Files.createDirectories(path.toAbsolutePath().getParent());Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("failed",failed,"assertions",results,"limits",List.of("Two real localhost clients; not an internet latency test.","These tests cover the arsenal. Full 70-ability, boss, save migration and compatibility campaigns remain separate."))),StandardCharsets.UTF_8);}catch(Exception e){throw new RuntimeException(e);}}
    private ArsenalMultiplayerTest() { }
}
