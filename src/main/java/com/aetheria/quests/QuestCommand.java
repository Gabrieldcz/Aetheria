package com.aetheria.quests;

import com.aetheria.Aetheria;
import com.aetheria.skills.SkillDataAttachment;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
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

/** Comandos de missao, incluindo injetor de progresso para testes. */
public final class QuestCommand {

    private static final SimpleCommandExceptionType PLAYER_ONLY =
            new SimpleCommandExceptionType(Text.translatable("command.aetheria.player_only"));

    private static List<String> questIds() { return Quests.all().stream().map(QuestDefinition::id).toList(); }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
        Aetheria.LOGGER.info("[Aetheria] Comandos de missao registrados.");
    }

    private static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(literal("aetheria")
                .requires(source -> source.hasPermissionLevel(2))
                .then(literal("quest")
                        .then(literal("list").executes(QuestCommand::list))
                        .then(literal("start")
                                .then(argument("id", StringArgumentType.word())
                                        .suggests((context, builder) -> CommandSource.suggestMatching(questIds(), builder))
                                        .executes(QuestCommand::start)))
                        .then(literal("claim")
                                .then(argument("id", StringArgumentType.word())
                                        .suggests((context, builder) -> CommandSource.suggestMatching(questIds(), builder))
                                        .executes(QuestCommand::claim)))
                        .then(literal("status").executes(QuestCommand::status))
                        .then(literal("reset").executes(QuestCommand::reset)
                                .then(argument("id", StringArgumentType.word()).suggests((context, builder) -> CommandSource.suggestMatching(questIds(), builder)).executes(QuestCommand::resetOne)))
                        .then(literal("complete").then(argument("id", StringArgumentType.word()).suggests((context, builder) -> CommandSource.suggestMatching(questIds(), builder)).executes(QuestCommand::complete)))
                        .then(literal("activate")
                                .requires(source -> com.aetheria.util.DevelopmentChecks.enabled("aetheria.isolatedQa"))
                                .then(argument("id", StringArgumentType.word())
                                        .suggests((context, builder) -> CommandSource.suggestMatching(questIds(), builder))
                                        .executes(QuestCommand::activate)))
                        .then(literal("grant")
                                .then(argument("id", StringArgumentType.word())
                                        .suggests((context, builder) -> CommandSource.suggestMatching(questIds(), builder))
                                        .executes(QuestCommand::grant)))
                        // Só para QA isolado: os seis tipos de objetivo mais novos como seis quests de um passo ao redor do jogador.
                        .then(literal("qa")
                                .requires(source -> com.aetheria.util.DevelopmentChecks.enabled("aetheria.isolatedQa"))
                                .then(literal("setup").executes(QuestCommand::qaSetup))
                                .then(literal("veteran").executes(QuestCommand::qaVeteran))
                                .then(literal("defend").executes(QuestCommand::qaDefend))
                                .then(literal("observe").executes(QuestCommand::qaObserve))
                                .then(literal("craft").executes(QuestCommand::qaCraft))
                                .then(literal("touch").executes(QuestCommand::qaTouch))
                                .then(literal("report").executes(QuestCommand::qaReport))
                                .then(literal("expect").then(argument("id", StringArgumentType.word()).executes(QuestCommand::qaExpect))))
                        .then(literal("debug")
                                .then(argument("id", StringArgumentType.word())
                                        .suggests((context, builder) -> CommandSource.suggestMatching(questIds(), builder))
                                        .then(argument("objective", IntegerArgumentType.integer(0, 8))
                                                .then(argument("value", IntegerArgumentType.integer(0, 9999))
                                                        .executes(QuestCommand::debug)))))));
    }

    private static int list(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        for (QuestDefinition definition : Quests.all()) {
            source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                    "%-14s t%d <%-20s> %s",
                    definition.id(), definition.tier(),
                    String.join(",", definition.prerequisites()),
                    definition.objectives().get(0).describe())), false);
        }
        return Quests.all().size();
    }

    private static int start(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = player(context);
        String questId = StringArgumentType.getString(context, "id");
        QuestRules.StartResult result = QuestService.start(player, questId);

        Text feedback = switch (result) {
            case OK -> Text.translatable("command.aetheria.quest.started", questId);
            case UNKNOWN -> Text.translatable("command.aetheria.quest.unknown", questId);
            case ALREADY_CLAIMED -> Text.translatable("command.aetheria.quest.already_claimed", questId);
            case ALREADY_ACTIVE -> Text.translatable("command.aetheria.quest.already_active", questId);
            case NOT_AVAILABLE -> Text.translatable("command.aetheria.quest.not_available", questId);
            case TOO_MANY -> Text.translatable("message.aetheria.quest.too_many", QuestTriggers.CONTEXT_LIMIT);
        };
        context.getSource().sendFeedback(() -> feedback, false);
        return result == QuestRules.StartResult.OK ? 1 : 0;
    }

    private static int claim(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = player(context);
        String questId = StringArgumentType.getString(context, "id");
        QuestRules.ClaimResult result = QuestService.claim(player, questId);

        Text feedback = switch (result) {
            case OK -> Text.translatable("command.aetheria.quest.claimed", questId);
            case UNKNOWN -> Text.translatable("command.aetheria.quest.unknown", questId);
            case NOT_ACTIVE -> Text.translatable("command.aetheria.quest.not_active", questId);
            case ALREADY_CLAIMED -> Text.translatable("command.aetheria.quest.already_redeemed", questId);
            case NOT_COMPLETED -> Text.translatable("command.aetheria.quest.not_completed", questId);
            case RECIPIENT_FAR -> QuestService.recipientFar(questId);
        };
        context.getSource().sendFeedback(() -> feedback, false);
        return result == QuestRules.ClaimResult.OK ? 1 : 0;
    }

    private static int status(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = player(context);
        PlayerQuestData data = QuestDataAttachment.get(player);

        context.getSource().sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                "ativas=%s | resgatadas=%s | nivel=%d",
                data.active(), data.claimed(),
                com.aetheria.stats.StatsAttachment.get(player).level())), false);

        for (QuestDefinition definition : Quests.all()) {
            QuestRules.State state = QuestRules.state(definition, data);
            int done = 0;
            int need = 0;
            for (int index = 0; index < definition.objectives().size(); index++) {
                done += QuestRules.objectiveProgress(data, definition, index);
                need += definition.objectives().get(index).count();
            }
            int finalDone = done;
            int finalNeed = need;
            context.getSource().sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                    "  %-14s %-10s %d/%d", definition.id(), state, finalDone, finalNeed)), false);
        }
        return data.claimed().size();
    }

    /** Marca uma missao como resgatada sem passar pelo fluxo. Uso administrativo/teste. */
    /** Só para QA isolado: marca uma quest como ativa sem o NPC que a entrega, para alcançar um passo num mundo descartável. */
    private static int activate(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = player(context);
        var q = Quests.byId(StringArgumentType.getString(context, "id")).orElse(null);
        if (q == null) return 0;
        QuestDataAttachment.set(player, QuestDataAttachment.get(player).withActive(q.id()));
        QuestService.syncToClient(player);
        return 1;
    }

    private static int grant(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = player(context);
        String questId = StringArgumentType.getString(context, "id");
        if (Quests.byId(questId).isEmpty() && !Quests.CAMPAIGN_GATES.contains(questId)) {
            context.getSource().sendError(Text.translatable("command.aetheria.quest.unknown", questId));
            return 0;
        }
        PlayerQuestData data = QuestDataAttachment.get(player);
        QuestDataAttachment.set(player, data.withClaimed(questId).withoutActive(questId));
        QuestService.syncToClient(player);
        context.getSource().sendFeedback(() -> Text.translatable("command.aetheria.quest.granted", questId), true);
        return 1;
    }

    private static int reset(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {        ServerPlayerEntity player = player(context);
        QuestService.reset(player);
        context.getSource().sendFeedback(() -> Text.translatable("command.aetheria.quest.reset_all"), true);
        return 1;
    }

    private static int resetOne(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        var p = player(context); String id = StringArgumentType.getString(context, "id");
        if (Quests.byId(id).isEmpty()) { context.getSource().sendError(Text.translatable("message.aetheria.quest.unknown")); return 0; }
        QuestDataAttachment.set(p, QuestDataAttachment.get(p).resetQuest(id)); QuestService.syncToClient(p);
        context.getSource().sendFeedback(() -> Text.translatable("command.aetheria.quest.restarted", id), false); return 1;
    }
    private static int complete(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        var p = player(context); String id = StringArgumentType.getString(context, "id");
        var q = Quests.byId(id).orElse(null); if (q == null) return 0;
        var data = QuestDataAttachment.get(p);
        if (data.isClaimed(id)) return 0;
        data = data.withActive(id);
        for (int i = 0; i < q.objectives().size(); i++) data = data.withProgress(id, i, q.objectives().get(i).count());
        QuestDataAttachment.set(p, data);
        // A conclusão administrativa ignora pré-requisitos/objetivos; as recompensas continuam idempotentes.
        return QuestService.claim(p, id, false) == QuestRules.ClaimResult.OK ? 1 : 0;
    }

    /** Injeta progresso direto, para testar a tela sem depender de matar mobs. */
    private static int debug(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = player(context);
        String questId = StringArgumentType.getString(context, "id");
        int objective = IntegerArgumentType.getInteger(context, "objective");
        int value = IntegerArgumentType.getInteger(context, "value");

        PlayerQuestData data = QuestDataAttachment.get(player);
        QuestDataAttachment.set(player, data.withProgress(questId, objective, value));
        QuestService.syncToClient(player);
        context.getSource().sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                "%s#%d = %d", questId, objective, value)), false);
        return value;
    }

    // ------------------------------------------------------------------ QA isolado dos tipos de objetivo mais novos
    private static final String QA = "qa_f6_";
    private static QuestDefinition qaQuest(String name, QuestObjectiveType type, String target, int count, String npc) {
        return new QuestDefinition(QA + name, "story", 0, List.of(), List.of(new QuestObjective(type, target, count, npc, "QA " + name)), 10, "minecraft:book", 1,
                "QA " + name, "QA " + name, 0, List.of(new QuestDefinition.ItemReward("minecraft:book", 1)), List.of("qa"), true, "");
    }
    /** Adiciona as quests de QA dadas ao catálogo ativo (substituindo as de QA mais antigas) e as ativa, limpas, para o jogador. */
    private static void qaInstall(ServerPlayerEntity p, List<QuestDefinition> quests, boolean replaceAll) {
        var all = new java.util.ArrayList<>(Quests.dataDefinitions());
        all.removeIf(q -> q.id().startsWith(QA) && (replaceAll || quests.stream().anyMatch(n -> n.id().equals(q.id()))));
        all.addAll(quests);
        Quests.replaceData(all);
        var data = QuestDataAttachment.get(p);
        for (var q : quests) data = data.resetQuest(q.id()).withActive(q.id());
        QuestDataAttachment.set(p, data);
        QuestService.syncToClient(p);
    }
    private static String here(ServerPlayerEntity p, int radius) {
        return p.getWorld().getRegistryKey().getValue() + ";" + p.getBlockX() + ";" + p.getBlockY() + ";" + p.getBlockZ() + ";" + radius;
    }
    private static int qaSetup(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        var p = player(context);
        qaInstall(p, List.of(
                qaQuest("use", QuestObjectiveType.USE_ABILITY, "any", 2, ""),
                qaQuest("earth", QuestObjectiveType.USE_ABILITY, "element:earth", 1, ""),
                qaQuest("combo", QuestObjectiveType.TRIGGER_COMBO, "any", 1, ""),
                qaQuest("rite", QuestObjectiveType.INTERACT_RITUAL, here(p, 6), 1, ""),
                qaQuest("observe", QuestObjectiveType.OBSERVE_CREATURE, "aetheria:crystal_deer", 1, ""),
                qaQuest("craft", QuestObjectiveType.CRAFT_ITEM, "minecraft:stick", 2, "")), true);
        // A linha de base de criação é tomada pela próxima verificação periódica; toma agora para que "qa craft" conte de imediato.
        QuestService.checkPeriodic(p);
        Aetheria.LOGGER.info("[QuestQA] setup at {} for {}", here(p, 6), p.getName().getString());
        return 1;
    }
    /**
     * A save from before quests began on their own: four chapters claimed, nothing under way, no mark of the new
     * rule. The next check must walk it through once (the chapters it is entitled to, and a word of why).
     */
    private static int qaVeteran(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        var p = player(context);
        var data = PlayerQuestData.empty();
        for (String id : List.of("hist_01_despertar", "hist_02_mapa_partido", "hist_03_selo_memoria", "hist_04_selo_cinza")) data = data.withClaimed(id).withMaterialDelivered(id);
        QuestDataAttachment.set(p, data);
        QuestService.syncToClient(p);
        Aetheria.LOGGER.info("[QuestQA] veteran save installed for {}", p.getName().getString());
        return 1;
    }
    private static int qaDefend(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        var p = player(context);
        qaInstall(p, List.of(qaQuest("defend", QuestObjectiveType.DEFEND_POINT, here(p, 8), 2, "minecraft:husk")), false);
        Aetheria.LOGGER.info("[QuestQA] defend installed at {}", here(p, 8));
        return 1;
    }
    private static int qaObserve(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        var p = player(context);
        com.aetheria.wildlife.FieldJournal.observe(p, "crystal_deer", false);
        Aetheria.LOGGER.info("[QuestQA] journal now holds crystal_deer={}", com.aetheria.wildlife.FieldJournal.get(p).discovered().contains("crystal_deer"));
        return 1;
    }
    /** Faz as vezes da grade de criação: aumenta a mesma estatística vanilla que a grade aumenta (dois gravetos). */
    private static int qaCraft(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        var p = player(context);
        p.increaseStat(net.minecraft.stat.Stats.CRAFTED.getOrCreateStat(net.minecraft.item.Items.STICK), 2);
        return 1;
    }
    /** O mesmo ponto de entrada a que chega um clique direito no bloco sob os pés (para um cliente que não consegue mirar um clique). */
    private static int qaTouch(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        var p = player(context);
        boolean started = QuestEncounters.touch(p, p.getBlockPos().down());
        Aetheria.LOGGER.info("[QuestQA] touch started={}", started);
        return started ? 1 : 0;
    }
    private static int qaReport(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        var p = player(context);
        QuestService.checkPeriodic(p);
        var data = QuestDataAttachment.get(p);
        for (var q : Quests.dataDefinitions()) if (q.id().startsWith(QA))
            Aetheria.LOGGER.info("[QuestQA] {} {} {}/{} {}", q.id(), q.objectives().getFirst().type(), QuestRules.objectiveProgress(data, q, 0), q.objectives().getFirst().count(), QuestRules.state(q, data));
        return 1;
    }
    private static int qaExpect(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        var p = player(context); String id = QA + StringArgumentType.getString(context, "id");
        QuestService.checkPeriodic(p);
        var q = Quests.byId(id).orElse(null); var data = QuestDataAttachment.get(p);
        boolean done = q != null && QuestRules.isComplete(q, data) && data.isActive(id);
        String detail = q == null ? "unknown" : q.objectives().getFirst().type() + " " + QuestRules.objectiveProgress(data, q, 0) + "/" + q.objectives().getFirst().count();
        if (done) Aetheria.LOGGER.info("[QuestQA] PASS {} {}", id, detail); else Aetheria.LOGGER.error("[QuestQA] FAIL {} {}", id, detail);
        return done ? 1 : 0;
    }

    private static ServerPlayerEntity player(CommandContext<ServerCommandSource> context)
            throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayer();
        if (player == null) {
            throw PLAYER_ONLY.create();
        }
        return player;
    }

    private QuestCommand() {
    }
}
