package com.aetheria.trial;

import com.aetheria.Aetheria;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.CommandSource;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/** Comandos da Provação de Ondas. */
public final class TrialCommand {

    private static final SimpleCommandExceptionType PLAYER_ONLY =
            new SimpleCommandExceptionType(Text.translatable("command.aetheria.player_only"));

    private static final List<String> TRIAL_IDS = Trials.all().stream().map(TrialDefinition::id).toList();

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
        Aetheria.LOGGER.info("[Aetheria] Comandos de provacao registrados.");
    }

    private static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(literal("aetheria")
                .requires(source -> source.hasPermissionLevel(2))
                .then(literal("trial")
                        .then(literal("list").executes(TrialCommand::list))
                        .then(literal("start")
                                .then(argument("id", StringArgumentType.word())
                                        .suggests((context, builder) -> CommandSource.suggestMatching(TRIAL_IDS, builder))
                                        .executes(TrialCommand::start)))
                        .then(literal("status").executes(TrialCommand::status))
                        .then(literal("reset").executes(TrialCommand::reset))));
    }

    private static int list(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        for (TrialDefinition definition : Trials.all()) {
            source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                    "%-14s %-10s %d ondas, %d mobs",
                    definition.id(), definition.region().id(),
                    definition.waves().size(), definition.totalMobs())), false);
        }
        return Trials.all().size();
    }

    private static int start(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = player(context);
        String trialId = StringArgumentType.getString(context, "id");
        TrialService.StartResult result = TrialService.start(player, trialId);
        Text feedback = switch (result) {
            case OK -> Text.translatable("command.aetheria.trial.started", trialId);
            case UNKNOWN -> Text.translatable("command.aetheria.trial.unknown", trialId);
            case ALREADY_RUNNING -> Text.translatable("message.aetheria.trial.already_running");
            case ALREADY_COMPLETED -> Text.translatable("command.aetheria.trial.already_completed", trialId);
        };
        context.getSource().sendFeedback(() -> feedback, false);
        return result == TrialService.StartResult.OK ? 1 : 0;
    }

    private static int status(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = player(context);
        PlayerTrialData data = TrialDataAttachment.get(player);

        context.getSource().sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                "ativa=%s | onda=%d | mobs vivos=%d | concluidas=%s",
                data.isRunning() ? data.activeTrial() : "-",
                data.waveIndex() + 1, data.mobs().size(), data.completed())), false);
        return data.completed().size();
    }

    private static int reset(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = player(context);
        TrialService.reset(player);
        context.getSource().sendFeedback(() -> Text.translatable("message.aetheria.trial.reset"), true);
        return 1;
    }

    private static ServerPlayerEntity player(CommandContext<ServerCommandSource> context)
            throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayer();
        if (player == null) {
            throw PLAYER_ONLY.create();
        }
        return player;
    }

    private TrialCommand() {
    }
}
