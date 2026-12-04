package com.aetheria.block;

import com.aetheria.region.Region;
import com.aetheria.trial.PlayerTrialData;
import com.aetheria.trial.TrialDataAttachment;
import com.aetheria.trial.TrialDefinition;
import com.aetheria.trial.Trials;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Optional;

/**
 * Portao do chefe.
 *
 * <p>Abre (remove-se) apenas para quem venceu a Provação da regiao. Nao e aberto por
 * redstone, tempo, item ou proximidade: a unica chave e o estado persistido da provacao.</p>
 */
public class BossDoorBlock extends Block {

    private final Region region;

    public BossDoorBlock(Region region, Settings settings) {
        super(settings);
        this.region = region;
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player,
                              BlockHitResult hit) {
        if (world.isClient() || !(player instanceof ServerPlayerEntity serverPlayer)) {
            return ActionResult.SUCCESS;
        }

        return com.aetheria.dungeon.DungeonService.find(serverPlayer.getServerWorld(), pos)
                .map(core -> core.openBoss(serverPlayer) ? ActionResult.SUCCESS : ActionResult.FAIL)
                .orElseGet(() -> {
                    serverPlayer.sendMessage(Text.translatable("dungeon.aetheria.old_ruin"), false);
                    return ActionResult.FAIL;
                });
    }
}
