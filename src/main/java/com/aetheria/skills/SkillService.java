package com.aetheria.skills;

import com.aetheria.Aetheria;
import com.aetheria.resources.ResourceService;
import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Pipeline de conjuracao de habilidades.
 *
 * <p>Ordem obrigatoria: existe? esta aprendida? esta em recarga? ha recurso? So depois de
 * todas as validacoes o efeito roda e o custo e cobrado. Cobrar antes de validar cooldown
 * e o bug classico que queima mana sem entregar efeito.</p>
 */
public final class SkillService {

    public enum CastResult {
        OK,
        UNKNOWN,
        NOT_LEARNED,
        ON_COOLDOWN,
        NOT_ENOUGH_RESOURCE
    }

    private static final Identifier STONE_SKIN_ARMOR = Identifier.of(Aetheria.MOD_ID, "skill/stone_skin_armor");
    private static final Identifier STONE_SKIN_SPEED = Identifier.of(Aetheria.MOD_ID, "skill/stone_skin_speed");
    private static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<Integer> CLOCK_VERSION =
            net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(Identifier.of("aetheria","clock_version"),
                    builder -> builder.persistent(com.mojang.serialization.Codec.INT).copyOnDeath().initializer(()->0));

    public static CastResult cast(ServerPlayerEntity player, String skillId, long now) {
        return cast(player, skillId, now, -1, true);
    }

    /** {@code lock}: the entity under the client's lock-on, or -1; {@code assist}: the light aim assist is wanted. */
    public static CastResult cast(ServerPlayerEntity player, String skillId, long now, int lock, boolean assist) {
        var classAbility=com.aetheria.character.CharacterCatalog.ability(skillId);
        if(classAbility!=null)return com.aetheria.character.ClassCombat.cast(player,classAbility,now,lock,assist);
        if(com.aetheria.character.CharacterService.get(player).chosen())return CastResult.NOT_LEARNED;
        Optional<SkillDefinition> maybeDefinition = Skills.byId(skillId);
        if (maybeDefinition.isEmpty()) {
            return CastResult.UNKNOWN;
        }
        SkillDefinition definition = maybeDefinition.get();
        PlayerSkillData data = SkillDataAttachment.get(player);

        if (definition.type() == SkillType.TOGGLE) {
            if (!data.isLearned(definition.id())) {
                return CastResult.NOT_LEARNED;
            }
            return toggle(player, definition, data);
        }

        CastResult verdict = resolveCast(definition, data,
                data.remainingCooldown(definition.id(), now),
                ResourceService.canSpend(player, definition.costType(), definition.cost()));
        if (verdict != CastResult.OK) {
            return verdict;
        }
        if (!ResourceService.spend(player, definition.costType(), definition.cost(), now)) {
            return CastResult.NOT_ENOUGH_RESOURCE;
        }

        applyEffect(player, definition);
        SkillDataAttachment.set(player, SkillDataAttachment.get(player)
                .withCooldown(definition.id(), (long) now + definition.cooldownTicks()));
        return CastResult.OK;
    }

    /**
     * Decide se a conjuracao pode acontecer, na ordem correta.
     *
     * <p>A ordem importa: se o custo fosse cobrado antes de checar a recarga, o jogador
     * perderia mana sem receber efeito. Esta funcao e pura para poder ser testada.</p>
     */
    public static CastResult resolveCast(SkillDefinition definition, PlayerSkillData data,
                                         int remainingCooldown, boolean canPay) {
        if (!data.isLearned(definition.id())) {
            return CastResult.NOT_LEARNED;
        }
        if (remainingCooldown > 0) {
            return CastResult.ON_COOLDOWN;
        }
        if (!canPay) {
            return CastResult.NOT_ENOUGH_RESOURCE;
        }
        return CastResult.OK;
    }

    public static int remainingCooldown(ServerPlayerEntity player, String skillId, long now) {
        return SkillDataAttachment.get(player).remainingCooldown(skillId, now);
    }

    private static CastResult toggle(ServerPlayerEntity player, SkillDefinition definition, PlayerSkillData data) {
        if (data.isToggled(definition.id())) {
            SkillDataAttachment.set(player, data.withToggle(definition.id(), false));
            applyToggleModifiers(player, false);
            player.sendMessage(Text.translatable("message.aetheria.skill.stone_skin_off"), true);
            return CastResult.OK;
        }
        if (!ResourceService.canSpend(player, definition.costType(), definition.cost())) {
            return CastResult.NOT_ENOUGH_RESOURCE;
        }
        SkillDataAttachment.set(player, data.withToggle(definition.id(), true));
        applyToggleModifiers(player, true);
        SkillVisuals.cast(player.getServerWorld(), player, "stone_skin");
        player.sendMessage(Text.translatable("message.aetheria.skill.stone_skin_on"), true);
        return CastResult.OK;
    }

