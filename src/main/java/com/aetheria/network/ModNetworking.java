package com.aetheria.network;

import com.aetheria.Aetheria;
import com.aetheria.quests.QuestRules;
import com.aetheria.quests.QuestService;
import com.aetheria.skills.SkillService;
import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import com.aetheria.stats.StatAllocation;
import com.aetheria.tree.TreeRules;
import com.aetheria.tree.TreeService;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * Registro dos payloads e do lado servidor da rede.
 *
 * <p>O handler nunca executa a logica na thread de rede: ele agenda na thread do servidor
 * com {@code server.execute}. Fazer o contrario e a receita para corromper estado do mundo
 * de forma intermitente e dificil de reproduzir.</p>
 */
public final class ModNetworking {

    public static void init() {
        PayloadTypeRegistry.playS2C().register(CityTitlePayload.ID,CityTitlePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(QuestCatalogPayload.ID, QuestCatalogPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BossMusicPayload.ID,BossMusicPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CombatEffectPayload.ID,CombatEffectPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CameraShakePayload.ID,CameraShakePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(HitStopPayload.ID,HitStopPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(CharacterActionPayload.ID,CharacterActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CharacterSyncPayload.ID,CharacterSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SkillCastVisualPayload.ID,SkillCastVisualPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ComboStatePayload.ID,ComboStatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(DamageNumberPayload.ID,DamageNumberPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(AlliesPayload.ID,AlliesPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(DodgePayload.ID,DodgePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CharacterActionPayload.ID,(payload,context)->context.server().execute(()->{
            var p=context.player();if(!p.isAlive()||p.isSpectator()||p.isRemoved())return;boolean ok=false;
            switch(payload.action()){
                case "create"->ok=com.aetheria.character.CharacterService.create(p,payload.first(),payload.second());
                case "equip"->{try{ok=com.aetheria.character.CharacterService.equip(p,payload.first(),Integer.parseInt(payload.second()));}catch(NumberFormatException ignored){}}
                case "reset"->ok=com.aetheria.character.CharacterService.reset(p);
            }
            if(!ok){com.aetheria.character.CharacterService.sync(p);p.sendMessage(Text.translatable("message.aetheria.character.choice_refused"),true);}
        }));
        PayloadTypeRegistry.playC2S().register(CastSkillPayload.ID, CastSkillPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(AllocateStatsPayload.ID, AllocateStatsPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(StatsSyncPayload.ID, StatsSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(NpcDialoguePayload.ID, NpcDialoguePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(NpcActionPayload.ID, NpcActionPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(NpcActionPayload.ID,(payload,context)->context.server().execute(()->com.aetheria.quests.StoryNpcs.action(context.player(),payload.entity(),payload.page(),payload.quest(),payload.action())));
        PayloadTypeRegistry.playS2C().register(GuideDialoguePayload.ID, GuideDialoguePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(DialoguePayload.ID, DialoguePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(DialogueChoicePayload.ID, DialogueChoicePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(DialogueChoicePayload.ID,(payload,context)->context.server().execute(()->com.aetheria.dialogue.DialogueService.choose(context.player(),payload.entity(),payload.index())));
        PayloadTypeRegistry.playC2S().register(UnlockNodePayload.ID, UnlockNodePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(QuestActionPayload.ID, QuestActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ResourcesSyncPayload.ID, ResourcesSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(TreeSyncPayload.ID, TreeSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(QuestSyncPayload.ID, QuestSyncPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(AllocateStatsPayload.ID, (payload, context) -> {
            context.server().execute(() -> {
                ServerPlayerEntity player = context.player();
                if (player.isRemoved() || !player.isAlive() || player.isSpectator()) return;
                var current = StatsAttachment.get(player);
                var updated = StatAllocation.allocate(current, payload.strength(), payload.vitality(),
                        payload.dexterity(), payload.arcane(), payload.luck());
                if (updated == current) {
                    StatsService.syncToClient(player);
                    player.sendMessage(Text.translatable("ui.aetheria.allocation_rejected"), true);
                } else {
                    StatsService.set(player, updated);
                    com.aetheria.resources.ResourceService.syncToClient(player);
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(CastSkillPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            context.server().execute(() -> {
                if (player.isRemoved()) {
                    return;
                }
                long now = player.getServerWorld().getTime();
                SkillService.CastResult result = SkillService.cast(player, payload.skillId(), now, payload.lock(), payload.assist());
                if (result != SkillService.CastResult.OK) {
                    player.sendMessage(describe(result, payload.skillId()), true);
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(UnlockNodePayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            context.server().execute(() -> {
                if (player.isRemoved()) {
                    return;
                }
                TreeRules.Result result = TreeService.unlock(player, payload.nodeId());
                if (result != TreeRules.Result.OK) {
                    player.sendMessage(describeTree(result), true);
                }
            });
        });

        ServerPlayerEvents.JOIN.register(player ->
                player.server.execute(() -> {
                    if (!player.isRemoved()) {
                        TreeService.recompute(player);
                        QuestService.syncToClient(player);
                    }
                }));

        ServerPlayNetworking.registerGlobalReceiver(QuestActionPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            context.server().execute(() -> {
                if (player.isRemoved()) {
                    return;
                }
                switch (payload.action()) {
                    case QuestActionPayload.CLAIM -> {
                        QuestRules.ClaimResult result = QuestService.claim(player, payload.questId());
                        if (result != QuestRules.ClaimResult.OK) {
                            player.sendMessage(describeClaim(result, payload.questId()), true);
                        }
                    }
                    case QuestActionPayload.ABANDON -> {
                        if (QuestService.abandon(player, payload.questId()) != QuestRules.AbandonResult.OK) {
                            player.sendMessage(Text.translatable("message.aetheria.quest.not_active"), true);
                        }
                    }
                    case QuestActionPayload.RESUME -> {
                        QuestRules.StartResult result = QuestService.resume(player, payload.questId());
                        if (result != QuestRules.StartResult.OK) {
                            player.sendMessage(describeStart(result), true);
                        }
                    }
                    default -> { }
                }
            });
        });

        Aetheria.LOGGER.info("[Aetheria] Rede registrada: cast_skill, unlock_node, quest_action, allocate_stats (C2S); resources_sync, tree_sync, quest_sync, stats_sync (S2C).");
    }

    private static Text describeStart(QuestRules.StartResult result) {
        return switch (result) {
            case OK -> Text.literal("");
            case UNKNOWN -> Text.translatable("message.aetheria.quest.unknown");
            case ALREADY_CLAIMED -> Text.translatable("message.aetheria.quest.already_claimed");
            case ALREADY_ACTIVE -> Text.translatable("message.aetheria.quest.already_active");
            case NOT_AVAILABLE -> Text.translatable("message.aetheria.quest.not_available");
            case TOO_MANY -> Text.translatable("message.aetheria.quest.too_many", com.aetheria.quests.QuestTriggers.CONTEXT_LIMIT);
        };
    }

    private static Text describeClaim(QuestRules.ClaimResult result, String questId) {
        return switch (result) {
            case OK -> Text.literal("");
            case UNKNOWN -> Text.translatable("message.aetheria.quest.unknown");
            case NOT_ACTIVE -> Text.translatable("message.aetheria.quest.not_active");
            case ALREADY_CLAIMED -> Text.translatable("message.aetheria.quest.reward_claimed");
            case NOT_COMPLETED -> Text.translatable("message.aetheria.quest.not_completed");
            case RECIPIENT_FAR -> QuestService.recipientFar(questId);
        };
    }

    private static Text describe(SkillService.CastResult result, String skillId) {
        return switch (result) {
            case OK -> Text.literal("");
            case UNKNOWN -> Text.translatable("message.aetheria.skill.unknown", skillId);
            case NOT_LEARNED -> Text.translatable("message.aetheria.skill.not_learned");
            case ON_COOLDOWN -> Text.translatable("message.aetheria.skill.on_cooldown");
            case NOT_ENOUGH_RESOURCE -> Text.translatable("message.aetheria.skill.no_resource");
        };
    }

    private static Text describeTree(TreeRules.Result result) {
        return switch (result) {
            case OK -> Text.literal("");
            case UNKNOWN_NODE -> Text.translatable("ui.aetheria.tree.unknown_node");
            case ALREADY_UNLOCKED -> Text.translatable("ui.aetheria.tree.already_unlocked");
            case LEVEL_TOO_LOW -> Text.translatable("ui.aetheria.tree.level_too_low");
            case MISSING_PREREQUISITE -> Text.translatable("ui.aetheria.tree.missing_prerequisite");
            case NOT_ENOUGH_POINTS -> Text.translatable("ui.aetheria.tree.not_enough_points");
        };
    }

    private ModNetworking() {
    }
}
