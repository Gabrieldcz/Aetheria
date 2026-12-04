package com.aetheria.stats;

import com.aetheria.Aetheria;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * Comandos de debug e administracao do sistema de status.
 *
 * <p>Existem para tornar cada milestone verificavel sem depender de UI: se um efeito
 * nao pode ser observado por comando, ele nao esta pronto.</p>
 */
public final class StatsCommand {

    private static final SimpleCommandExceptionType INVALID_STAT =
            new SimpleCommandExceptionType(Text.translatable("command.aetheria.stats.invalid_attribute"));
    private static final SimpleCommandExceptionType NO_POINTS =
            new SimpleCommandExceptionType(Text.translatable("command.aetheria.stats.no_points"));

    private static final List<String> STAT_IDS = Arrays.stream(StatType.values()).map(StatType::id).toList();

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
        Aetheria.LOGGER.info("[Aetheria] Comandos de status registrados.");
    }

    private static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(literal("aetheria")
                .requires(source -> source.hasPermissionLevel(2))
                .then(literal("stats")
                        .then(literal("get")
                                .then(argument("target", EntityArgumentType.player())
                                        .executes(StatsCommand::get)))
                        .then(literal("set")
                                .then(argument("target", EntityArgumentType.player())
                                        .then(argument("stat", StringArgumentType.word())
                                                .suggests((context, builder) -> CommandSource.suggestMatching(STAT_IDS, builder))
                                                .then(argument("value", IntegerArgumentType.integer(0, StatMath.MAX))
                                                        .executes(StatsCommand::set)))))
                        .then(literal("add")
                                .then(argument("target", EntityArgumentType.player())
                                        .then(argument("stat", StringArgumentType.word())
                                                .suggests((context, builder) -> CommandSource.suggestMatching(STAT_IDS, builder))
                                                .then(argument("delta", IntegerArgumentType.integer(-StatMath.MAX, StatMath.MAX))
                                                        .executes(StatsCommand::add)))))
                        .then(literal("spend")
                                .then(argument("target", EntityArgumentType.player())
                                        .then(argument("stat", StringArgumentType.word())
                                                .suggests((context, builder) -> CommandSource.suggestMatching(STAT_IDS, builder))
                                                .executes(StatsCommand::spend))))
                        .then(literal("reset")
                                .then(argument("target", EntityArgumentType.player())
                                        .executes(StatsCommand::reset)))
                        .then(literal("info")
                                .then(argument("target", EntityArgumentType.player())
                                        .executes(StatsCommand::info))))
                .then(literal("xp")
                        .then(literal("add")
                                .then(argument("target", EntityArgumentType.player())
                                        .then(argument("amount", IntegerArgumentType.integer(1, 100000))
                                                .executes(StatsCommand::addXp)))))
                .then(literal("selftest")
                        .executes(StatsCommand::selfTest)));
    }

    /**
     * Autoteste do sistema de status, executavel via console/RCON sem jogador online.
     *
     * <p>Cria um zumbi temporario, aplica status, confere os atributos resultantes,
     * reaplica para provar idempotencia e reseta para provar que os modificadores saem.</p>
     */
    private static int selfTest(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        // RCON e o console executam em outra thread; tocar no mundo fora da thread do
        // servidor lanca excecao. Delegamos e respondemos pelo chat/console.
        if (!source.getServer().isOnThread()) {
            source.getServer().execute(() -> runProbe(source));
            return 1;
        }
        return runProbe(source);
    }

    private static int runProbe(ServerCommandSource source) {
        ServerWorld world = source.getWorld();
        Vec3d position = source.getPosition();

        ZombieEntity probe = EntityType.ZOMBIE.create(world);
        if (probe == null) {
            source.sendError(Text.literal("selftest: nao foi possivel criar a entidade de prova"));
            return 0;
        }
        probe.refreshPositionAndAngles(position.x, position.y, position.z, 0.0F, 0.0F);
        if (!world.spawnEntity(probe)) {
            source.sendError(Text.literal("selftest: nao foi possivel spawnar a entidade de prova"));
            return 0;
        }

        try {
            double baseHealth = attributeOrNaN(probe, EntityAttributes.GENERIC_MAX_HEALTH);
            double baseDamage = attributeOrNaN(probe, EntityAttributes.GENERIC_ATTACK_DAMAGE);
            double baseSpeed = attributeOrNaN(probe, EntityAttributes.GENERIC_MOVEMENT_SPEED);

            PlayerStats maxed = new PlayerStats(20, 20, 20, 20, 20, 1, 0, 0, 0);

            StatsService.applyModifiers(probe, maxed);
            double health = attributeOrNaN(probe, EntityAttributes.GENERIC_MAX_HEALTH);
            double damage = attributeOrNaN(probe, EntityAttributes.GENERIC_ATTACK_DAMAGE);
            double speed = attributeOrNaN(probe, EntityAttributes.GENERIC_MOVEMENT_SPEED);

            StatsService.applyModifiers(probe, maxed);
            double healthAfterReapply = attributeOrNaN(probe, EntityAttributes.GENERIC_MAX_HEALTH);

            StatsService.applyModifiers(probe, PlayerStats.STARTING);
            double healthAfterReset = attributeOrNaN(probe, EntityAttributes.GENERIC_MAX_HEALTH);

            int failures = 0;
            failures += check(source, "vitalidade 20 soma vida", health - baseHealth, StatMath.bonusHealth(20));
            failures += check(source, "forca 20 soma dano", damage - baseDamage, StatMath.bonusAttackDamage(20));
            failures += check(source, "destreza 20 soma velocidade", speed - baseSpeed, StatMath.bonusMovementSpeed(20));
            failures += check(source, "reaplicar nao duplica modificador", healthAfterReapply, health);
            failures += check(source, "reset devolve a base", healthAfterReset, baseHealth);

            if (failures > 0) {
                source.sendError(Text.literal("selftest FALHOU em " + failures + " verificacao(oes)"));
                return 0;
            }
            source.sendFeedback(() -> Text.literal("selftest OK: 5/5 verificacoes passaram"), true);
            return 1;
        } catch (Throwable throwable) {
            source.sendError(Text.literal("selftest erro inesperado: " + throwable));
            Aetheria.LOGGER.error("[Aetheria] selftest falhou", throwable);
            return 0;
        } finally {
            probe.discard();
        }
    }

    /**
     * Valor do atributo, ou {@code NaN} se a entidade nao possui esse atributo.
     *
     * <p>Nem todo mob possui todos os atributos — zumbi nao tem {@code generic.luck}, por
     * exemplo — e {@code getAttributeValue} lanca excecao nesse caso em vez de retornar 0.</p>
     */
    private static double attributeOrNaN(LivingEntity entity, RegistryEntry<EntityAttribute> attribute) {
        var instance = entity.getAttributeInstance(attribute);
        return instance == null ? Double.NaN : instance.getValue();
    }

    private static int check(ServerCommandSource source, String label, double actual, double expected) {
        if (Double.isNaN(actual) || Double.isNaN(expected)) {
            source.sendFeedback(() -> Text.literal("SKIP " + label + " (atributo ausente na entidade de prova)"), false);
            return 0;
        }
        boolean ok = Math.abs(actual - expected) < 1e-6;
        source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT, "%s %s (obtido %.4f, esperado %.4f)",
                ok ? "PASS" : "FAIL", label, actual, expected)), false);
        return ok ? 0 : 1;
    }

    private static int get(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity target = EntityArgumentType.getPlayer(context, "target");
        PlayerStats stats = StatsAttachment.get(target);
        ServerCommandSource source = context.getSource();

        source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                "%s — nivel %d | xp %d/%d | pontos: %d atributo, %d skill",
                target.getName().getString(), stats.level(), stats.xp(),
                com.aetheria.util.LevelCurve.totalXpForLevel(stats.level() + 1),
                stats.statPoints(), stats.skillPoints())), false);

        for (StatType type : StatType.values()) {
            source.sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                    "  %-10s %2d", type.id(), stats.get(type))), false);
        }
        return stats.statPoints();
    }

    private static int set(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity target = EntityArgumentType.getPlayer(context, "target");
        StatType type = parseStat(context);
        int value = IntegerArgumentType.getInteger(context, "value");

        PlayerStats updated = StatsAttachment.get(target).withStat(type, value);
        StatsService.set(target, updated);
        context.getSource().sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                "%s: %s = %d", target.getName().getString(), type.id(), updated.get(type))), true);
        return updated.get(type);
    }

    private static int add(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity target = EntityArgumentType.getPlayer(context, "target");
        StatType type = parseStat(context);
        int delta = IntegerArgumentType.getInteger(context, "delta");

        PlayerStats updated = StatsAttachment.get(target).addStat(type, delta);
        StatsService.set(target, updated);
        context.getSource().sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                "%s: %s = %d", target.getName().getString(), type.id(), updated.get(type))), true);
        return updated.get(type);
    }

    private static int spend(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity target = EntityArgumentType.getPlayer(context, "target");
        StatType type = parseStat(context);
        PlayerStats current = StatsAttachment.get(target);
        PlayerStats updated = current.spendPoint(type);

        if (updated == current) {
            throw NO_POINTS.create();
        }
        StatsService.set(target, updated);
        context.getSource().sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                "%s: %s = %d (%d pontos restantes)",
                target.getName().getString(), type.id(), updated.get(type), updated.statPoints())), true);
        return updated.statPoints();
    }

    private static int reset(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity target = EntityArgumentType.getPlayer(context, "target");
        StatsService.set(target, PlayerStats.STARTING);
        context.getSource().sendFeedback(() -> Text.literal(
                target.getName().getString() + ": status restaurados ao inicial"), true);
        return 1;
    }

    private static int info(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity target = EntityArgumentType.getPlayer(context, "target");
        double maxHealth = target.getAttributeValue(EntityAttributes.GENERIC_MAX_HEALTH);
        double attackDamage = target.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE);
        double movementSpeed = target.getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED);
        double luck = target.getAttributeValue(EntityAttributes.GENERIC_LUCK);

        context.getSource().sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                "%s efetivo — vida %.1f | dano %.1f | velocidade %.3f | sorte %.2f",
                target.getName().getString(), maxHealth, attackDamage, movementSpeed, luck)), false);
        return (int) Math.round(maxHealth);
    }

    private static int addXp(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerPlayerEntity target = EntityArgumentType.getPlayer(context, "target");
        int amount = IntegerArgumentType.getInteger(context, "amount");
        PlayerStats before = StatsAttachment.get(target);
        PlayerStats after = before.gainXp(amount);
        StatsService.set(target, after);

        if (after.level() > before.level()) {
            context.getSource().sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                    "%s subiu para o nivel %d (+%d ponto de atributo)",
                    target.getName().getString(), after.level(), after.statPoints() - before.statPoints())), true);
        } else {
            context.getSource().sendFeedback(() -> Text.literal(String.format(Locale.ROOT,
                    "%s: +%d xp (total %d)", target.getName().getString(), amount, after.xp())), false);
        }
        return after.level();
    }

    private static StatType parseStat(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        String raw = StringArgumentType.getString(context, "stat");
        return StatType.byId(raw).orElseThrow(INVALID_STAT::create);
    }

    private StatsCommand() {
    }
}
