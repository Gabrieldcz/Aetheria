package com.aetheria.city;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;

/** F10: a mirror tile of the Seal of the Void's trial (SealTrials, puzzle/VoidMirrors); lean 0 = "/", 1 = "\". */
public final class VoidMirrorBlock extends Block {
    public static final MapCodec<VoidMirrorBlock> CODEC=createCodec(VoidMirrorBlock::new);
    public static final IntProperty LEAN=IntProperty.of("lean",0,1);
    public VoidMirrorBlock(Settings s){super(s);setDefaultState(getDefaultState().with(LEAN,0));}
    @Override protected MapCodec<? extends Block> getCodec(){return CODEC;}
    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> b){b.add(LEAN);}
}
