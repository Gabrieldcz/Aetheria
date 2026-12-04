package com.aetheria.stats;

import com.aetheria.Aetheria;
import com.aetheria.network.StatsSyncPayload;
import com.aetheria.skills.SkillDataAttachment;
import com.aetheria.tree.TreeService;
import com.aetheria.util.LevelCurve;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/**
 * Traduz {@link PlayerStats} em modificadores de atributo do vanilla.
 *
 * <p>Regra critica: todo modificador e aplicado com um {@link Identifier} fixo por fonte.
 * Antes de adicionar, removemos o mesmo id. Isso torna a operacao idempotente — chamar
 * {@code apply} dez vezes produz exatamente o mesmo resultado de chama-la uma vez.
 * Sem isso, cada relog somaria o bonus de novo e o atributo cresceria sem limite.</p>
 */
public final class StatsService {

    /** O Fabric transfere os attachments copyOnDeath na DEFAULT_PHASE, depois do copyFrom vanilla. */
    public static final Identifier RESPAWN_ATTRIBUTES_PHASE = Identifier.of(Aetheria.MOD_ID, "respawn_attributes");

    private static final Identifier MAX_HEALTH_ID = Identifier.of(Aetheria.MOD_ID, "stats/max_health");
    private static final Identifier ATTACK_DAMAGE_ID = Identifier.of(Aetheria.MOD_ID, "stats/attack_damage");
    private static final Identifier MOVEMENT_SPEED_ID = Identifier.of(Aetheria.MOD_ID, "stats/movement_speed");
    private static final Identifier LUCK_ID = Identifier.of(Aetheria.MOD_ID, "stats/luck");

    /** Reaplica todos os modificadores derivados dos atributos atuais. */
    public static void apply(ServerPlayerEntity player) {
        applyModifiers(player, StatsAttachment.get(player));

        // Vida nunca pode exceder o novo teto (ex.: ao reduzir Vitalidade).
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
        syncToClient(player);
    }

    /**
     * Aplica os modificadores de um conjunto de status em qualquer entidade viva.
     *
     * <p>Separado do jogador de proposito: permite testar a mecanica em um mob, sem
     * precisar de cliente conectado.</p>
     */
    public static void applyModifiers(LivingEntity entity, PlayerStats stats) {
        setModifier(entity, EntityAttributes.GENERIC_MAX_HEALTH, MAX_HEALTH_ID,
                StatMath.bonusHealth(stats.vitality()));
        setModifier(entity, EntityAttributes.GENERIC_ATTACK_DAMAGE, ATTACK_DAMAGE_ID,
                StatMath.bonusAttackDamage(stats.strength()));
        setModifier(entity, EntityAttributes.GENERIC_MOVEMENT_SPEED, MOVEMENT_SPEED_ID,
                StatMath.bonusMovementSpeed(stats.dexterity()));
        setModifier(entity, EntityAttributes.GENERIC_LUCK, LUCK_ID,
                StatMath.bonusLuck(stats.luck()));
    }

    /** Salva o estado e reaplica os modificadores. */
    public static void set(ServerPlayerEntity player, PlayerStats stats) {
        PlayerStats before = StatsAttachment.get(player);
        int earned = LevelCurve.skillPointsForLevel(stats.level()) - LevelCurve.skillPointsForLevel(before.level());
        if (earned > 0) {
            var skills = SkillDataAttachment.get(player);
            SkillDataAttachment.set(player, skills.withSkillPoints(skills.skillPoints() + earned));
        }
        StatsAttachment.set(player, stats);
        apply(player);
        com.aetheria.character.CharacterService.refresh(player);
        TreeService.syncToClient(player);
        com.aetheria.quests.QuestService.syncToClient(player);
    }

    public static void syncToClient(ServerPlayerEntity player) {
        PlayerStats s = StatsAttachment.get(player);
        ServerPlayNetworking.send(player, new StatsSyncPayload(s.strength(), s.vitality(), s.dexterity(),
                s.arcane(), s.luck(), s.statPoints(), s.level(), s.xp()));
    }

    public static void setModifier(LivingEntity entity,
                                   RegistryEntry<EntityAttribute> attribute,
                                   Identifier id,
                                   double value) {
        setModifier(entity, attribute, id, value, EntityAttributeModifier.Operation.ADD_VALUE);
    }

    /**
     * Instala (ou substitui) um modificador com id fixo.
     *
     * <p>Remover antes de adicionar garante idempotencia: chamar varias vezes nao empilha.</p>
     */
    public static void setModifier(LivingEntity entity,
                                   RegistryEntry<EntityAttribute> attribute,
                                   Identifier id,
                                   double value,
                                   EntityAttributeModifier.Operation operation) {
        EntityAttributeInstance instance = entity.getAttributeInstance(attribute);
        if (instance == null) {
            return;
        }
        instance.removeModifier(id);
        if (value != 0.0) {
            instance.addPersistentModifier(new EntityAttributeModifier(id, value, operation));
        }
    }

    /** Remove um modificador pelo id. Seguro se ele nao existir. */
    public static void clearModifier(LivingEntity entity,
                                     RegistryEntry<EntityAttribute> attribute,
                                     Identifier id) {
        EntityAttributeInstance instance = entity.getAttributeInstance(attribute);
        if (instance != null) {
            instance.removeModifier(id);
        }
    }

    public static void init() {
        StatsAttachment.init();
        ServerPlayerEvents.JOIN.register(StatsService::apply);
        ServerPlayerEvents.AFTER_RESPAWN.addPhaseOrdering(
                net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, RESPAWN_ATTRIBUTES_PHASE);
        ServerPlayerEvents.AFTER_RESPAWN.register(RESPAWN_ATTRIBUTES_PHASE, (oldPlayer, newPlayer, alive) -> {
            apply(newPlayer);
            TreeService.recompute(newPlayer);
            // O vanilla preenchia a vida antes de existir o nosso máximo derivado. Só o respawn após a morte reabastece.
            if (!alive) newPlayer.setHealth(newPlayer.getMaxHealth());
            com.aetheria.quests.QuestService.syncToClient(newPlayer);
        });
        Aetheria.LOGGER.info("[Aetheria] Servico de status ativo.");
    }

    private StatsService() {
    }
}
