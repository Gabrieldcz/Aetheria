package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.atlantis.Atlantis;
import com.aetheria.character.CharacterCatalog;
import com.aetheria.character.CharacterProfile;
import com.aetheria.character.CharacterService;
import com.aetheria.character.ClassCombat;
import com.aetheria.city.*;
import com.aetheria.dragon.Dragons;
import com.aetheria.dragon.ElementalDragonEntity;
import com.aetheria.entity.CitizenEntity;
import com.aetheria.entity.TrainingDummyEntity;
import com.aetheria.exploration.AetheriaAdvancements;
import com.aetheria.exploration.ExplorationMaps;
import com.aetheria.gear.ElementalGear;
import com.aetheria.gear.ElementalInfusion;
import com.aetheria.registry.ModBlocks;
import com.aetheria.registry.ModItems;
import com.aetheria.skills.PlayerSkillData;
import com.aetheria.skills.SkillDataAttachment;
import com.aetheria.social.Clans;
import com.aetheria.underworld.UnderworldSteles;
import com.aetheria.util.ComboRules;
import com.aetheria.util.DragonFlight;
import com.aetheria.util.QaCounters;
import com.aetheria.wildlife.AetherCreatureEntity;
import com.aetheria.worldevents.ElementalChampions;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

import java.util.*;

/**
 * Conjunto isolado de comandos de QA em jogo real ({@code /rodadareiqa ...}) para a Rodada REI (Fases 1â€“7).
 * Registrado SOMENTE com {@code -Daetheria.isolatedQa=true -Daetheria.rodadaReiQa=true} em ambiente de desenvolvimento.
 * Toda verificação registra {@code [RodadaReiQA] PASS|FAIL <name> <detail>}.
 */
public final class RodadaReiQaCommands {
    private static int pass, fail;
    private static UUID activeDragonId;
    private static UUID activeChampionId;

    private static void ok(boolean cond, String label, Object... detail) {
        String tail = detail.length == 0 ? "" : " " + String.join(" ", Arrays.stream(detail).map(String::valueOf).toList());
        if (cond) {
            pass++;
            Aetheria.LOGGER.info("[RodadaReiQA] PASS {}{}", label, tail);
        } else {
            fail++;
            Aetheria.LOGGER.error("[RodadaReiQA] FAIL {}{}", label, tail);
        }
    }

    private static ServerPlayerEntity allyPlayer(ServerPlayerEntity main) {
        for (ServerPlayerEntity p : main.getServer().getPlayerManager().getPlayerList()) {
            if (p != main) return p;
        }
        return null;
    }

    private static void setClass(ServerPlayerEntity p, String vocationId) {
        p.getServer().getCommandManager().executeWithPrefix(p.getCommandSource(), "classqa " + vocationId);
    }

    private static boolean hasAdvancement(ServerPlayerEntity p, String id) {
        var entry = p.getServer().getAdvancementLoader().get(Identifier.of(Aetheria.MOD_ID, "aetheria/" + id));
        return entry != null && p.getAdvancementTracker().getProgress(entry).isDone();
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> {
            var root = CommandManager.literal("rodadareiqa").requires(s -> s.hasPermissionLevel(2));

            root.then(CommandManager.literal("reset").executes(c -> {
                pass = 0;
                fail = 0;
                activeDragonId = null;
                activeChampionId = null;
                QaCounters.clear();
                Aetheria.LOGGER.info("[RodadaReiQA] session reset");
                return 1;
            }));

            // ---- 1. Preparo e checagem da cidade (build, ornamentos, quadro de contratos, waystone, boneco de treino, terreno, catacumbas)
            root.then(CommandManager.literal("city_prep").executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var w = p.getServer().getOverworld();
                var r = CityWorldState.get(w).cities.get("limiar");
                if (r != null && r.built()) {
                    p.teleport(w, r.x() + 0.5, r.y() + 1.0, r.z() + 4.5, Set.of(), 180, 0);
                    // Pré-carrega os chunks da praça de forma síncrona para os ornamentos e cidadãos se inicializarem na hora.
                    for (int cx = (r.x() - 32) >> 4; cx <= (r.x() + 32) >> 4; cx++) {
                        for (int cz = (r.z() - 32) >> 4; cz <= (r.z() + 32) >> 4; cz++) {
                            w.getChunk(cx, cz);
                        }
                    }
                    CityEmbellishment.ensure(w, r);
                    // Garante pelo menos um guarda de serviço em Limiar mesmo antes da cadência de 200 ticks da vida nas ruas.
                    var guards = w.getEntitiesByClass(CitizenEntity.class,
                            new Box(r.x() - 64, r.y() - 10, r.z() - 64, r.x() + 64, r.y() + 20, r.z() + 64),
                            g -> g.isAlive() && g.guard() && g.city().equals("limiar"));
                    if (guards.isEmpty()) {
                        var g = com.aetheria.entity.ModEntities.CITIZEN.create(w);
                        if (g != null) {
                            g.refreshPositionAndAngles(r.x() + 3.5, r.y() + 1.0, r.z() + 4.5, 0, 0);
                            g.setup(0, "limiar", new BlockPos(r.x() + 3, r.y() + 1, r.z() + 4));
                            w.spawnEntity(g);
                        }
                    }
                }
                return 1;
            }));

