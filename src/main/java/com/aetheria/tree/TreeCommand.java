package com.aetheria.tree;

import com.aetheria.Aetheria;
import com.aetheria.skills.PlayerSkillData;
import com.aetheria.skills.SkillDataAttachment;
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

/** Comandos da arvore de habilidades. */
public final class TreeCommand {

    private static final SimpleCommandExceptionType PLAYER_ONLY =
            new SimpleCommandExceptionType(Text.translatable("command.aetheria.player_only"));

    private static final List<String> NODE_IDS = SkillTree.all().stream().map(TreeNode::id).toList();

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
        Aetheria.LOGGER.info("[Aetheria] Comandos da arvore registrados ({} nos).", NODE_IDS.size());
    }

    private static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(literal("aetheria")
                .requires(source -> source.hasPermissionLevel(2))
                .then(literal("tree")
                        .then(literal("list").executes(TreeCommand::list))
                        .then(literal("unlock")
                                .then(argument("id", StringArgumentType.word())
                                        .suggests((context, builder) -> CommandSource.suggestMatching(NODE_IDS, builder))
                                        .executes(TreeCommand::unlock)))
                        .then(literal("reset").executes(TreeCommand::reset))
                        .then(literal("points")
                                .then(argument("amount", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 100))
                                        .executes(TreeCommand::givePoints)))));
    }

    private static int list(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        for (TreeNode node : SkillTree.all()) {
            source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                    "%-18s %-5s t%d custo %d nivel %d  <- %s",
                    node.id(), node.path().id(), node.tier(), node.cost(), node.requiredLevel(),
                    node.prerequisites().isEmpty() ? "-" : String.join(",", node.prerequisites()))), false);
        }
        return SkillTree.all().size();
    }

    private static int unlock(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayer();
        if (player == null) {
            throw PLAYER_ONLY.create();
        }
        String nodeId = StringArgumentType.getString(context, "id");
        TreeRules.Result result = TreeService.unlock(player, nodeId);

        Text feedback = switch (result) {
            case OK -> Text.translatable("command.aetheria.tree.unlocked", nodeId);
            case UNKNOWN_NODE -> Text.translatable("command.aetheria.tree.unknown_node", nodeId);
            case ALREADY_UNLOCKED -> Text.translatable("command.aetheria.tree.already_unlocked", nodeId);
            case LEVEL_TOO_LOW -> Text.translatable("command.aetheria.tree.level_too_low");
            case MISSING_PREREQUISITE -> Text.translatable("message.aetheria.quest.not_available");
            case NOT_ENOUGH_POINTS -> Text.translatable("command.aetheria.tree.not_enough_points");
        };
        context.getSource().sendFeedback(() -> feedback, false);
        return result == TreeRules.Result.OK ? 1 : 0;
    }

    private static int reset(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayer();
        if (player == null) {
            throw PLAYER_ONLY.create();
        }
        int refunded = TreeService.respec(player);
        context.getSource().sendFeedback(() -> Text.literal(
                "Respec: " + refunded + " ponto(s) devolvido(s)"), true);
        return refunded;
    }

    private static int givePoints(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayer();
        if (player == null) {
            throw PLAYER_ONLY.create();
        }
        int amount = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "amount");
        PlayerSkillData data = SkillDataAttachment.get(player);
        SkillDataAttachment.set(player, data.withSkillPoints(data.skillPoints() + amount));
        TreeService.syncToClient(player);
        context.getSource().sendFeedback(() -> Text.translatable("command.aetheria.tree.points_added", amount), true);
        return amount;
    }

    private TreeCommand() {
    }
}
