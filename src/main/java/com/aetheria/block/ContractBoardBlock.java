package com.aetheria.block;

import com.aetheria.city.CapitalCity;
import com.aetheria.city.CityDefense;
import com.aetheria.city.CityDiscovery;
import com.aetheria.exploration.VillageContracts;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/**
 * Quadro de Contratos físico colocado na praça de toda cidade.
 * Clicar com o botão direito abre a tela de contratos da guilda (ou contratos da Coroa em Valcoroa)
 * e mostra a gratidão/reputação atual do jogador naquela cidade.
 */
public final class ContractBoardBlock extends HorizontalFacingBlock {
    public static final MapCodec<ContractBoardBlock> CODEC = createCodec(ContractBoardBlock::new);

    public ContractBoardBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalFacingBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (!(player instanceof ServerPlayerEntity sp) || !(world instanceof ServerWorld sw)) return ActionResult.PASS;
        String cityId = CityDiscovery.cityAt(sw, pos);
        boolean capital = CapitalCity.ID.equals(cityId) || VillageContracts.inCapital(sp);
        if (cityId != null) {
            int gratitude = CityDefense.gratitude(sw, cityId, sp.getUuid());
            var rank = com.aetheria.city.CityReputation.Rank.of(gratitude);
            sp.sendMessage(Text.translatable("message.aetheria.contract_board.reputation_rank",
                    CityDiscovery.displayName(cityId), Text.translatable(rank.translationKey), gratitude).formatted(rank.color), true);
        }
        sw.playSound(null, pos, SoundEvents.ITEM_BOOK_PAGE_TURN, SoundCategory.BLOCKS, 0.85F, 1.0F);
        VillageContracts.openBoard(sp, capital ? "capital" : "village");
        return ActionResult.CONSUME;
    }
}