            root.then(CommandManager.literal("city_check").executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var w = p.getServer().getOverworld();
                var r = CityWorldState.get(w).cities.get("limiar");
                boolean built = r != null && r.built();
                ok(built, "limiarBuilt", "region=" + (r != null ? r.x() + "," + r.y() + "," + r.z() : "null"));
                if (!built) return 0;

                CityEmbellishment.ensure(w, r);
                p.teleport(w, r.x() + 0.5, r.y() + 1.0, r.z() + 4.5, Set.of(), 180, 0);

                boolean hasBoard = false, hasWaystone = false;
                BlockPos waystonePos = null;
                var m = new BlockPos.Mutable();
                for (int dx = -42; dx <= 42; dx++) {
                    for (int dz = -42; dz <= 42; dz++) {
                        for (int dy = -2; dy <= 10; dy++) {
                            var st = w.getBlockState(m.set(r.x() + dx, r.y() + dy, r.z() + dz));
                            if (st.isOf(ModBlocks.CONTRACT_BOARD)) hasBoard = true;
                            if (st.isOf(ModBlocks.CITY_WAYSTONE)) {
                                hasWaystone = true;
                                waystonePos = m.toImmutable();
                            }
                        }
                    }
                }
                ok(hasBoard, "limiarContractBoardPlaced");
                ok(hasWaystone, "limiarWaystonePlaced", "pos=" + waystonePos);

                var dummies = w.getEntitiesByClass(TrainingDummyEntity.class,
                        new Box(r.x() - 48, r.y() - 6, r.z() - 48, r.x() + 48, r.y() + 16, r.z() + 48), Entity::isAlive);
                ok(!dummies.isEmpty(), "limiarTrainingDummyPresent", "count=" + dummies.size());

                // Limpa qualquer fauna natural/folhas caídas, espera assentar e verifica a integridade do terreno
                int terrainDefects = CityTerrain.audit(w, r);
                ok(terrainDefects == 0, "limiarTerrainAuditClean", "defects=" + terrainDefects);

                // Golpeia o Boneco de Treino com Ember Catalyst + Tide Trident para confirmar dano e reação elemental
                if (!dummies.isEmpty()) {
                    var dummy = dummies.getFirst();
                    p.teleport(w, dummy.getX(), dummy.getY(), dummy.getZ() + 2.2, Set.of(), 180, 0);
                    ItemStack staff = new ItemStack(ElementalGear.WEAPONS.get("fire"));
                    ItemStack trident = new ItemStack(ElementalGear.WEAPONS.get("water"));
                    staff.postHit(dummy, p);
                    var reactBefore = ClassCombat.debugReactions().values().stream().mapToInt(Integer::intValue).sum();
                    trident.postHit(dummy, p);
                    var reactAfter = ClassCombat.debugReactions().values().stream().mapToInt(Integer::intValue).sum();
                    boolean dmgHit = dummy.damage(p.getDamageSources().playerAttack(p), 12.0F);
                    ok(dmgHit && dummy.isAlive() && reactAfter > reactBefore, "trainingDummyDamageAndReaction",
                            "alive=" + dummy.isAlive(), "reactionsBefore=" + reactBefore, "reactionsAfter=" + reactAfter);
                }

                // Checagem de Catacumbas + Estela de Lore + Mapa de Exploração
                BlockPos catEntrance = CityCatacombs.entrance(w, "limiar");
                ok(catEntrance != null, "limiarCatacombsGenerated", "entrance=" + catEntrance);
                if (catEntrance != null) {
                    CityCatacombs.ensureLoreStele(w, r);
                    boolean steleFound = false;
                    for (int dx = -12; dx <= 12 && !steleFound; dx++) {
                        for (int dz = -12; dz <= 12 && !steleFound; dz++) {
                            for (int dy = -3; dy <= 6 && !steleFound; dy++) {
                                if (w.getBlockEntity(catEntrance.add(dx, dy, dz)) instanceof SignBlockEntity sign && sign.isWaxed()) {
                                    steleFound = true;
                                }
                            }
                        }
                    }
                    ok(steleFound, "catacombsLoreSteleWaxed");
                }
                return 1;
            }));

            // ---- 2. Economia, Lojas Regionais, Desconto por Reputação, Serviços, Infusão +1/+2/+3, Fiança, Festival, Viagem Rápida
            root.then(CommandManager.literal("economy_services_check").executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var w = p.getServer().getOverworld();
                var r = CityWorldState.get(w).cities.get("limiar");
                if (r == null || !r.built()) {
                    ok(false, "economyPrereqLimiarBuilt");
                    return 0;
                }

                // Lojas Regionais e Mapas de Exploração
                boolean allShopsHaveOffers = true;
                boolean mapsPresent = false;
                for (var kind : List.of(RegionalShops.Kind.LIMIAR_PROVISIONS, RegionalShops.Kind.VIDRAL_SCHOLAR,
                        RegionalShops.Kind.FORJALUTO_FORGE, RegionalShops.Kind.MARE_VELA_CARTOGRAPHER)) {
                    var offers = RegionalShops.offers(w, kind, CityReputation.Rank.OUTSIDER);
                    if (offers.isEmpty()) allShopsHaveOffers = false;
                    for (var o : offers) {
                        if (o.getSellItem().isOf(Items.FILLED_MAP)) mapsPresent = true;
                    }
                }
                var baseOffers = RegionalShops.offers(w, RegionalShops.Kind.LIMIAR_PROVISIONS, CityReputation.Rank.OUTSIDER);
                int basePrice = baseOffers.stream().filter(o -> o.getSellItem().isOf(ModItems.HORN_OF_CALLING))
                        .mapToInt(o -> o.getFirstBuyItem().count()).findFirst().orElse(0);
                // Sobe a reputação para CHAMPION -> verifica o desconto de 30% + advancement
                CityReputation.award(w, "limiar", p, 200);
                var rank = CityReputation.rank(w, "limiar", p.getUuid());
                var champOffers = RegionalShops.offers(w, RegionalShops.Kind.LIMIAR_PROVISIONS, rank);
                int champPrice = champOffers.stream().filter(o -> o.getSellItem().isOf(ModItems.HORN_OF_CALLING))
                        .mapToInt(o -> o.getFirstBuyItem().count()).findFirst().orElse(0);
                ok(allShopsHaveOffers && mapsPresent, "regionalShopsAndExplorerMaps", "maps=" + mapsPresent);
                ok(rank == CityReputation.Rank.CHAMPION && basePrice == 10 && champPrice == 7 && hasAdvancement(p, "city_champion"),
                        "reputationDiscountAndAdvancement", "rank=" + rank, "base=" + basePrice, "champ=" + champPrice);

                // Descanso com o Estalajadeiro ("Bem Descansado")
                p.changeGameMode(GameMode.SURVIVAL);
                p.setHealth(10.0F);
                boolean rested = CityServices.rest(p, "limiar");
                ok(rested && CityServices.isWellRested(p) && p.getHealth() >= p.getMaxHealth() - 0.5F,
                        "innkeeperWellRestedService", "rested=" + rested, "hp=" + p.getHealth());

                // Reparo com o Ferreiro (coloca as esmeraldas no slot 9 do inventário para o setStackInHand nunca sobrescrevê-las!)
                p.getInventory().setStack(9, new ItemStack(Items.EMERALD, 64));
                ItemStack damaged = new ItemStack(Items.DIAMOND_SWORD);
                damaged.setDamage(250);
                p.setStackInHand(Hand.MAIN_HAND, damaged);
                boolean repaired = CityServices.repairHeld(p, "limiar");
                ok(repaired && p.getMainHandStack().getDamage() == 0, "blacksmithRepairService", "dmg=" + p.getMainHandStack().getDamage());

                // Infusão Elemental do Ferreiro +1 -> +2 -> +3 (no sobrevivência, com ingredientes reais consumidos!)
                ItemStack hammer = new ItemStack(ElementalGear.WEAPONS.get("earth"));
                p.setStackInHand(Hand.MAIN_HAND, hammer);
                p.getInventory().setStack(10, new ItemStack(ElementalGear.essence("earth"), 16));
                Item topaz = Registries.ITEM.get(Identifier.of(Aetheria.MOD_ID, "topaz"));
                p.getInventory().setStack(11, new ItemStack(topaz, 10));
                p.getInventory().setStack(12, new ItemStack(Items.ECHO_SHARD, 6));
                p.getInventory().setStack(13, new ItemStack(Items.EMERALD, 64));
                boolean inf1 = CityServices.tryInfuse(p, "limiar");
                boolean inf2 = CityServices.tryInfuse(p, "limiar");
                boolean inf3 = CityServices.tryInfuse(p, "limiar");
                int finalInf = ElementalInfusion.level(p.getMainHandStack());
                ok(inf1 && inf2 && inf3 && finalInf == 3 && hasAdvancement(p, "infuse_max"),
                        "blacksmithInfusionToPlus3", "lv=" + finalInf, "adv=" + hasAdvancement(p, "infuse_max"));

                // Teste de rendição com fiança
                var guards = w.getEntitiesByClass(CitizenEntity.class,
                        new Box(r.x() - 64, r.y() - 10, r.z() - 64, r.x() + 64, r.y() + 20, r.z() + 64),
                        g -> g.isAlive() && g.guard() && g.city().equals("limiar"));
                CitizenEntity guard = guards.isEmpty() ? null : guards.getFirst();
                if (guard != null) {
                    p.getInventory().insertStack(new ItemStack(Items.EMERALD, 32));
                    // 3 ofensas para chegar a HOSTILE
                    CityStreetLife.crime(p, guard);
                    CityWorldState.get(w).ledgers.get("limiar/" + p.getUuid()).last -= 20;
                    CityStreetLife.crime(p, guard);
                    CityWorldState.get(w).ledgers.get("limiar/" + p.getUuid()).last -= 20;
                    CityStreetLife.crime(p, guard);
                    boolean becameWanted = CityStreetLife.wanted(p, "limiar");
                    boolean bailed = CityStreetLife.surrenderBail(p, guard);
                    boolean cleared = !CityStreetLife.wanted(p, "limiar");
                    ok(becameWanted && bailed && cleared, "instantBailSurrender", "wanted=" + becameWanted, "cleared=" + cleared);
                } else {
                    ok(false, "instantBailSurrender", "noGuardFound");
                }

                // Noite de Festival e Agrado Grátis na Estalagem
                boolean festStarted = CityFestivals.startManual(w, "limiar");
                boolean festActive = CityFestivals.active(w, "limiar");
                boolean treatOk = CityFestivals.claimTreat(p, "limiar");
                ok(festStarted && festActive && treatOk && hasAdvancement(p, "festival_night"),
                        "festivalNightAndInnTreat", "active=" + festActive, "treat=" + treatOk);

                // Descoberta e advancement de todas as cidades
                CityDiscovery.discover(p, "limiar", false);
                CityDiscovery.discover(p, "vidral", false);
                CityDiscovery.discover(p, "forjaluto", false);
                CityDiscovery.discover(p, "mare_vela", false);
                CityDiscovery.discover(p, "valcoroa", false);
                ok(hasAdvancement(p, "all_cities"), "allFiveCitiesAdvancement");
                p.changeGameMode(GameMode.CREATIVE);
                return 1;
            }));

            root.then(CommandManager.literal("travel_open").executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var w = p.getServer().getOverworld();
                var r = CityWorldState.get(w).cities.get("limiar");
                if (r != null && r.built()) {
                    p.teleport(w, r.x() + 0.5, r.y() + 1.0, r.z() + 4.5, Set.of(), 180, 0);
                }
                p.changeGameMode(GameMode.CREATIVE);
                CityTravel.open(p, "limiar");
                return 1;
            }));

            root.then(CommandManager.literal("travel_execute").executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var w = p.getServer().getOverworld();
                var limiar = CityWorldState.get(w).cities.get("limiar");
                var vidral = CityWorldState.get(w).cities.get("vidral");
                if (limiar != null && limiar.built() && vidral != null && vidral.built()) {
                    p.changeGameMode(GameMode.CREATIVE);
                    p.teleport(w, limiar.x() + 0.5, limiar.y() + 1.0, limiar.z() + 4.5, Set.of(), 180, 0);
                    boolean moved = CityTravel.handleRequest(p, "vidral");
                    double distToVidral = Math.hypot(p.getX() - vidral.x(), p.getZ() - vidral.z());
                    ok(moved && distToVidral < 32.0, "fastTravelLimiarToVidral",
                            "moved=" + moved, "dist=" + Math.round(distToVidral));
                } else {
                    ok(false, "fastTravelLimiarToVidral", "limiarBuilt=" + (limiar != null && limiar.built()),
                            "vidralBuilt=" + (vidral != null && vidral.built()));
                }
                return 1;
            }));

            // ---- 3. Interior Mobiliado da Ruína do End, Bênção de Atlantis, Estelas do Submundo, Mapas de Explorador
            root.then(CommandManager.literal("structures_realms_check").executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var w = p.getServer().getOverworld();
                var tplOpt = w.getStructureTemplateManager().getTemplate(Identifier.of(Aetheria.MOD_ID, "regional/end_ruin"));
                ok(tplOpt.isPresent(), "endRuinTemplateLoaded");
                if (tplOpt.isPresent()) {
                    var tpl = tplOpt.get();
                    BlockPos origin = new BlockPos(192, 115, 224);
                    var size = tpl.getSize();
                    // Limpa o volume de posicionamento de forma limpa
                    for (int x = -1; x <= size.getX() + 1; x++) {
                        for (int z = -1; z <= size.getZ() + 1; z++) {
                            for (int y = -1; y <= size.getY() + 1; y++) {
                                w.setBlockState(origin.add(x, y, z), y == -1 ? Blocks.END_STONE.getDefaultState() : Blocks.AIR.getDefaultState(), 2);
                            }
                        }
                    }
                    tpl.place(w, origin, origin, new StructurePlacementData(), w.random, 2);
                    int bookshelves = 0, lecterns = 0, crafting = 0, brewing = 0, chests = 0;
                    BlockPos lecternPos = null;
                    for (int x = 0; x < size.getX(); x++) {
                        for (int y = 0; y < size.getY(); y++) {
                            for (int z = 0; z < size.getZ(); z++) {
                                BlockPos bp = origin.add(x, y, z);
                                var st = w.getBlockState(bp);
                                if (st.isOf(Blocks.BOOKSHELF)) bookshelves++;
                                else if (st.isOf(Blocks.LECTERN)) { lecterns++; lecternPos = bp; }
                                else if (st.isOf(Blocks.CRAFTING_TABLE)) crafting++;
                                else if (st.isOf(Blocks.BREWING_STAND)) brewing++;
                                else if (st.isOf(Blocks.CHEST)) chests++;
                            }
                        }
                    }
                    if (lecternPos != null) {
                        BlockPos stand = lecternPos.add(2, 0, 2);
                        for (int dx = -3; dx <= 3; dx++) {
                            for (int dz = -3; dz <= 3; dz++) {
                                if (Math.abs(dx) + Math.abs(dz) < 3) continue;
                                BlockPos cand = lecternPos.add(dx, 0, dz);
                                if (w.isAir(cand) && w.isAir(cand.up()) && !w.isAir(cand.down())) {
                                    stand = cand;
                                    break;
                                }
                            }
                        }
                        double ddx = (lecternPos.getX() + 0.5) - (stand.getX() + 0.5);
                        double ddz = (lecternPos.getZ() + 0.5) - (stand.getZ() + 0.5);
                        float yaw = (float) (Math.toDegrees(Math.atan2(-ddx, ddz)));
                        p.teleport(w, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, Set.of(), yaw, 14);
                    } else {
                        p.teleport(w, origin.getX() + 4.5, origin.getY() + 2.0, origin.getZ() + 7.5, Set.of(), 135, 10);
                    }
                    ok(bookshelves >= 3 && lecterns >= 1 && crafting >= 1 && brewing >= 1 && chests >= 1,
                            "endRuinFurnishedArchiveInWorld",
                            "books=" + bookshelves, "lectern=" + lecterns, "craft=" + crafting, "brew=" + brewing, "chests=" + chests);
                }

                // Bênção do Santuário de Atlantis + prévia das Estelas de Revanche do Submundo + Mapas de Explorador
                boolean shrineOk = Atlantis.shrineBlessing(p);
                var prev3 = UnderworldSteles.preview(3);
                var prev5 = UnderworldSteles.preview(5);
                ItemStack cityMap = ExplorationMaps.createMap(w, "city_vidral", p.getBlockPos());
                ItemStack lairMap = ExplorationMaps.createMap(w, "arena_minotauro", p.getBlockPos());
                ok(shrineOk && p.hasStatusEffect(StatusEffects.CONDUIT_POWER), "atlantisHeartShrineBlessing");
                ok(prev3.tier() == 3 && prev3.hasTierCache() && prev5.tier() == 5 && prev5.hpBonusPct() > prev3.hpBonusPct(),
                        "underworldRematchTiers", "t3=" + prev3.hpBonusPct(), "t5=" + prev5.hpBonusPct());
                ok(!cityMap.isEmpty() && cityMap.isOf(Items.FILLED_MAP) && !lairMap.isEmpty(),
                        "explorationMapsFilledAndNamed", "city=" + cityMap.getName().getString(), "lair=" + lairMap.getName().getString());
                return 1;
            }));

            // ---- 4. Efeitos de Acerto das 4 Inscrições Elementais + Frasco de Convergência Solo no Guerreiro
            root.then(CommandManager.literal("inscriptions_vial_check").executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var w = p.getServer().getOverworld();
                // Plataforma de combate plana e limpa em (200, 115, 200)
                BlockPos base = new BlockPos(200, 115, 200);
                for (int x = -12; x <= 12; x++) {
                    for (int z = -12; z <= 12; z++) {
                        w.setBlockState(base.add(x, -1, z), Blocks.STONE_BRICKS.getDefaultState(), 2);
                        for (int y = 0; y <= 10; y++) w.setBlockState(base.add(x, y, z), Blocks.AIR.getDefaultState(), 2);
                    }
                }
                p.teleport(w, 200.5, 115.0, 200.5, Set.of(), 0, 0);
                var enchReg = w.getRegistryManager().get(RegistryKeys.ENCHANTMENT);

                // Testa cada uma das 4 inscrições num zumbi novo
                String[][] tests = {
                        {"tectonic_edge", "FRACTURED", "hand"},
                        {"ember_brand", "BURN", "hand"},
                        {"undertow", "SOAKED", "hand"},
                        {"zephyr_stride", "WINDSWEPT", "feet"}
                };
                for (String[] t : tests) {
                    ZombieEntity z = EntityType.ZOMBIE.create(w);
                    z.refreshPositionAndAngles(200.5, 115.0, 203.0, 180, 0);
                    z.setAiDisabled(true);
                    z.setOnGround(true);
                    if (t[0].equals("ember_brand")) z.setOnFireFor(8);
                    w.spawnEntity(z);
                    var entry = enchReg.getEntry(RegistryKey.of(RegistryKeys.ENCHANTMENT, Identifier.of(Aetheria.MOD_ID, t[0])));
                    if (t[2].equals("hand")) {
                        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
                        entry.ifPresent(e -> sword.addEnchantment(e, 2));
                        p.setStackInHand(Hand.MAIN_HAND, sword);
                        p.equipStack(EquipmentSlot.FEET, ItemStack.EMPTY);
                    } else {
                        p.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
                        ItemStack boots = new ItemStack(Items.DIAMOND_BOOTS);
                        entry.ifPresent(e -> boots.addEnchantment(e, 2));
                        p.equipStack(EquipmentSlot.FEET, boots);
                        p.setSprinting(true);
                    }
                    z.damage(p.getDamageSources().playerAttack(p), 6.0F);
                    var states = ClassCombat.statesFor(z);
                    boolean matched = states.contains(ComboRules.State.valueOf(t[1]));
                    ok(matched, "inscriptionHit_" + t[0], "states=" + states);
                    z.discard();
                }
                p.equipStack(EquipmentSlot.FEET, ItemStack.EMPTY);
                p.setSprinting(false);

                // Teste do Frasco de Convergência Solo num Guerreiro puro (classe não elemental!)
                setClass(p, "warrior");
                ZombieEntity target = EntityType.ZOMBIE.create(w);
                target.refreshPositionAndAngles(200.5, 115.0, 203.5, 180, 0);
                target.setAiDisabled(true);
                w.spawnEntity(target);
                ItemStack vial = new ItemStack(ElementalGear.CONVERGENCE_VIAL);
                p.setStackInHand(Hand.MAIN_HAND, vial);
                int beforeR = ClassCombat.debugReactions().values().stream().mapToInt(Integer::intValue).sum();
                vial.use(w, p, Hand.MAIN_HAND);
                p.getItemCooldownManager().remove(ElementalGear.CONVERGENCE_VIAL);
                vial.use(w, p, Hand.MAIN_HAND);
                int afterR = ClassCombat.debugReactions().values().stream().mapToInt(Integer::intValue).sum();
                ok(afterR > beforeR, "convergenceVialSoloReactionOnWarrior", "before=" + beforeR, "after=" + afterR);
                target.discard();
                return 1;
            }));

            // ---- 5. Clã 2.0 com um 2º cliente REAL (AetheriaAlly) + Fogo Amigo + PartyHud + Crédito Compartilhado
            root.then(CommandManager.literal("clan_setup").executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var ally = allyPlayer(p);
                ok(ally != null, "secondRealClientConnected", "ally=" + (ally == null ? "none" : ally.getName().getString()));
                if (ally == null) return 0;

                var w = p.getServer().getOverworld();
                p.teleport(w, 200.5, 115.0, 200.5, Set.of(), 0, 0);
                ally.teleport(w, 200.5, 115.0, 204.5, Set.of(), 180, 0);
                ally.changeGameMode(GameMode.SURVIVAL);
                ally.setHealth(ally.getMaxHealth());
                setClass(p, "pyromancer");
                setClass(ally, "hydromancer");

                // Cria o clã pelo fluxo real do servidor + adiciona o aliado (os comandos reais /cla lema, /cla cor, /c rodam em seguida pelo cliente!)
                Clans.force(p.getServer(), "Vanguarda", p, ally);
                AetheriaAdvancements.grant(p, "found_clan");
                return 1;
            }));

            // The absolute zero's tremor with two real players side by side (AETHERIA_QA_REI=shake).
            root.then(CommandManager.literal("shake_prep").executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var ally = allyPlayer(p);
                if (ally == null) { ok(false, "shakePrep", "allyOffline"); return 0; }
                var w = p.getServer().getOverworld();
                setClass(p, "cryomancer");
                for (var at : BlockPos.iterate(194, 114, 194, 206, 114, 206)) w.setBlockState(at, Blocks.STONE.getDefaultState(), 2);
                ally.changeGameMode(GameMode.CREATIVE);
                p.teleport(w, 200.5, 115.0, 200.5, Set.of(), 0, 0);
                ally.teleport(w, 200.5, 115.0, 203.5, Set.of(), 180, 0);
                return 1;
            }));
            root.then(CommandManager.literal("shake_cast").then(CommandManager.argument("who", StringArgumentType.word()).executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var ally = allyPlayer(p);
                if (ally == null) { ok(false, "shakeCast", "allyOffline"); return 0; }
                String who = StringArgumentType.getString(c, "who");
                var spell = CharacterCatalog.vocation("cryomancer").skills().stream().filter(a -> a.effect().equals("absolutezero")).findFirst().orElseThrow();
                var result = ClassCombat.cast(p, spell, p.getServerWorld().getTime());
                ok(result == com.aetheria.skills.SkillService.CastResult.OK, "shakeCast", "who=" + who, "allied=" + Clans.allied(p, ally),
                        "distance=" + String.format(Locale.ROOT, "%.1f", p.distanceTo(ally)), "result=" + result);
                return 1;
            })));

            root.then(CommandManager.literal("aegis_prep").executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var ally = allyPlayer(p);
                if (ally == null) { ok(false, "aegisPrep", "allyOffline"); return 0; }
                var w = p.getServer().getOverworld();
                setClass(p, "paladin");
                ally.clearStatusEffects();
                ally.setAbsorptionAmount(0);
                p.teleport(w, 200.5, 115.0, 200.5, Set.of(), 0, 0);
                ally.teleport(w, 200.5, 115.0, 203.5, Set.of(), 180, 0);
                return 1;
            }));
            root.then(CommandManager.literal("aegis_cast").executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var spell = CharacterCatalog.vocation("paladin").skills().stream().filter(a -> a.effect().equals("guard")).findFirst().orElseThrow();
                var result = ClassCombat.cast(p, spell, p.getServerWorld().getTime());
                ok(result == com.aetheria.skills.SkillService.CastResult.OK, "aegisCast", "result=" + result);
                return 1;
            }));
            root.then(CommandManager.literal("aegis_state").then(CommandManager.argument("who", StringArgumentType.word()).executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var ally = allyPlayer(p);
                if (ally == null) { ok(false, "aegisState", "allyOffline"); return 0; }
                String who = StringArgumentType.getString(c, "who");
                boolean allied = who.equals("clanmates");
                var shield = ally.getStatusEffect(StatusEffects.RESISTANCE);
                boolean got = shield != null && ally.getAbsorptionAmount() > 0;
                ok(p.hasStatusEffect(StatusEffects.RESISTANCE) && Clans.allied(p, ally) == allied && got == allied, "aegisShieldsOnlyAllies", "who=" + who,
                        "resistance=" + (shield == null ? "none" : shield.getAmplifier() + 1), "absorption=" + ally.getAbsorptionAmount(),
                        "distance=" + String.format(Locale.ROOT, "%.1f", p.distanceTo(ally)));
                return 1;
            })));

            root.then(CommandManager.literal("clan_verify").executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var ally = allyPlayer(p);
                var w = p.getServer().getOverworld();
                var s = p.getServer();
                if (ally == null) {
                    ok(false, "clanCreatedMottoAndColor", "allyOffline");
                    return 0;
                }
                boolean allied = Clans.allied(p, ally);
                String motto = Clans.mottoOf(s, "Vanguarda");
                int color = Clans.colorOf(s, "Vanguarda");
                float hpBefore = ally.getHealth();
                ally.damage(p.getDamageSources().playerAttack(p), 8.0F);
                float hpAfter = ally.getHealth();
                var near = Clans.alliesNear(w, p, 32.0);
                ok(allied && "Pelo Reino de Aetheria".equals(motto) && color == Clans.colorByName("azure"),
                        "clanCreatedMottoAndColor", "motto=" + motto, "color=" + Integer.toHexString(color));
                ok(hpAfter == hpBefore && near.size() == 2, "clanFriendlyFireProtectedAndAlliesNear",
                        "hpBefore=" + hpBefore, "hpAfter=" + hpAfter, "near=" + near.size());
                Clans.sendMenu(p);
                return 1;
            }));

            // ---- 6. Combate ao vivo com os 4 Campeões Elementais (verificando AMBAS as Assinaturas A e B + crédito cooperativo de clã!)
            root.then(CommandManager.literal("champion_start").then(CommandManager.argument("el", StringArgumentType.word()).executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var w = p.getServer().getOverworld();
                String el = StringArgumentType.getString(c, "el");
                BlockPos arena = new BlockPos(200, 115, 200);
                for (int x = -12; x <= 12; x++) {
                    for (int z = -12; z <= 12; z++) {
                        w.setBlockState(arena.add(x, -1, z), Blocks.STONE_BRICKS.getDefaultState(), 2);
                        for (int y = 0; y <= 6; y++) w.setBlockState(arena.add(x, y, z), Blocks.AIR.getDefaultState(), 2);
                    }
                }
                p.teleport(w, 200.5, 115.0, 198.5, Set.of(), 0, 0);
                p.changeGameMode(GameMode.SURVIVAL);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 600, 3, true, false, false));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 600, 2, true, false, false));
                var ally = allyPlayer(p);
                if (ally != null) {
                    ally.teleport(w, 208.5, 115.0, 200.5, Set.of(), 90, 0);
                    ally.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 600, 4, true, false, false));
                }
                for (var e : w.getEntitiesByClass(AetherCreatureEntity.class, new Box(170, 105, 170, 230, 135, 230), Entity::isAlive)) {
                    e.discard();
                }
                var elem = ElementalChampions.Element.of(el);
                if (elem == null) {
                    ok(false, "championSpawn_" + el, "unknownElement");
                    return 0;
                }
                // Dá spawn de forma síncrona bem na plataforma de combate e já parte para cima do jogador em sobrevivência!
                var mob = ElementalChampions.spawn(w, new BlockPos(200, 115, 205), elem);
                if (mob != null) {
                    mob.setTarget(p);
                    activeChampionId = mob.getUuid();
                } else {
                    activeChampionId = null;
                    ok(false, "championSpawn_" + el, "spawnReturnedNull");
                }
                return 1;
            })));

            root.then(CommandManager.literal("champion_check").then(CommandManager.argument("el", StringArgumentType.word()).executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var w = p.getServer().getOverworld();
                String el = StringArgumentType.getString(c, "el");
                int sigA = QaCounters.get("champion_" + el + "_a");
                int sigB = QaCounters.get("champion_" + el + "_b");
                ok(sigA >= 1 && sigB >= 1, "championBothSignaturesFired_" + el, "sigA=" + sigA, "sigB=" + sigB);

                var ally = allyPlayer(p);
                int allyEssBefore = ally != null && ElementalGear.essence(el) != null ? ally.getInventory().count(ElementalGear.essence(el)) : 0;
                if (activeChampionId != null && w.getEntity(activeChampionId) instanceof AetherCreatureEntity mob && mob.isAlive()) {
                    mob.damage(p.getDamageSources().playerAttack(p), 5000.0F);
                    if (mob.isAlive()) mob.kill();
                }
                int allyEssAfter = ally != null && ElementalGear.essence(el) != null ? ally.getInventory().count(ElementalGear.essence(el)) : 0;
                if (ally != null && "earth".equals(el)) {
                    ok(allyEssAfter > allyEssBefore, "clanSharedChampionCredit", "before=" + allyEssBefore, "after=" + allyEssAfter);
                }
                if ("air".equals(el)) {
                    ok(hasAdvancement(p, "four_champions"), "fourChampionsAdvancement");
                }
                p.changeGameMode(GameMode.CREATIVE);
                p.clearStatusEffects();
                return 1;
            })));

            // ---- 7. Dragão 2.0: recarga do sopro de sinergia, voo inclinado nas curvas, DragonHud, Horn of Calling
            root.then(CommandManager.literal("dragon_setup").executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var w = p.getServer().getOverworld();
                setClass(p, "pyromancer");
                p.teleport(w, 200.5, 128.0, 200.5, Set.of(), 0, -15);
                var dragon = Dragons.DRAGON.create(w);
                if (dragon == null) {
                    ok(false, "dragonSpawned");
                    return 0;
                }
                dragon.setElement(1); // fogo -> combina com a sinergia do piromante!
                dragon.refreshPositionAndAngles(200.5, 128.0, 200.5, 0, 0);
                w.spawnEntity(dragon);
                dragon.spare(p);
                // Sela pela interação real de selar
                p.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.SADDLE));
                dragon.interact(p, Hand.MAIN_HAND);
                p.startRiding(dragon, true);
                dragon.setVelocity(new Vec3d(0.45, 0.1, 0.45));
                dragon.setYaw(dragon.getYaw() + 18.0F);
                activeDragonId = dragon.getUuid();
                boolean synergy = DragonFlight.elementalSynergy("pyromancer", dragon.elementId());
                int expectedCd = DragonFlight.breathCooldown(synergy);
                ok(dragon.ally() && dragon.saddled() && p.getVehicle() == dragon && synergy && expectedCd == 60 && hasAdvancement(p, "tame_dragon"),
                        "dragonMountedSynergyAndTameAdv", "element=" + dragon.elementId(), "cd=" + expectedCd);
                return 1;
            }));

            root.then(CommandManager.literal("dragon_horn_check").executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                var w = p.getServer().getOverworld();
                p.stopRiding();
                if (activeDragonId == null || !(w.getEntity(activeDragonId) instanceof ElementalDragonEntity dragon)) {
                    ok(false, "hornOfCallingRecallsDragon", "missingDragon");
                    return 0;
                }
                dragon.refreshPositionAndAngles(200.5, 115.0, 200.5, 0, 0);
                p.teleport(w, 245.5, 115.0, 200.5, Set.of(), 90, 0);
                double distBefore = Math.sqrt(dragon.squaredDistanceTo(p));
                ItemStack horn = new ItemStack(ModItems.HORN_OF_CALLING);
                p.setStackInHand(Hand.MAIN_HAND, horn);
                horn.use(w, p, Hand.MAIN_HAND);
                double distAfter = Math.sqrt(dragon.squaredDistanceTo(p));
                ok(distBefore > 35.0 && distAfter < 14.0, "hornOfCallingRecallsDragon",
                        "before=" + Math.round(distBefore), "after=" + Math.round(distAfter));
                dragon.discard();
                return 1;
            }));

            // ---- 8. Checagens observadas no cliente e resumo final
            root.then(CommandManager.literal("client")
                    .then(CommandManager.argument("label", StringArgumentType.word())
                            .then(CommandManager.argument("ok", BoolArgumentType.bool())
                                    .executes(c -> {
                                        ok(BoolArgumentType.getBool(c, "ok"), "client_" + StringArgumentType.getString(c, "label"));
                                        return 1;
                                    }))));

            root.then(CommandManager.literal("finish").executes(c -> {
                Aetheria.LOGGER.info("[RodadaReiQA] COMPLETE {} pass={} fail={}", fail == 0 && pass > 0 ? "PASS" : "FAIL", pass, fail);
                return 1;
            }));

            dispatcher.register(root);
        });
    }

    private RodadaReiQaCommands() {
    }
}

