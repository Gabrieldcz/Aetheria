package com.aetheria.vault;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;

/** F10: a stone corner mark of a regional vault's lock (VaultLockBlockEntity); its symbol is the answer for one dial. */
public final class VaultGlyphBlock extends Block {
    public static final MapCodec<VaultGlyphBlock> CODEC=createCodec(VaultGlyphBlock::new);
    public static final IntProperty SYMBOL=IntProperty.of("symbol",0,5);
    public VaultGlyphBlock(Settings s){super(s);setDefaultState(getDefaultState().with(SYMBOL,0));}
    @Override protected MapCodec<? extends Block> getCodec(){return CODEC;}
    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> b){b.add(SYMBOL);}
}