    private static void applyEffect(ServerPlayerEntity player, SkillDefinition definition) {
        ServerWorld world = (ServerWorld) player.getWorld();
        Vec3d origin = player.getEyePos();
        Vec3d direction = player.getRotationVector().normalize();
        SkillVisuals.cast(world, player, definition.id());

        switch (definition.id()) {
            case "echo_strike" -> {
                float damage = 4.0F + StatsAttachment.get(player).strength() / 2.0F;
                int hits = SkillEffects.echoStrike(world, player, origin, direction, damage, 3.0);
                player.sendMessage(Text.translatable("message.aetheria.skill.echo_strike_hits", hits), true);
            }
            case "charge" -> SkillEffects.dash(player, 1.2, 0.25);
            case "arcane_bolt" -> {
                float damage = 3.0F + StatsAttachment.get(player).arcane() / 2.0F;
                boolean hit = SkillEffects.arcaneBolt(world, player, origin, direction, 16.0, damage);
                player.sendMessage(Text.translatable(hit ? "message.aetheria.skill.arcane_dart_hit" : "message.aetheria.skill.arcane_dart_miss"), true);
            }
            case "mist_veil" -> SkillEffects.mistVeil(player, 80);
            case "shadow_step" -> {
                SkillEffects.dash(player, 0.9, 0.1);
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 20, 0, false, false));
            }
            default -> Aetheria.LOGGER.warn("[Aetheria] Skill sem efeito implementado: {}", definition.id());
        }
    }

    public static void applyToggleModifiers(ServerPlayerEntity player, boolean active) {
        if (active) {
            StatsService.setModifier(player, EntityAttributes.GENERIC_ARMOR, STONE_SKIN_ARMOR,
                    4.0, EntityAttributeModifier.Operation.ADD_VALUE);
            StatsService.setModifier(player, EntityAttributes.GENERIC_MOVEMENT_SPEED, STONE_SKIN_SPEED,
                    -0.10, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        } else {
            StatsService.clearModifier(player, EntityAttributes.GENERIC_ARMOR, STONE_SKIN_ARMOR);
            StatsService.clearModifier(player, EntityAttributes.GENERIC_MOVEMENT_SPEED, STONE_SKIN_SPEED);
        }
    }

    /** Consome o custo continuo das habilidades em modo toggle. */
    public static void tickPlayer(ServerPlayerEntity player, long now) {
        PlayerSkillData data = SkillDataAttachment.get(player);
        if (now % 4 == 0 && (data.remainingCooldown("charge", now) > 148 || data.remainingCooldown("shadow_step", now) > 108))
            SkillVisuals.trail(player.getServerWorld(), player);
        if (data.toggles().isEmpty()) {
            return;
        }
        if (now % 15 == 0) player.getServerWorld().spawnParticles(net.minecraft.particle.ParticleTypes.ASH,
                player.getX(), player.getY()+1, player.getZ(), 8, .4, .6, .4, .01);
        List<String> toDisable = new ArrayList<>();
        for (String skillId : data.toggles()) {
            Optional<SkillDefinition> definition = Skills.byId(skillId);
            if (definition.isEmpty()) {
                toDisable.add(skillId);
                continue;
            }
            double perTick = definition.get().cost() / 20.0;
            if (!ResourceService.spend(player, definition.get().costType(), perTick, now)) {
                toDisable.add(skillId);
            }
        }
        for (String skillId : toDisable) {
            SkillDataAttachment.set(player, SkillDataAttachment.get(player).withToggle(skillId, false));
            applyToggleModifiers(player, false);
            player.sendMessage(Text.translatable("message.aetheria.skill.out_of_resource"), true);
        }
    }

    public static void init() {
        SkillDataAttachment.init();
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.JOIN.register(player -> {
            if(player.getAttachedOrCreate(CLOCK_VERSION)<1) {
                PlayerSkillData data=SkillDataAttachment.get(player);
                SkillDataAttachment.set(player,new PlayerSkillData(data.skillPoints(),data.learned(),data.toggles(),java.util.Map.of(),data.nodes()));
                var resources=com.aetheria.resources.ResourcesAttachment.get(player);
                com.aetheria.resources.ResourcesAttachment.set(player,resources.withLastUseTick(player.getServerWorld().getTime()-30));
                player.setAttached(CLOCK_VERSION,1);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(SkillService::tickServer);
        Aetheria.LOGGER.info("[Aetheria] Servico de habilidades ativo ({} skills).", Skills.all().size());
    }

    private static void tickServer(MinecraftServer server) {
        
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            tickPlayer(player, player.getServerWorld().getTime());
        }
    }

    private SkillService() {
    }
}
