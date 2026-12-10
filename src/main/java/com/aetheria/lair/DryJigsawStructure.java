package com.aetheria.lair;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.structure.JigsawStructure;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;
import java.util.Optional;

/**
 * F14 (pendência): a jigsaw structure that is never started over water. Seed 20261207 put the Scorpion King's sunken
 * court in a lake; {@link ScorpionLair} drains it once someone comes near, but the lair should not be laid there at all.
 *
 * <p>The plain jigsaw (`jigsaw`, the same fields as a `minecraft:jigsaw` structure) lays the pieces out; then a 5 x 5
 * grid over their footprint, grown by `dry_radius` blocks on every side, is read from the generator's height maps (no
 * chunk is loaded): where the surface (water counted) stands above the floor (water not counted), there is water, and the site is
 * refused. The structure set simply tries its next cell.</p>
 */
public final class DryJigsawStructure extends Structure {
    public static final MapCodec<DryJigsawStructure> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
            JigsawStructure.CODEC.codec().fieldOf("jigsaw").forGetter(s->s.jigsaw),
            Codec.intRange(0,64).fieldOf("dry_radius").forGetter(s->s.radius)
    ).apply(i,DryJigsawStructure::new));
    public static final StructureType<DryJigsawStructure> TYPE=()->CODEC;
    private final JigsawStructure jigsaw;
    private final int radius;

    public DryJigsawStructure(JigsawStructure jigsaw,int radius){
        super(new Config(jigsaw.getValidBiomes(),jigsaw.getStructureSpawns(),jigsaw.getFeatureGenerationStep(),jigsaw.getTerrainAdaptation()));
        this.jigsaw=jigsaw;this.radius=radius;
    }

    @Override protected Optional<StructurePosition> getStructurePosition(Context context){
        // The piece is laid from the chunk's corner in whichever quadrant its rotation turns it to, so the site is
        // known only once the jigsaw has placed it: lay it out here, test its footprint and hand the same pieces on.
        var found=jigsaw.getValidStructurePosition(context);
        if(found.isEmpty())return found;
        var laid=found.get().generate();var b=laid.getBoundingBox();
        int x0=b.getMinX()-radius,x1=b.getMaxX()+radius,z0=b.getMinZ()-radius,z1=b.getMaxZ()+radius;
        for(int i=0;i<=4;i++)for(int k=0;k<=4;k++)
            if(wet(context,x0+(x1-x0)*i/4,z0+(z1-z0)*k/4))return Optional.empty();
        var pieces=laid.toList().pieces();
        return Optional.of(new StructurePosition(found.get().position(),c->pieces.forEach(c::addPiece)));
    }
    /** Water over the ground at (x, z): the surface counting water stands above the floor that does not. */
    static boolean wet(Context c,int x,int z){
        var gen=c.chunkGenerator();
        int surface=gen.getHeightOnGround(x,z,Heightmap.Type.WORLD_SURFACE_WG,c.world(),c.noiseConfig());
        int floor=gen.getHeightOnGround(x,z,Heightmap.Type.OCEAN_FLOOR_WG,c.world(),c.noiseConfig());
        return surface>floor;
    }

    @Override public StructureType<?> getType(){return TYPE;}
}
