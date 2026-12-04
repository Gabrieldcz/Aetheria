package com.aetheria.block;

import com.aetheria.city.CityDiscovery;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

import java.util.function.BiConsumer;

/**
 * Marco rúnico de viagem colocado em toda cidade e em Atlântida.
 * A primeira interação registra a cidade em {@link CityDiscovery}; as seguintes abrem a rede de viagem.
 */
public final class CityWaystoneBlock extends Block {
    /** Gancho definido pelo CityTravel na Fase 2 para abrir a tela completa de viagem rápida. */
    private static volatile BiConsumer<ServerPlayerEntity, String> travelOpener;

    public static void setTravelOpener(BiConsumer<ServerPlayerEntity, String> opener) {
        travelOpener = opener;
    }

    public CityWaystoneBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (!(player instanceof ServerPlayerEntity sp) || !(world instanceof ServerWorld sw)) return ActionResult.PASS;
        String cityId = CityDiscovery.cityAt(sw, pos);
        if (cityId == null) {
            sp.sendMessage(Text.translatable("message.aetheria.waystone.unlinked").formatted(Formatting.GRAY), true);
            return ActionResult.CONSUME;
        }
        boolean newlyFound = CityDiscovery.discover(sp, cityId, true);
        BiConsumer<ServerPlayerEntity, String> opener = travelOpener;
        if (opener != null) {
            opener.accept(sp, cityId);
        } else if (!newlyFound) {
            int count = CityDiscovery.discovered(sp).size();
            sp.sendMessage(Text.translatable("message.aetheria.waystone.ready",
                    CityDiscovery.displayName(cityId), count).formatted(Formatting.AQUA), true);
        }
        return ActionResult.CONSUME;
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        if (random.nextInt(3) != 0) return;
        double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.9;
        double y = pos.getY() + 0.3 + random.nextDouble() * 1.4;
        double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.9;
        world.addParticle(ParticleTypes.ENCHANT, x, y, z, 0.0, 0.04, 0.0);
    }
}
