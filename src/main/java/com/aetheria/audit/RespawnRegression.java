package com.aetheria.audit;
import com.aetheria.Aetheria;
import com.aetheria.character.CharacterService;
import com.aetheria.stats.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.entity.attribute.EntityAttributes;
import java.util.*;
/** Regressão de integração opcional: morte/cópia/respawn reais e snapshots de atributos no servidor. */
public final class RespawnRegression {
    private static Map<String,Object> baseline; private static PlayerStats stats; private static Object profile;
    private static Map<String,Object> attributes(ServerPlayerEntity p){
        Map<String,Object> result=new TreeMap<>();
        for(var a:Registries.ATTRIBUTE.getIndexedEntries()){
            var i=p.getAttributeInstance(a);if(i==null)continue;
            var mods=i.getModifiers().stream().map(m->m.id()+"="+m.value()+":"+m.operation()).sorted().toList();
            result.put(a.getIdAsString(),List.of(i.getBaseValue(),i.getValue(),mods));
        }return result;
    }
    private static void snapshot(ServerPlayerEntity p,String label){
        if(label.startsWith("after-"))p.server.getCommandManager().executeWithPrefix(p.getCommandSource().withLevel(4),"kill @e[type=minecraft:zombie]");
        var attrs=attributes(p);if(label.equals("before-death-0"))baseline=attrs;boolean same=attrs.equals(baseline)&&stats.equals(StatsAttachment.get(p))&&profile.equals(CharacterService.get(p));
        Aetheria.LOGGER.info("[RespawnQA] {} health={} max={} stats={} profile={} attributes={} equalBaseline={}",label,p.getHealth(),p.getMaxHealth(),StatsAttachment.get(p),CharacterService.get(p),new com.google.gson.Gson().toJson(attrs),same);
    }
    public static void init(){CommandRegistrationCallback.EVENT.register((d,r,e)->{
        var root=CommandManager.literal("respawnqa").requires(s->s.hasPermissionLevel(2));
        root.then(CommandManager.literal("setup").executes(c->{var p=c.getSource().getPlayerOrThrow();
            CharacterService.create(p,"warrior","sylvan");
            StatsService.set(p,StatsAttachment.get(p).withStat(StatType.VITALITY,11).withStat(StatType.DEXTERITY,9).withStat(StatType.LUCK,8));
            p.setHealth(p.getMaxHealth());stats=StatsAttachment.get(p);profile=CharacterService.get(p);baseline=attributes(p);
            var m=p.server.getCommandManager();for(String cmd:List.of("fill -22 99 -22 22 99 22 minecraft:stone","tp @s 0.5 100 0.5","spawnpoint @s 0 100 0","gamerule doMobSpawning false","gamerule doDaylightCycle false","time set midnight","gamemode survival"))m.executeWithPrefix(c.getSource(),cmd);
            snapshot(p,"before");return 1;}));
        root.then(CommandManager.literal("snapshot").then(CommandManager.argument("label",StringArgumentType.word()).executes(c->{snapshot(c.getSource().getPlayerOrThrow(),StringArgumentType.getString(c,"label"));return 1;})));
        root.then(CommandManager.literal("death").then(CommandManager.argument("kind",IntegerArgumentType.integer(0,2)).executes(c->{var p=c.getSource().getPlayerOrThrow();int k=IntegerArgumentType.getInteger(c,"kind");snapshot(p,"before-death-"+k);
            String cmd=switch(k){case 0->"summon minecraft:zombie ~ ~ ~ {PersistenceRequired:1b,Attributes:[{Name:\"minecraft:generic.attack_damage\",Base:100.0}]}";case 1->"tp @s 0.5 220 0.5";default->"kill @s";};p.server.getCommandManager().executeWithPrefix(c.getSource(),cmd);if(k==0)p.server.getCommandManager().executeWithPrefix(c.getSource(),"attribute @e[type=minecraft:zombie,limit=1,sort=nearest] minecraft:generic.attack_damage base set 100");return 1;})));
        d.register(root);
    });}
}
