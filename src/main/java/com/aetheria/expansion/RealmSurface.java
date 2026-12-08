package com.aetheria.expansion;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.YOffset;
import net.minecraft.world.gen.noise.NoiseParametersKeys;
import net.minecraft.world.gen.surfacebuilder.MaterialRules;
import net.minecraft.world.gen.surfacebuilder.MaterialRules.MaterialCondition;
import net.minecraft.world.gen.surfacebuilder.MaterialRules.MaterialRule;
import terrablender.api.SurfaceRuleManager;

import static net.minecraft.world.gen.surfacebuilder.MaterialRules.*;

/**
 * F12: the ground of the realm's own biomes. Until now none was registered, so every one of them got the default
 * grass, dirt and stone: the bone dunes were green and the glacial peak had no ice (seen in F12 QA, see F12-MUNDO.md).
 * TerraBlender looks these up by the biome's namespace; where nothing here matches, vanilla's rules still apply.
 * Modelled on vanilla's rules for the biome each one replaces (EnchantedBiomes.REPLACEMENTS), with a few patches of
 * their own so a forest floor is not all grass.
 */
public final class RealmSurface {
    private RealmSurface(){}

    static RegistryKey<Biome> key(String id){return RegistryKey.of(RegistryKeys.BIOME,Identifier.of("aetheria",id));}
    public static final RegistryKey<Biome> DUNAS=key("dunas_de_ossos"),DESFILADEIRO=key("desfiladeiro_rubro"),CUME=key("cume_glacial"),
            PICO=key("pico_das_tempestades"),CHARCO=key("charco_profundo"),MOONLIT=key("moonlit_forest"),CINDER=key("cinder_forest"),
            MATA=key("mata_fechada"),BOSQUE=key("bosque_da_serpente"),SELVA=key("selva_esmeralda");

    private static MaterialRule b(net.minecraft.block.Block block){return block(block.getDefaultState());}
    private static MaterialRule b(BlockState s){return block(s);}
    private static MaterialCondition noise(double min,double max){return noiseThreshold(NoiseParametersKeys.SURFACE,min,max);}
    /** Dry land only: patches never go under a lake or the sea. */
    private static MaterialCondition dry(){return water(-1,0);}

    public static MaterialRule rules(){
        MaterialRule sand=b(Blocks.SAND),sandstone=b(Blocks.SANDSTONE),snow=b(Blocks.SNOW_BLOCK),packedIce=b(Blocks.PACKED_ICE),
                stone=b(Blocks.STONE),podzol=b(Blocks.PODZOL),coarse=b(Blocks.COARSE_DIRT),mud=b(Blocks.MUD),redSand=b(Blocks.RED_SAND);
        // Bone dunes (desert): sand on top and a few blocks down, sandstone under it.
        MaterialRule dunas=condition(biome(DUNAS),sequence(
                condition(STONE_DEPTH_FLOOR,sand),
                condition(STONE_DEPTH_FLOOR_WITH_SURFACE_DEPTH,sand),
                condition(STONE_DEPTH_FLOOR_WITH_SURFACE_DEPTH_RANGE_6,sandstone)));
        // Red canyon (badlands): red sand on the low floor, banded terracotta on slopes, high ground and through the mesas.
        MaterialRule desfiladeiro=condition(biome(DESFILADEIRO),sequence(
                condition(STONE_DEPTH_FLOOR,sequence(
                        condition(steepSlope(),terracottaBands()),
                        condition(aboveY(YOffset.fixed(86),0),terracottaBands()),
                        condition(dry(),redSand))),
                condition(STONE_DEPTH_FLOOR_WITH_SURFACE_DEPTH,condition(aboveY(YOffset.fixed(63),0),terracottaBands())),
                condition(aboveY(YOffset.fixed(63),0),terracottaBands())));
        // Glacial summit (frozen peaks): packed ice on the steep faces and in patches, ice in thin veins, snow elsewhere.
        MaterialRule cume=condition(biome(CUME),sequence(
                condition(STONE_DEPTH_FLOOR,sequence(
                        condition(steepSlope(),packedIce),
                        condition(noiseThreshold(NoiseParametersKeys.PACKED_ICE,-0.5,0.2),packedIce),
                        condition(noiseThreshold(NoiseParametersKeys.ICE,-0.0625,0.025),b(Blocks.ICE)),
                        snow)),
                condition(STONE_DEPTH_FLOOR_WITH_SURFACE_DEPTH,sequence(condition(steepSlope(),packedIce),snow))));
        // Storm peak (jagged peaks): bare stone where it is steep, snow on the rest.
        MaterialRule pico=condition(biome(PICO),sequence(
                condition(STONE_DEPTH_FLOOR,sequence(condition(steepSlope(),stone),snow)),
                condition(STONE_DEPTH_FLOOR_WITH_SURFACE_DEPTH,sequence(condition(steepSlope(),stone),snow))));
        // Deep marsh (swamp): vanilla's puddles at sea level, and mud in the low ground.
        MaterialRule charco=condition(biome(CHARCO),condition(STONE_DEPTH_FLOOR,sequence(
                condition(aboveY(YOffset.fixed(62),0),condition(not(aboveY(YOffset.fixed(63),0)),
                        condition(noiseThreshold(NoiseParametersKeys.SURFACE_SWAMP,0.0),b(Blocks.WATER)))),
                condition(not(aboveY(YOffset.fixed(65),0)),condition(noise(0.15,1e9),mud)))));
        // Forest floors: patches instead of a lawn.
        MaterialRule forests=condition(STONE_DEPTH_FLOOR,condition(dry(),sequence(
                condition(biome(MOONLIT,MATA),sequence(condition(noise(0.35,1e9),podzol),condition(noise(-1e9,-0.6),coarse))),
                condition(biome(BOSQUE,SELVA),condition(noise(0.45,1e9),podzol)),
                condition(biome(CINDER),sequence(condition(noise(-0.15,1e9),coarse),condition(noise(-1e9,-0.55),b(Blocks.GRAVEL)))))));
        return condition(surface(),sequence(dunas,desfiladeiro,cume,pico,charco,forests));
    }

    /** Called from EnchantedBiomes once TerraBlender is up. */
    public static void register(){SurfaceRuleManager.addSurfaceRules(SurfaceRuleManager.RuleCategory.OVERWORLD,"aetheria",rules());}
}
