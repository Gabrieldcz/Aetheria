package com.aetheria.region;

import com.aetheria.Aetheria;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.CommandSource;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/** Comandos de diagnostico das regioes. */
public final class RegionCommand {

    private static final SimpleCommandExceptionType NO_REPORT =
            new SimpleCommandExceptionType(Text.translatable("command.aetheria.region.unavailable"));

    private static final List<String> REGION_IDS =
            Arrays.stream(Region.values()).map(Region::id).toList();

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
        Aetheria.LOGGER.info("[Aetheria] Comandos de regiao registrados.");
    }

    private static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(literal("aetheria")
                .requires(source -> source.hasPermissionLevel(2))
                .then(literal("region")
                        .then(literal("list").executes(RegionCommand::list))
                        .then(literal("check").executes(RegionCommand::check))
                        .then(literal("info")
                                .then(argument("id", StringArgumentType.word())
                                        .suggests((context, builder) -> CommandSource.suggestMatching(REGION_IDS, builder))
                                        .executes(RegionCommand::info)))));
    }

    private static int list(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        BiomeValidator.Report report = BiomeValidator.getLastReport();
        if (report == null) {
            for (Region region : Region.values()) {
                source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                        "%-10s %-12s %s", region.id(), region.dimension(), region.dungeonId())), false);
            }
            return Region.values().length;
        }
        for (Region region : Region.values()) {
            int count = report.byRegion().getOrDefault(region, Set.of()).size();
            source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                    "%-10s %-12s %2d biomas  %s", region.id(), region.dimension(), count, region.dungeonId())), false);
        }
        return Region.values().length;
    }

    private static int check(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerCommandSource source = context.getSource();
        BiomeValidator.Report report = BiomeValidator.inspect(source.getServer());
        RegionCoverage.Report coverage = report.coverage();

        source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                "biomas=%d | associacoes=%d | sem regiao=%d | duplicados=%d | desconhecidos=%d | %s",
                report.knownBiomes(), coverage.totalTagged(), coverage.unmapped().size(),
                coverage.duplicates().size(), coverage.unknown().size(),
                coverage.isHealthy() ? "OK" : "PROBLEMAS")), false);

        if (!coverage.unmapped().isEmpty()) {
            source.sendFeedback(() -> Text.translatable("command.aetheria.region.unmapped", String.join(", ", coverage.unmapped())), false);
        }
        for (Map.Entry<String, List<Region>> duplicate : coverage.duplicates().entrySet()) {
            source.sendFeedback(() -> Text.translatable("command.aetheria.region.duplicate", duplicate.getKey(), String.valueOf(duplicate.getValue())), false);
        }
        if (!coverage.unknown().isEmpty()) {
            source.sendFeedback(() -> Text.translatable("command.aetheria.region.unknown_list", String.join(", ", coverage.unknown())), false);
        }
        return coverage.isHealthy() ? 1 : 0;
    }

    private static int info(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        String id = StringArgumentType.getString(context, "id");
        Region region = Region.byId(id);
        if (region == null) {
            source.sendError(Text.translatable("command.aetheria.region.unknown", id));
            return 0;
        }
        BiomeValidator.Report report = BiomeValidator.getLastReport();
        Set<String> biomes = report == null ? Set.of() : report.byRegion().getOrDefault(region, Set.of());

        source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                "%s | dimensao=%s | dungeon=%s | %d biomas",
                region.id(), region.dimension(), region.dungeonId(), biomes.size())), false);
        source.sendFeedback(() -> Text.literal(String.join(", ", biomes.stream().sorted().toList())), false);
        return biomes.size();
    }

    private RegionCommand() {
    }
}
