package com.aetheria.exploration;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public final class ExplorationCommands {
    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(
                CommandManager.literal("aetheria").then(CommandManager.literal("dungeon").then(CommandManager.literal("locate")
                        .executes(context -> {
                            ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                            var target = GuideService.destination(player.getServerWorld(), player.getBlockPos());
                            if (target == null) { player.sendMessage(Text.translatable("guide.aetheria.not_found"), false); return 0; }
                            if (!GuideService.giveCompass(player, target)) return 0;
                            player.sendMessage(Text.translatable("guide.aetheria.coordinates", target.getX(), target.getY(), target.getZ()), false);
                            return 1;
                        })))));
    }
    private ExplorationCommands() { }
}
