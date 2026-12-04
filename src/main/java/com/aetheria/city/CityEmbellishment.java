package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.entity.ModEntities;
import com.aetheria.entity.TrainingDummyEntity;
import com.aetheria.registry.ModBlocks;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.*;
import net.minecraft.block.entity.HangingSignBlockEntity;
import net.minecraft.block.enums.SlabType;
import net.minecraft.command.CommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;

import java.util.List;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * Passada de melhoria de cidade, versionada e idempotente, que enriquece tanto as cidades recém-geradas quanto as já existentes
 * (Limiar, Vidral, Forjaluto, Maré-Vela e Valcoroa) com:
 * - Quadros de Contratos físicos e interativos em todas as praças
 * - Pedras de Passagem rúnicas da cidade ligadas à rede de viagem rápida
 * - Pátios de Treino da Guarda com alvos {@link TrainingDummyEntity} imortais
 * - Marcos arquitetônicos exclusivos de cada cidade e detalhes de rua.
 */
public final class CityEmbellishment {
    public static final int VERSION = 1;
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.SKIP_DROPS | Block.FORCE_STATE;
    private static final List<String> ALL_CITIES = List.of("limiar", "vidral", "forjaluto", "mare_vela", CapitalCity.ID);

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) ->
                dispatcher.register(literal("aetheria").requires(s -> s.hasPermissionLevel(2))
                        .then(literal("city")
                                .then(literal("embellish").then(argument("id", StringArgumentType.word())
                                        .suggests((c, b) -> CommandSource.suggestMatching(ALL_CITIES, b))
                                        .executes(c -> {
                                            var w = c.getSource().getServer().getOverworld();
                                            String id = StringArgumentType.getString(c, "id");
                                            var r = CityWorldState.get(w).cities.get(id);
                                            if (r == null || !r.built()) return 0;
                                            apply(w, r);
                                            return 1;
                                        })))
                                .then(literal("dummy").executes(c -> {
                                    var p = c.getSource().getPlayerOrThrow();
                                    var w = p.getServerWorld();
                                    var d = ModEntities.TRAINING_DUMMY.create(w);
                                    if (d == null) return 0;
                                    d.refreshPositionAndAngles(p.getX(), p.getY(), p.getZ(), p.getYaw() + 180.0F, 0);
                                    w.spawnEntity(d);
                                    return 1;
                                })))));
    }

    /** Garante que esta cidade construída tenha seus marcos, interativos e bonecos de treino. */
    public static void ensure(ServerWorld w, CityRegion r) {
        if (r == null || !r.built()) return;
        var state = CityWorldState.get(w);
        if (state.embellish.getOrDefault(r.id(), 0) < VERSION) {
            if (!plazaLoaded(w, r)) return;
            apply(w, r);
        }
        ensureDummies(w, r);
        ensureServiceNpcs(w, r);
    }

    private static boolean plazaLoaded(ServerWorld w, CityRegion r) {
        int span = r.id().equals(CapitalCity.ID) ? 32 : 24;
        for (int cx = (r.x() - span) >> 4; cx <= (r.x() + span) >> 4; cx++) {
            for (int cz = (r.z() - span) >> 4; cz <= (r.z() + span) >> 4; cz++) {
                if (!w.isChunkLoaded(cx, cz)) return false;
            }
        }
        return true;
    }

    /** Aplica todos os enfeites da cidade de forma idempotente (seguro rodar de novo). */
    public static void apply(ServerWorld w, CityRegion r) {
        if (r.id().equals(CapitalCity.ID)) {
            applyCapital(w, r);
        } else {
            applyRegional(w, r);
        }
        ensureDummies(w, r);
        ensureServiceNpcs(w, r);
        var state = CityWorldState.get(w);
        state.embellish.put(r.id(), VERSION);
        state.markDirty();
        Aetheria.LOGGER.info("[City] embellishment v{} applied to {}", VERSION, r.id());
    }

    // ---------------------------------------------------------------- peças interativas compartilhadas

    /** Quiosque do quadro de contratos: postes do toldo, bloco interativo próprio, lanterna pendurada e placa. */
    private static void contractBoard(ServerWorld w, CityRegion r, int cx, int cz, Direction facing, Block woolA, Block woolB, Block fence) {
        // Primeiro limpa uma pequena área 3x4 acima do piso
        for (int dx = -1; dx <= 1; dx++) {
            for (int y = 1; y <= 4; y++) {
                set(w, r, cx + dx, y, cz, Blocks.AIR.getDefaultState());
            }
        }
        set(w, r, cx, 0, cz, Blocks.POLISHED_ANDESITE.getDefaultState());
        set(w, r, cx - 1, 0, cz, Blocks.POLISHED_ANDESITE.getDefaultState());
        set(w, r, cx + 1, 0, cz, Blocks.POLISHED_ANDESITE.getDefaultState());
        // Postes laterais
        for (int y = 1; y <= 3; y++) {
            set(w, r, cx - 1, y, cz, fence.getDefaultState());
            set(w, r, cx + 1, y, cz, fence.getDefaultState());
        }
        // Bloco do quadro interativo no centro (y=1 e y=2, fáceis de clicar)
        set(w, r, cx, 1, cz, Blocks.CHISELED_STONE_BRICKS.getDefaultState());
        set(w, r, cx, 2, cz, ModBlocks.CONTRACT_BOARD.getDefaultState().with(HorizontalFacingBlock.FACING, facing));
        // Cobertura de toldo listrado
        set(w, r, cx - 1, 4, cz, woolA.getDefaultState());
        set(w, r, cx, 4, cz, woolB.getDefaultState());
        set(w, r, cx + 1, 4, cz, woolA.getDefaultState());
        set(w, r, cx, 3, cz, Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, true));
    }

    /** Obelisco da Pedra de Passagem da cidade sobre um estrado lavrado 3x3 com um cristal brilhante no topo. */
    private static void waystone(ServerWorld w, CityRegion r, int cx, int cz, Block plinth, Block accent, Block glow) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                set(w, r, cx + dx, 0, cz + dz, (dx == 0 && dz == 0) ? accent.getDefaultState() : plinth.getDefaultState());
                for (int y = 1; y <= 4; y++) set(w, r, cx + dx, y, cz + dz, Blocks.AIR.getDefaultState());
            }
        }
        // Pilares baixos nos cantos
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                set(w, r, cx + sx, 1, cz + sz, Blocks.STONE_BRICK_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.BOTTOM));
            }
        }
        // Núcleo interativo do obelisco (y=1 e y=2, ambos clicáveis)
        set(w, r, cx, 1, cz, ModBlocks.CITY_WAYSTONE.getDefaultState());
        set(w, r, cx, 2, cz, ModBlocks.CITY_WAYSTONE.getDefaultState());
        set(w, r, cx, 3, cz, glow.getDefaultState());
        set(w, r, cx, 4, cz, Blocks.STONE_BRICK_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.BOTTOM));
    }

    /** Cenário do pátio de treino da guarda atrás dos dois bonecos de treino. */
    private static void trainingYard(ServerWorld w, CityRegion r, int backX, int z0, int z1, Block fence) {
        for (int z = z0; z <= z1; z++) {
            set(w, r, backX, 0, z, Blocks.COARSE_DIRT.getDefaultState());
            set(w, r, backX, 1, z, fence.getDefaultState());
            set(w, r, backX, 2, z, Blocks.AIR.getDefaultState());
        }
        set(w, r, backX, 1, z0, Blocks.HAY_BLOCK.getDefaultState());
        set(w, r, backX, 1, z1, Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING, Direction.UP));
        set(w, r, backX, 2, z1, Blocks.LANTERN.getDefaultState());
        set(w, r, backX, 1, (z0 + z1) / 2, Blocks.TARGET.getDefaultState());
    }

    // ---------------------------------------------------------------- cidades regionais

    private static void applyRegional(ServerWorld w, CityRegion r) {
        var st = CityQuarters.style(r.id());
        Block woolA = CityQuarters.wool(st.color()).getBlock();
        Block woolB = CityQuarters.wool(st.trim()).getBlock();

        // Coordenadas de praça aberta garantidas, conferidas nos 4 NBTs de praça:
        contractBoard(w, r, 5, 13, Direction.NORTH, woolA, woolB, st.fence());
        Block glow = switch (r.id()) {
            case "vidral" -> Blocks.AMETHYST_BLOCK;
            case "forjaluto" -> Blocks.SHROOMLIGHT;
            case "mare_vela" -> Blocks.SEA_LANTERN;
            default -> Blocks.GLOWSTONE;
        };
        waystone(w, r, -8, 13, st.base(), st.baseAlt(), glow);
        trainingYard(w, r, -14, 4, 8, st.fence());

        // Marcos arquitetônicos e floreios visuais próprios de cada cidade
        switch (r.id()) {
            case "limiar" -> embellishLimiar(w, r, st);
            case "vidral" -> embellishVidral(w, r, st);
            case "forjaluto" -> embellishForjaluto(w, r, st);
            case "mare_vela" -> embellishMareVela(w, r, st);
            default -> {}
        }
    }

    private static void embellishLimiar(ServerWorld w, CityRegion r, CityQuarters.Style st) {
        // Estandartes da guarda ladeando o portão sul e a entrada da praça
        for (int sx : new int[]{-4, 4}) {
            if (w.isChunkLoaded((r.x() + sx) >> 4, (r.z() + 63) >> 4)) {
                CityQuarters.banner(w, new BlockPos(r.x() + sx, r.y() + 4, r.z() + 63), st, Direction.NORTH);
                CityQuarters.banner(w, new BlockPos(r.x() + sx, r.y() + 4, r.z() + 65), st, Direction.SOUTH);
            }
        }
        // Marco de rota dentro do portão sul (meio-fio leste)
        if (w.isChunkLoaded((r.x() + 5) >> 4, (r.z() + 56) >> 4)) {
            set(w, r, 5, 1, 56, Blocks.CHISELED_STONE_BRICKS.getDefaultState());
            set(w, r, 5, 2, 56, Blocks.STONE_BRICK_WALL.getDefaultState());
            set(w, r, 5, 3, 56, Blocks.SPRUCE_FENCE.getDefaultState());
            set(w, r, 5, 4, 56, Blocks.LANTERN.getDefaultState());
            set(w, r, 4, 3, 56, Blocks.SPRUCE_WALL_HANGING_SIGN.getDefaultState().with(WallHangingSignBlock.FACING, Direction.SOUTH));
            if (w.getBlockEntity(new BlockPos(r.x() + 4, r.y() + 3, r.z() + 56)) instanceof HangingSignBlockEntity be) {
                var txt = be.getFrontText()
                        .withMessage(0, Text.translatable("sign.aetheria.route.north_vidral"))
                        .withMessage(1, Text.translatable("sign.aetheria.route.south_mare_vela"))
                        .withMessage(2, Text.translatable("sign.aetheria.route.west_valcoroa"));
                be.setText(txt, true);
                be.setText(txt, false);
                be.setWaxed(true);
                be.markDirty();
            }
        }
        // Canteiros de ervas na borda noroeste da praça
        for (int x = -11; x <= -7; x++) {
            set(w, r, x, 0, -14, Blocks.ROOTED_DIRT.getDefaultState());
            set(w, r, x, 1, -14, (x % 2 == 0 ? Blocks.FLOWERING_AZALEA : Blocks.CORNFLOWER).getDefaultState());
        }
        // Estandartes da vigília ladeando a borda norte da praça
        for (int x : new int[]{-5, 5}) {
            set(w, r, x, 1, -14, Blocks.STONE_BRICK_WALL.getDefaultState());
            set(w, r, x, 2, -14, Blocks.SPRUCE_FENCE.getDefaultState());
            set(w, r, x, 3, -14, Blocks.SPRUCE_FENCE.getDefaultState());
            set(w, r, x, 4, -14, CityQuarters.standing(st).with(BannerBlock.ROTATION, 0));
            CityQuarters.arms(w, new BlockPos(r.x() + x, r.y() + 4, r.z() - 14), st);
        }
    }

    private static void embellishVidral(ServerWorld w, CityRegion r, CityQuarters.Style st) {
        // Lanternas de cristal prismático e canteiros de ametista nos quadrantes da praça
        Block[] stained = {Blocks.PURPLE_STAINED_GLASS_PANE, Blocks.CYAN_STAINED_GLASS_PANE, Blocks.MAGENTA_STAINED_GLASS_PANE};
        int[][] corners = {{-9, -8}, {9, -8}, {9, 4}, {-6, 4}};
        for (int i = 0; i < corners.length; i++) {
            int cx = corners[i][0], cz = corners[i][1];
            set(w, r, cx, 0, cz, Blocks.AMETHYST_BLOCK.getDefaultState());
            set(w, r, cx, 1, cz, Blocks.CHISELED_TUFF_BRICKS.getDefaultState());
            set(w, r, cx, 2, cz, Blocks.TUFF_BRICK_WALL.getDefaultState());
            set(w, r, cx, 3, cz, Blocks.SEA_LANTERN.getDefaultState());
            set(w, r, cx, 4, cz, Blocks.AMETHYST_CLUSTER.getDefaultState());
            for (Direction d : Direction.Type.HORIZONTAL) {
                BlockPos adj = new BlockPos(r.x() + cx + d.getOffsetX(), r.y() + 3, r.z() + cz + d.getOffsetZ());
                if (w.getBlockState(adj).isAir()) {
                    w.setBlockState(adj, stained[(i + d.getHorizontal()) % stained.length].getDefaultState(), FLAGS);
                }
            }
        }
        // Nicho de biblioteca ao ar livre na borda leste da praça (estante de leitura do Salão dos Ecos)
        for (int z = -2; z <= 2; z++) {
            set(w, r, 12, 1, z, z == 0 ? Blocks.LECTERN.getDefaultState().with(LecternBlock.FACING, Direction.WEST) : Blocks.BOOKSHELF.getDefaultState());
            if (Math.abs(z) == 2) set(w, r, 12, 2, z, Blocks.LANTERN.getDefaultState());
        }
        // Arco decorativo de tufo entalhado sobre a rua norte da praça (x = -2)
        for (int y = 1; y <= 4; y++) {
            set(w, r, -5, y, -14, Blocks.TUFF_BRICKS.getDefaultState());
            set(w, r, 1, y, -14, Blocks.TUFF_BRICKS.getDefaultState());
        }
        for (int x = -5; x <= 1; x++) set(w, r, x, 5, -14, Blocks.CHISELED_TUFF_BRICKS.getDefaultState());
        set(w, r, -2, 4, -14, Blocks.SOUL_LANTERN.getDefaultState().with(LanternBlock.HANGING, true));
    }

    private static void embellishForjaluto(ServerWorld w, CityRegion r, CityQuarters.Style st) {
        // Tina de têmpera, pilhas de lingotes e bancada de bigorna de ferreiro no nordeste da praça
        for (int x = 6; x <= 10; x++) {
            set(w, r, x, 0, -14, Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
        }
        set(w, r, 6, 1, -14, Blocks.WATER_CAULDRON.getDefaultState().with(LeveledCauldronBlock.LEVEL, 3));
        set(w, r, 7, 1, -14, Blocks.ANVIL.getDefaultState().with(AnvilBlock.FACING, Direction.SOUTH));
        set(w, r, 8, 1, -14, Blocks.GRINDSTONE.getDefaultState());
        set(w, r, 9, 1, -14, Blocks.RAW_IRON_BLOCK.getDefaultState());
        set(w, r, 10, 1, -14, Blocks.BLAST_FURNACE.getDefaultState().with(AbstractFurnaceBlock.FACING, Direction.SOUTH));
        set(w, r, 10, 2, -14, Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
        set(w, r, 10, 3, -14, Blocks.POLISHED_BLACKSTONE_BRICK_WALL.getDefaultState());
        set(w, r, 10, 4, -14, Blocks.CAMPFIRE.getDefaultState().with(CampfireBlock.LIT, true).with(CampfireBlock.SIGNAL_FIRE, false));
        // Lanternas de brasa/almas e estandartes laranja-aço ladeando a praça
        for (int[] p : new int[][]{{-9, -8}, {9, -8}, {9, 4}, {-6, 4}}) {
            set(w, r, p[0], 1, p[1], Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
            set(w, r, p[0], 2, p[1], Blocks.IRON_BARS.getDefaultState());
            set(w, r, p[0], 3, p[1], Blocks.SOUL_LANTERN.getDefaultState());
        }
        // Brasões de aço nos portões norte e sul
        for (int sz : new int[]{-63, 63}) {
            if (w.isChunkLoaded(r.x() >> 4, (r.z() + sz) >> 4)) {
                for (int sx : new int[]{-4, 4}) {
                    CityQuarters.banner(w, new BlockPos(r.x() + sx, r.y() + 4, r.z() + sz), st, sz > 0 ? Direction.NORTH : Direction.SOUTH);
                }
            }
        }
    }

    private static void embellishMareVela(ServerWorld w, CityRegion r, CityQuarters.Style st) {
        // Guirlanda festiva de lanternas penduradas na borda sul da praça ("Praça das Lanternas")
        for (int x = -10; x <= 10; x++) {
            if (x == -10 || x == 10) {
                for (int y = 1; y <= 5; y++) set(w, r, x, y, 8, Blocks.SPRUCE_FENCE.getDefaultState());
            } else {
                set(w, r, x, 5, 8, Blocks.CHAIN.getDefaultState().with(ChainBlock.AXIS, Direction.Axis.X));
                if (Math.floorMod(x, 4) == 0) {
                    set(w, r, x, 4, 8, (x == 0 ? Blocks.SOUL_LANTERN : Blocks.LANTERN).getDefaultState().with(LanternBlock.HANGING, true));
                }
            }
        }
        // Guindaste de madeira do porto sobre o cais abrigado da cidade (z = 25..33)
        if (w.isChunkLoaded((r.x() - 12) >> 4, (r.z() + 26) >> 4)) {
            int cx = -12, cz = 25;
            for (int y = 1; y <= 7; y++) set(w, r, cx, y, cz, Blocks.STRIPPED_SPRUCE_LOG.getDefaultState());
            set(w, r, cx - 1, 1, cz, Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING, Direction.UP));
            set(w, r, cx + 1, 1, cz, Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING, Direction.UP));
            for (int dz = 1; dz <= 4; dz++) {
                set(w, r, cx, 7, cz + dz, Blocks.SPRUCE_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
            }
            for (int y = 4; y <= 6; y++) set(w, r, cx, y, cz + 4, Blocks.CHAIN.getDefaultState());
            set(w, r, cx, 3, cz + 4, Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING, Direction.UP));
            // Esquife de madeira atracado na bacia do cais leste (x = 7..13, z = 28..30)
            for (int x = 7; x <= 13; x++) {
                set(w, r, x, 0, 29, Blocks.SPRUCE_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.BOTTOM));
                if (x >= 8 && x <= 12) {
                    set(w, r, x, 0, 28, Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.SOUTH));
                    set(w, r, x, 0, 30, Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.NORTH));
                }
            }
            set(w, r, 10, 1, 29, Blocks.OAK_FENCE.getDefaultState());
            set(w, r, 10, 2, 29, Blocks.OAK_FENCE.getDefaultState());
            set(w, r, 10, 3, 29, Blocks.WHITE_WOOL.getDefaultState());
            set(w, r, 10, 4, 29, Blocks.LANTERN.getDefaultState());
        }
    }

    // ---------------------------------------------------------------- Valcoroa (capital)

    private static void applyCapital(ServerWorld w, CityRegion r) {
        // Quadro de Contratos Real e Pedra de Passagem Real simétricos na borda sul da grande praça
        contractBoard(w, r, 9, 18, Direction.NORTH, Blocks.BLUE_WOOL, Blocks.YELLOW_WOOL, Blocks.DARK_OAK_FENCE);
        waystone(w, r, -9, 18, Blocks.POLISHED_ANDESITE, Blocks.CHISELED_QUARTZ_BLOCK, Blocks.SEA_LANTERN);
        // Pátio de Treino da Guarda Real na borda leste-norte da praça
        trainingYard(w, r, 20, -12, -8, Blocks.DARK_OAK_FENCE);

        // Estandartes reais azul e dourado e lanternas douradas emoldurando as quatro entradas da praça
        for (int[] p : new int[][]{{-6, -19}, {6, -19}, {-19, -6}, {-19, 6}, {19, -6}, {19, 6}}) {
            set(w, r, p[0], 1, p[1], Blocks.CHISELED_STONE_BRICKS.getDefaultState());
            set(w, r, p[0], 2, p[1], Blocks.QUARTZ_PILLAR.getDefaultState());
            set(w, r, p[0], 3, p[1], Blocks.GOLD_BLOCK.getDefaultState());
            set(w, r, p[0], 4, p[1], Blocks.LANTERN.getDefaultState());
        }
        // Coroas de arco triunfal sobre as quatro portarias principais (quando os chunks estão carregados)
        int R = CapitalCity.R;
        int[][] gates = {{0, -R}, {0, R}, {-R, 0}, {R, 0}};
        for (int[] g : gates) {
            if (!w.isChunkLoaded((r.x() + g[0]) >> 4, (r.z() + g[1]) >> 4)) continue;
            boolean alongZ = g[0] == 0;
            for (int side : new int[]{-5, 5}) {
                int x = alongZ ? side : g[0];
                int z = alongZ ? g[1] : side;
                set(w, r, x, 11, z, Blocks.GOLD_BLOCK.getDefaultState());
                set(w, r, x, 12, z, Blocks.LANTERN.getDefaultState());
            }
            set(w, r, g[0], 11, g[1], Blocks.GOLD_BLOCK.getDefaultState());
            set(w, r, g[0], 12, g[1], Blocks.LIGHTNING_ROD.getDefaultState());
        }
    }

    // ---------------------------------------------------------------- bonecos de treino

    /** Faz spawn ou confere os dois bonecos de treino imortais da cidade sem duplicá-los. */
    public static void ensureDummies(ServerWorld w, CityRegion r) {
        int[][] spots = r.id().equals(CapitalCity.ID)
                ? new int[][]{{18, -11, 90}, {18, -9, 90}}
                : new int[][]{{-12, 5, -90}, {-12, 7, -90}};
        String tag = "aetheria_city_dummy_" + r.id();
        for (int i = 0; i < spots.length; i++) {
            int dx = spots[i][0], dz = spots[i][1];
            float yaw = spots[i][2];
            BlockPos pos = new BlockPos(r.x() + dx, r.y() + 1, r.z() + dz);
            if (!w.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4) || !w.shouldTickEntity(pos)) continue;
            String slotTag = tag + "_" + i;
            var existing = w.getEntitiesByClass(TrainingDummyEntity.class, new Box(pos).expand(4),
                    e -> e.isAlive() && e.getCommandTags().contains(slotTag));
            if (!existing.isEmpty()) continue;
            var dummy = ModEntities.TRAINING_DUMMY.create(w);
            if (dummy == null) continue;
            dummy.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
            dummy.setBodyYaw(yaw);
            dummy.setHeadYaw(yaw);
            dummy.setCity(r.id());
            dummy.addCommandTag(tag);
            dummy.addCommandTag(slotTag);
            w.spawnEntity(dummy);
        }
    }

    /** Faz spawn ou confere os NPCs de serviço próprios da cidade, o Estalajadeiro e o Ferreiro, junto à praça. */
    public static void ensureServiceNpcs(ServerWorld w, CityRegion r) {
        int[][] spots = r.id().equals(CapitalCity.ID)
                ? new int[][]{{14, 17}, {-14, 17}}
                : new int[][]{{8, 10}, {11, 10}};
        String[] shops = {CityServices.INNKEEPER_SHOP, CityServices.BLACKSMITH_SHOP};
        for (int i = 0; i < 2; i++) {
            BlockPos pos = new BlockPos(r.x() + spots[i][0], r.y() + 1, r.z() + spots[i][1]);
            if (!w.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4) || !w.shouldTickEntity(pos)) continue;
            String tag = "aetheria_city_service_" + r.id() + "_" + i;
            var existing = w.getEntitiesByClass(com.aetheria.entity.CitizenEntity.class, new Box(pos).expand(24),
                    e -> e.isAlive() && e.getCommandTags().contains(tag));
            if (!existing.isEmpty()) continue;
            var c = ModEntities.CITIZEN.create(w);
            if (c == null) continue;
            c.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 180.0F, 0.0F);
            c.initialize(w, w.getLocalDifficulty(pos), net.minecraft.entity.SpawnReason.EVENT, null);
            c.setup(1, r.id(), pos);
            c.keepShop(shops[i]);
            c.addCommandTag(tag);
            w.spawnEntity(c);
        }
    }

    private static void set(ServerWorld w, CityRegion r, int dx, int dy, int dz, BlockState state) {
        BlockPos p = new BlockPos(r.x() + dx, r.y() + dy, r.z() + dz);
        if (!w.getBlockState(p).equals(state)) w.setBlockState(p, state, FLAGS);
    }

    private CityEmbellishment() {
    }
}
