package com.aetheria.skills;

import com.aetheria.Aetheria;
import com.aetheria.resources.PlayerResources;
import com.aetheria.resources.ResourceService;
import com.aetheria.resources.ResourcesAttachment;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.CommandSource;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/** Comandos de habilidade e recurso, incluindo autoteste sem jogador. */
public final class SkillCommand {

    private static final SimpleCommandExceptionType PLAYER_ONLY =
            new SimpleCommandExceptionType(Text.translatable("command.aetheria.player_only"));

    private static final List<String> SKILL_IDS = Skills.all().stream().map(SkillDefinition::id).toList();

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
        Aetheria.LOGGER.info("[Aetheria] Comandos de habilidade registrados.");
    }

    private static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(literal("aetheria")
                .requires(source -> source.hasPermissionLevel(2))
                .then(literal("skill")
                        .then(literal("list").executes(SkillCommand::list))
                        .then(literal("cast")
                                .then(argument("id", StringArgumentType.word())
                                        .suggests((context, builder) -> CommandSource.suggestMatching(SKILL_IDS, builder))
                                        .executes(SkillCommand::cast)))
                        .then(literal("reset").executes(SkillCommand::reset))
                        .then(literal("info")
                                .then(argument("id", StringArgumentType.word())
                                        .suggests((context, builder) -> CommandSource.suggestMatching(SKILL_IDS, builder))
                                        .executes(SkillCommand::info))))
                .then(literal("resource")
                        .then(literal("get").executes(SkillCommand::resourceGet))
                        .then(literal("fill").executes(SkillCommand::resourceFill)))
                .then(literal("skilltest").executes(SkillCommand::selfTest)));
    }

    private static int list(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        for (SkillDefinition definition : Skills.all()) {
            source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                    "%-12s %-6s %-5s custo %.1f %s | cd %.1fs",
                    definition.id(), definition.path().id(), definition.type(),
                    definition.cost(), definition.costType(),
                    definition.cooldownTicks() / 20.0)), false);
        }
        return Skills.all().size();
    }

    private static int cast(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayer();
        if (player == null) {
            throw PLAYER_ONLY.create();
        }
        String skillId = StringArgumentType.getString(context, "id");
        long now = player.getServerWorld().getTime();

        SkillService.CastResult result = SkillService.cast(player, skillId, now);
        Text feedback = switch (result) {
            case OK -> Text.translatable("command.aetheria.skill.cast", skillId);
            case UNKNOWN -> Text.translatable("message.aetheria.skill.unknown", skillId);
            case NOT_LEARNED -> Text.translatable("command.aetheria.skill.not_learned", skillId);
            case ON_COOLDOWN -> Text.translatable("command.aetheria.skill.on_cooldown", skillId,
                    String.format(Locale.ROOT, "%.1f", SkillService.remainingCooldown(player, skillId, now) / 20.0));
            case NOT_ENOUGH_RESOURCE -> Text.translatable("command.aetheria.skill.no_resource", skillId);
        };
        context.getSource().sendFeedback(() -> feedback, false);
        return result == SkillService.CastResult.OK ? 1 : 0;
    }

    private static int reset(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayer();
        if (player == null) {
            throw PLAYER_ONLY.create();
        }
        SkillDataAttachment.set(player, PlayerSkillData.starting());
        context.getSource().sendFeedback(() -> Text.translatable("command.aetheria.skill.reset"), true);
        return 1;
    }

    private static int info(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayer();
        if (player == null) {
            throw PLAYER_ONLY.create();
        }
        String skillId = StringArgumentType.getString(context, "id");
        long now = player.getServerWorld().getTime();
        PlayerSkillData data = SkillDataAttachment.get(player);

        context.getSource().sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                "%s | aprendida=%s | toggle=%s | recarga=%.1fs",
                skillId, data.isLearned(skillId), data.isToggled(skillId),
                data.remainingCooldown(skillId, now) / 20.0)), false);
        return 1;
    }

    private static int resourceGet(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayer();
        if (player == null) {
            throw PLAYER_ONLY.create();
        }
        PlayerResources resources = ResourcesAttachment.get(player);
        context.getSource().sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                "vigor %.1f/%.1f | mana %.1f/%.1f",
                resources.vigor(), ResourceService.maxVigor(player),
                resources.mana(), ResourceService.maxMana(player))), false);
        return (int) Math.round(resources.vigor());
    }

    private static int resourceFill(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity player = context.getSource().getPlayer();
        if (player == null) {
            throw PLAYER_ONLY.create();
        }
        ResourceService.refill(player);
        context.getSource().sendFeedback(() -> Text.translatable("command.aetheria.skill.refilled"), true);
        return 1;
    }

    /**
     * Autoteste das mecanicas de skill, sem jogador online.
     *
     * <p>Usa zumbis como conjurador e alvos: se a deteccao de cone ou o raio estiverem
     * errados, o teste falha. Nao depende de renderizacao nem de cliente.</p>
     */
    private static int selfTest(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        if (!source.getServer().isOnThread()) {
            source.getServer().execute(() -> runProbe(source));
            return 1;
        }
        return runProbe(source);
    }

    private static int runProbe(ServerCommandSource source) {
        ServerWorld world = source.getWorld();
        Vec3d base = new Vec3d(source.getPosition().x, world.getTopY()-8, source.getPosition().z);

        List<ZombieEntity> spawned = new ArrayList<>();
        try {
            ZombieEntity caster = spawnProbe(world, base, spawned);
            ZombieEntity front = spawnProbe(world, base.add(2.0, 0.0, 0.0), spawned);
            ZombieEntity behind = spawnProbe(world, base.add(-2.0, 0.0, 0.0), spawned);
            ZombieEntity boltTarget = spawnProbe(world, base.add(0.0, 0.0, 6.0), spawned);

            Vec3d origin = caster.getPos().add(0.0, caster.getHeight() / 2.0, 0.0);
            Vec3d forward = new Vec3d(1.0, 0.0, 0.0);

            double frontBefore = front.getHealth();
            double behindBefore = behind.getHealth();

            int hits = SkillEffects.echoStrike(world, caster, origin, forward, 5.0F, 3.0);
            double frontAfter = front.getHealth();
            double behindAfter = behind.getHealth();

            double boltBefore = boltTarget.getHealth();
            boolean boltHit = SkillEffects.arcaneBolt(world, caster, origin, new Vec3d(0.0, 0.0, 1.0), 16.0, 4.0F);
            double boltAfter = boltTarget.getHealth();

            int failures = 0;
            failures += check(source, "golpe acerta exatamente 1 alvo a frente", hits, 1);
            failures += checkTrue(source, "alvo a frente perdeu vida", frontAfter < frontBefore);
            failures += checkTrue(source, "alvo atras nao foi atingido", behindAfter == behindBefore);
            failures += checkTrue(source, "dardo arcano acertou", boltHit);
            failures += checkTrue(source, "alvo do dardo perdeu vida", boltAfter < boltBefore);

            if (failures > 0) {
                source.sendError(Text.literal("skilltest FALHOU em " + failures + " verificacao(oes)"));
                return 0;
            }
            source.sendFeedback(() -> Text.literal("skilltest OK: 5/5 verificacoes passaram"), true);
            return 1;
        } catch (Throwable throwable) {
            source.sendError(Text.literal("skilltest erro inesperado: " + throwable));
            Aetheria.LOGGER.error("[Aetheria] skilltest falhou", throwable);
            return 0;
        } finally {
            for (ZombieEntity zombie : spawned) {
                zombie.discard();
            }
        }
    }

    private static ZombieEntity spawnProbe(ServerWorld world, Vec3d position, List<ZombieEntity> spawned) {
        ZombieEntity zombie = EntityType.ZOMBIE.create(world);
        if (zombie == null) {
            throw new IllegalStateException("nao foi possivel criar zumbi de prova");
        }
        zombie.refreshPositionAndAngles(position.x, position.y, position.z, 0.0F, 0.0F);
        world.spawnEntity(zombie);
        spawned.add(zombie);
        return zombie;
    }

    private static int check(ServerCommandSource source, String label, double actual, double expected) {
        boolean ok = Math.abs(actual - expected) < 1.0E-6;
        source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT, "%s %s (obtido %.2f, esperado %.2f)",
                ok ? "PASS" : "FAIL", label, actual, expected)), false);
        return ok ? 0 : 1;
    }

    private static int checkTrue(ServerCommandSource source, String label, boolean condition) {
        source.sendFeedback(() -> Text.literal((condition ? "PASS " : "FAIL ") + label), false);
        return condition ? 0 : 1;
    }

    private SkillCommand() {
    }
}
