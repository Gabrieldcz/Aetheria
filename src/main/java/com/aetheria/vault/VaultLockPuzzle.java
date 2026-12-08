package com.aetheria.vault;

import com.aetheria.Aetheria;
import com.aetheria.puzzle.VaultCombination;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import static net.minecraft.server.command.CommandManager.*;

/** F10: registration of the regional vaults' lock (hidden core, dials, corner marks) and its server QA. */
public final class VaultLockPuzzle {
    public static final Block CORE=Registry.register(Registries.BLOCK,Identifier.of("aetheria","vault_lock_core"),new VaultLockCoreBlock(AbstractBlock.Settings.copy(Blocks.STONE_BRICKS).strength(-1F,3600000F)));
    public static final Block DIAL=Registry.register(Registries.BLOCK,Identifier.of("aetheria","vault_dial"),new VaultDialBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_COPPER).strength(-1F,3600000F)));
    public static final Block GLYPH=Registry.register(Registries.BLOCK,Identifier.of("aetheria","vault_glyph"),new VaultGlyphBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_STONE_BRICKS).strength(-1F,3600000F)));
    public static final BlockEntityType<VaultLockBlockEntity> CORE_BE=Registry.register(Registries.BLOCK_ENTITY_TYPE,Identifier.of("aetheria","vault_lock_core"),BlockEntityType.Builder.create(VaultLockBlockEntity::new,CORE).build(null));

    public static void init(){
        for(var e:new Object[][]{{"vault_lock_core",CORE},{"vault_dial",DIAL},{"vault_glyph",GLYPH}})Registry.register(Registries.ITEM,Identifier.of("aetheria",(String)e[0]),new BlockItem((Block)e[1],new Item.Settings()));
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2))
            .then(literal("puzzleqa").then(literal("vault").then(argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos())
                .executes(c->qa(c.getSource(),net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos"))))))));
    }
    private static int say(ServerCommandSource src,String out){Aetheria.LOGGER.info("[PuzzleQA] {}",out);src.sendFeedback(()->Text.literal(out),false);return out.contains("FAIL")?0:1;}
    /**
     * QA: reads each corner mark's symbol and its candles (which dial it answers) like a player, turns each dial by using
     * it until it shows that symbol, and checks the bars give way. A first pass leaves one dial off to check the bars hold.
     */
    private static int qa(ServerCommandSource src,BlockPos near){
        var w=src.getWorld();var c=VaultLockBlockEntity.near(w,near);if(c==null)return say(src,"vault=FAIL no core");
        c.showNow(w);
        if(!w.getBlockState(c.door(1)).isOf(Blocks.IRON_BARS))return say(src,"vault=FAIL door not barred");
        int[] want=new int[4];boolean[] seen=new boolean[4];
        for(int k=0;k<4;k++){var g=w.getBlockState(c.glyph(k));var cand=w.getBlockState(c.glyph(k).up());
            int dial=VaultLockBlockEntity.dialOf(cand);
            if(!g.isOf(GLYPH)||dial<0)return say(src,"vault=FAIL corner "+k+" "+g+" / "+cand);want[dial]=g.get(VaultGlyphBlock.SYMBOL);seen[dial]=true;}
        for(boolean b:seen)if(!b)return say(src,"vault=FAIL candles do not name all four dials");
        var fake=net.fabricmc.fabric.api.entity.FakePlayer.get(w);int used=0;
        for(int pass=0;pass<2;pass++)for(int k=pass==0?1:0;k<(pass==0?4:1);k++){var b=c.dial(k);
            int now=w.getBlockState(b).get(VaultDialBlock.SYMBOL);
            for(int t=0;t<VaultCombination.turns(now,want[k]);t++){w.getBlockState(b).onUse(w,fake,new net.minecraft.util.hit.BlockHitResult(Vec3d.ofCenter(b),Direction.WEST,b,false));used++;}
            if(pass==0&&k==3){c.check(w);if(c.solved()&&w.getBlockState(c.dial(0)).get(VaultDialBlock.SYMBOL)!=want[0])return say(src,"vault=FAIL opened with a dial off");}}
        c.check(w);
        boolean open=!w.getBlockState(c.door(1)).isOf(Blocks.IRON_BARS)&&!w.getBlockState(c.door(2)).isOf(Blocks.IRON_BARS);
        if(!c.solved()||!open)return say(src,"vault=FAIL solved="+c.solved()+" open="+open);
        return say(src,"vault=PASS want="+java.util.Arrays.toString(want)+" turns="+used+" core="+c.getPos().toShortString()+" facing="+c.getCachedState().get(net.minecraft.state.property.Properties.HORIZONTAL_FACING));
    }
    private VaultLockPuzzle(){}
}
