package com.aetheria.worldcontent;

import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.gen.structure.Structure;
import java.util.List;
import java.util.function.IntPredicate;

/** Amostragem de água constante em cinco colunas, antes da adaptação ao terreno ou da colocação. */
public final class RegionalDrySite {
    private static final java.util.regex.Pattern WET=java.util.regex.Pattern.compile("regional/(?:ocean|caves|nether|end)_.*");
    public static boolean applies(Identifier pool) {
        return pool!=null && pool.getNamespace().equals("aetheria")
                && pool.getPath().startsWith("regional/")
                && !WET.matcher(pool.getPath()).matches();
    }
    public static List<BlockPos> samplePoints(BlockBox b) {
        // Um orçamento fixo, independente da área ocupada. Não acrescente uma
        // varredura de perímetro: a varredura de densidade anterior, sem limite, piorou o desempenho do locate.
        return List.of(new BlockPos(b.getMinX(),0,b.getMinZ()),new BlockPos(b.getMinX(),0,b.getMaxZ()),
                new BlockPos(b.getMaxX(),0,b.getMinZ()),new BlockPos(b.getMaxX(),0,b.getMaxZ()),
                new BlockPos(b.getCenter().getX(),0,b.getCenter().getZ()));
    }
    public static boolean dryBetween(int bottom,int top,IntPredicate fluid) {
        for(int y=bottom;y<=top;y++)if(fluid.test(y))return false;
        return true;
    }
    public static boolean accepts(Structure.Context context,BlockBox b) {
        int bottom=Math.max(context.world().getBottomY(),b.getMinY()-1);
        int top=Math.min(context.world().getTopY()-1,b.getMaxY()+2);
        int alignedBottom=Math.floorDiv(bottom,16)*16;
        int alignedTop=(Math.floorDiv(top,16)+1)*16;
        var range=HeightLimitView.create(alignedBottom,alignedTop-alignedBottom);
        for(var p:samplePoints(b)) {
            var column=context.chunkGenerator().getColumnSample(p.getX(),p.getZ(),range,context.noiseConfig());
            if(!dryBetween(bottom,top,y->!column.getState(y).getFluidState().isEmpty()))return false;
        }
        return true;
    }
    private RegionalDrySite() {}
}
