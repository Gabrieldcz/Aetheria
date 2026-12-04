package com.aetheria.dungeon;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.item.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DungeonService {
    private static final Map<UUID, Long> LAST_NOTICE = new ConcurrentHashMap<>();

    private static void warn(ServerPlayerEntity player, String key) {
        long now = player.getServerWorld().getTime();
        Long prev = LAST_NOTICE.get(player.getUuid());
        if (prev != null && now - prev < 60L) return;
        LAST_NOTICE.put(player.getUuid(), now);
        player.sendMessage(Text.translatable(key).formatted(Formatting.GOLD), true);
    }

    public static Optional<DungeonCoreBlockEntity> find(ServerWorld world, BlockPos pos) {
        for (long stored : EchoWorldState.get(world).cores) {
            BlockPos at = BlockPos.fromLong(stored);
            if (at.getSquaredDistance(pos) > 100 * 100 || !world.isChunkLoaded(at)) continue;
            if (world.getBlockEntity(at) instanceof DungeonCoreBlockEntity core && core.contains(pos)) return Optional.of(core);
        }
        return Optional.empty();
    }
    public static boolean locked(ServerPlayerEntity player) {
        return find(player.getServerWorld(), player.getBlockPos()).map(core -> core.locks(player)).orElse(false);
    }
    public static void init() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> LAST_NOTICE.clear());
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, entity) -> {
            if (player.isCreative() || !(world instanceof ServerWorld level) || find(level, pos).isEmpty()) return true;
            if (player instanceof ServerPlayerEntity sp) warn(sp, "dungeon.aetheria.protected");
            return false;
        });
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world instanceof ServerWorld level && !player.isCreative() && player.getStackInHand(hand).getItem() instanceof BlockItem
                    && find(level, hit.getBlockPos()).isPresent()) {
                if (player instanceof ServerPlayerEntity sp) warn(sp, "dungeon.aetheria.protected");
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (player instanceof ServerPlayerEntity serverPlayer && locked(serverPlayer)
                    && (stack.isOf(Items.ENDER_PEARL) || stack.isOf(Items.CHORUS_FRUIT))) {
                warn(serverPlayer, "dungeon.aetheria.teleport_blocked");
                return TypedActionResult.fail(stack);
            }
            return TypedActionResult.pass(stack);
        });
    }
    private DungeonService() { }
}
