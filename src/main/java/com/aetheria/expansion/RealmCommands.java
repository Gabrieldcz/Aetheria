package com.aetheria.expansion;

import com.aetheria.exploration.GuideService;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.registry.*;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.command.CommandManager;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.Map;

public final class RealmCommands {
    public static void init(){
        CommandRegistrationCallback.EVENT.register((dispatcher,registry,env)->{
            var root=CommandManager.literal("aetheria");var realm=CommandManager.literal("reino");
            for(var entry:Map.of("prisma","astral_sanctum","luar","moon_archive","cinzas","cinder_citadel","mares","tidal_sanctum").entrySet())realm.then(CommandManager.literal(entry.getKey()).executes(ctx->{
                var player=ctx.getSource().getPlayerOrThrow();var world=player.getServerWorld();
                if(world.getRegistryKey()!=net.minecraft.world.World.OVERWORLD){player.sendMessage(Text.translatable("message.aetheria.realm.overworld_only"),false);return 0;}
                var pos=world.locateStructure(TagKey.of(RegistryKeys.STRUCTURE,Identifier.of("aetheria",entry.getValue())),player.getBlockPos(),8,false);
                if(pos==null){player.sendMessage(Text.translatable("message.aetheria.realm.none_found"),false);return 0;}
                var startPos=pos;boolean entrance=false;
                for(var start:world.getChunk(startPos).getStructureStarts().values()){
                    if(!Identifier.of("aetheria",entry.getValue()).equals(world.getRegistryManager().get(RegistryKeys.STRUCTURE).getId(start.getStructure())))continue;
                    for(var piece:start.getChildren())if(piece instanceof net.minecraft.structure.PoolStructurePiece pool){
                        pos=pool.getPos().add(net.minecraft.structure.StructureTemplate.transformAround(entry.getValue().equals("tidal_sanctum")?new net.minecraft.util.math.BlockPos(32,6,0):new net.minecraft.util.math.BlockPos(24,12,0),net.minecraft.util.BlockMirror.NONE,pool.getRotation(),net.minecraft.util.math.BlockPos.ORIGIN));entrance=true;break;
                    }
                }
                if(!entrance)pos=world.getTopPosition(net.minecraft.world.Heightmap.Type.WORLD_SURFACE,startPos);
                if(!GuideService.giveCompass(player,pos))return 0;player.sendMessage(Text.translatable("message.aetheria.realm.route",pos.toShortString()),false);return 1;
            }));
            dispatcher.register(root.then(realm));
        });
    }
    private RealmCommands(){}
}
