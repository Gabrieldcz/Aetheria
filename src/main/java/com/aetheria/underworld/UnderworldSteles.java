package com.aetheria.underworld;

import com.aetheria.util.UnderworldRules;
import net.minecraft.block.*;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * Shared Lore Steles and Rematch Tier preview helpers for Asphodel Citadel, Tartarus Pit, and Mount Olympus.
 */
public final class UnderworldSteles {
    public record RematchPreview(int tier, int hpBonusPct, int dmgBonusPct, int bonusRolls, boolean hasTierCache) {
    }

    /** Pure calculation of the next rematch tier (1..5), boss strength scaling, and reward tier preview. */
    public static RematchPreview preview(int defeats) {
        int tier = Math.clamp(Math.max(1, defeats), 1, 5);
        int hpPct = (int) Math.round((UnderworldRules.rematchHealth(tier) - 1.0) * 100.0);
        int dmgPct = (int) Math.round((UnderworldRules.rematchDamage(tier) - 1.0F) * 100.0);
        int rolls = UnderworldRules.rematchBonusRolls(tier);
        return new RematchPreview(tier, hpPct, dmgPct, rolls, tier >= 3);
    }

    /** Places an idempotent waxed lore stele with translated 4-line text (skips if chunk unloaded or sign already present). */
    public static void ensureStele(ServerWorld w, BlockPos pos, Block signBlock, int rotation, String keyPrefix) {
        if (w == null || pos == null || !w.isChunkLoaded(pos)) return;
        if (w.getBlockState(pos).getBlock() instanceof AbstractSignBlock) return;
        if (w.getBlockState(pos.down()).getCollisionShape(w, pos.down()).isEmpty()) return;
        w.setBlockState(pos, signBlock.getDefaultState().with(SignBlock.ROTATION, Math.floorMod(rotation, 16)), Block.NOTIFY_ALL);
        if (w.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            SignText text = new SignText()
                    .withMessage(0, Text.translatable(keyPrefix + ".0"))
                    .withMessage(1, Text.translatable(keyPrefix + ".1"))
                    .withMessage(2, Text.translatable(keyPrefix + ".2"))
                    .withMessage(3, Text.translatable(keyPrefix + ".3"))
                    .withGlowing(true);
            sign.setText(text, true);
            sign.setWaxed(true);
            sign.markDirty();
        }
    }

    private UnderworldSteles() {
    }
}
