package com.aetheria.quests;

import com.aetheria.Aetheria;
import com.aetheria.network.QuestSyncPayload;
import com.aetheria.stats.PlayerStats;
import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Motor de missoes: inicio, progresso, resgate e sincronizacao.
 *
 * <p>Ninguem "aceita" uma missao: ela comeca sozinha quando o gatilho natural acontece ({@link QuestTriggers},
 * avaliado em {@link #autoStart}). So o resgate da recompensa continua manual, junto de quem a recebe.</p>
 *
 * <p>Objetivos de acumulo (matar) reagem a evento; objetivos de estado (nivel, item)
 * sao recalculados a cada segundo. Separar assim evita contar duas vezes o mesmo item.</p>
 */
public final class QuestService {

    /** A missão que leva o jogador a Atlântida pela primeira vez (entrega a bússola ao ser aceita). */
    public static final String ATLANTIS_QUEST = "atl_01_luzes_sob_a_mare";

    /** Intervalo de verificacao dos objetivos de estado. */
    public static final int PERIODIC_INTERVAL_TICKS = 20;

    /** Ticks a player has to be in the world before quests begin on their own (the join screen is gone by then). */
    public static final int SETTLE_TICKS = 200;

    /**
     * Puts a quest under way wherever the player is, past the limit of side stories if need be: the operator's
     * command and the automated clients. The player's own paths are {@link #autoStart} and {@link #resume}.
     */
    public static QuestRules.StartResult start(ServerPlayerEntity player, String questId) {
        Optional<QuestDefinition> maybe = Quests.byId(questId);
        if (maybe.isEmpty()) {
            return QuestRules.StartResult.UNKNOWN;
        }
        QuestDefinition definition = maybe.get();
        PlayerQuestData data = QuestDataAttachment.get(player);
        QuestRules.StartResult result = QuestRules.checkStart(definition, data);
        if (result != QuestRules.StartResult.OK) {
            return result;
        }
        QuestDataAttachment.set(player, data.withAbandoned(definition.id(), false).withActive(definition.id()));
        begun(player, definition);
        syncToClient(player);
        announce(player, List.of(definition));
        return QuestRules.StartResult.OK;
    }

    /** The player asks for a quest: by asking who gives it, or by picking it up again in the journal. */
    public static QuestRules.StartResult resume(ServerPlayerEntity player, String questId) {
        var definition = Quests.byId(questId).orElse(null);
        if (definition == null) return QuestRules.StartResult.UNKNOWN;
        var result = QuestTriggers.checkResume(definition, QuestDataAttachment.get(player));
        return result == QuestRules.StartResult.OK ? start(player, questId) : result;
    }

    /** Gives a quest up: it leaves the list with what was done on it, and waits for a new trigger. */
    public static QuestRules.AbandonResult abandon(ServerPlayerEntity player, String questId) {
        var definition = Quests.byId(questId).orElse(null);
        if (definition == null) return QuestRules.AbandonResult.UNKNOWN;
        var data = QuestDataAttachment.get(player);
        if (!data.isActive(questId)) return QuestRules.AbandonResult.NOT_ACTIVE;
        // A rite or a defence under way belongs to an active quest: it goes with it.
        if (QuestEncounters.busy(player.getUuid())) QuestEncounters.forget(player.getServer(), player.getUuid());
        QuestDataAttachment.set(player, QuestTriggers.abandon(definition, data));
        syncToClient(player);
        player.sendMessage(net.minecraft.text.Text.translatable("message.aetheria.quest.abandoned", titleText(definition)), true);
        Aetheria.LOGGER.info("[Quest] abandoned player={} quest={}", player.getUuid(), questId);
        return QuestRules.AbandonResult.OK;
    }

    /**
     * Begins every quest whose moment has come (QuestTriggers) and tells the player once, quietly.
     *
     * @param slain the creature the player has just killed (its kill then counts for the hunt it begins), or null
     */
    static void autoStart(ServerPlayerEntity player, String slain) {
        if (player.isSpectator() || !player.isAlive()) return;
        var before = QuestDataAttachment.get(player);
        var decision = QuestTriggers.evaluate(Quests.all(), before, new Moment(player, slain), VILLAGER_ERRANDS);
        var data = decision.data();
        var begun = new java.util.ArrayList<QuestDefinition>();
        for (String id : decision.begin()) {
            var definition = Quests.byId(id).orElse(null);
            if (definition == null) continue;
            data = data.withActive(id);
            begun.add(definition);
        }
        // Old saves are walked through the new rule once: the chapters they were entitled to begin, with a word of why.
        boolean veteran = before.autostart() < QuestTriggers.VERSION && (!before.claimed().isEmpty() || !before.active().isEmpty());
        if (before.autostart() < QuestTriggers.VERSION) data = data.withAutostart(QuestTriggers.VERSION);
        if (data.equals(before)) return;
        QuestDataAttachment.set(player, data);
        if (veteran) {
            player.sendMessage(net.minecraft.text.Text.translatable("message.aetheria.quest.autostart_notice").formatted(net.minecraft.util.Formatting.GOLD), false);
            Aetheria.LOGGER.info("[Quest] autostart migration player={} begun={}", player.getUuid(), decision.begin());
        }
        // The marks travel with the progress: the journal shows "given up" until the player has really gone away.
        if (begun.isEmpty()) { syncToClient(player); return; }
        for (var definition : begun) begun(player, definition);
        syncToClient(player);
        announce(player, begun);
        Aetheria.LOGGER.info("[Quest] begun player={} quests={}", player.getUuid(), decision.begin());
    }

    /** How far past its own favourite a villager looks for an errand the player has not done yet. */
    private static final int VILLAGER_ERRANDS = 3;

    /** What the server knows about a player at one moment; each look is taken once, and only if a rule asks. */
    private static final class Moment implements QuestTriggers.Facts {
        private final ServerPlayerEntity player;
        private final String slain;
        /** The nearest giver of each kind within LEAVE blocks (story characters by name, the rest by entity type). */
        private Map<String, net.minecraft.entity.Entity> givers;
        private net.minecraft.registry.entry.RegistryEntry<net.minecraft.world.biome.Biome> biome;

        Moment(ServerPlayerEntity player, String slain) { this.player = player; this.slain = slain; }

        private Map<String, net.minecraft.entity.Entity> givers() {
            if (givers != null) return givers;
            givers = new java.util.HashMap<>();
            double reach = QuestTriggers.LEAVE * QuestTriggers.LEAVE;
            // Loaded entities only: a box query never loads or generates a chunk.
            for (var entity : player.getServerWorld().getOtherEntities(player, player.getBoundingBox().expand(QuestTriggers.LEAVE),
                    e -> e.isAlive() && (e instanceof net.minecraft.entity.passive.VillagerEntity || e instanceof com.aetheria.entity.TravelerEntity))) {
                if (entity.squaredDistanceTo(player) > reach) continue;
                String identity = entity instanceof com.aetheria.entity.StoryNpcEntity npc ? npc.identity() : Registries.ENTITY_TYPE.getId(entity.getType()).toString();
                givers.merge(identity, entity, (old, found) -> found.squaredDistanceTo(player) < old.squaredDistanceTo(player) ? found : old);
            }
            return givers;
        }
        @Override public boolean near(String giver) {
            var entity = givers().get(giver);
            return entity != null && entity.squaredDistanceTo(player) <= QuestTriggers.ENTER * QuestTriggers.ENTER;
        }
        @Override public boolean away(String giver) { return !givers().containsKey(giver); }
        @Override public int taste(String giver) {
            var entity = givers().get(giver);
            // The same taste the conversation uses, so the errand that begins is the one the nearest of them asks for.
            return entity == null ? 0 : giver.equals("minecraft:villager") ? entity.getUuid().hashCode() >>> 4 : entity.getUuid().hashCode();
        }
        @Override public boolean holds(String item) { return countItem(player, item) > 0; }
        @Override public boolean inBiome(String id) {
            if (biome == null) biome = player.getWorld().getBiome(player.getBlockPos());
            return id.startsWith("#") ? biome.isIn(net.minecraft.registry.tag.TagKey.of(net.minecraft.registry.RegistryKeys.BIOME, Identifier.of(id.substring(1))))
                    : biome.matchesKey(net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.BIOME, Identifier.of(id)));
        }
        @Override public boolean inStructure(String id) { return QuestService.inStructure(player, id); }
        @Override public boolean met(String creature) {
            if (creature.equals(slain)) return true;
            if (!creature.startsWith("aetheria:")) return false;
            if (com.aetheria.wildlife.FieldJournal.get(player).discovered().contains(creature.substring(creature.indexOf(':') + 1))) return true;
            var id = Identifier.tryParse(creature);
            return id != null && Registries.ENTITY_TYPE.containsId(id) && player.getStatHandler().getStat(net.minecraft.stat.Stats.KILLED.getOrCreateStat(Registries.ENTITY_TYPE.get(id))) > 0;
        }
    }

    /** What a quest hands over the moment it begins, however it began. */
    private static void begun(ServerPlayerEntity player, QuestDefinition definition) {
        // O recado de Mael para a cidade submersa vem com a única coisa que a encontra: a bússola de agulha de pérola.
        if (definition.id().equals(ATLANTIS_QUEST)) {
            var compass = com.aetheria.atlantis.AtlantisSite.compass(player.getServerWorld());
            if (!compass.isEmpty() && !player.giveItemStack(compass)) player.dropItem(compass, false);
        }
        // A quest Convergence de Iara concede um Convergence Vial reutilizável para que todas as 21 classes também possam disparar reações sozinhas.
        if (definition.id().equals("elem_05_convergencia") && com.aetheria.gear.ElementalGear.CONVERGENCE_VIAL != null
                && player.getInventory().count(com.aetheria.gear.ElementalGear.CONVERGENCE_VIAL) == 0) {
            var vial = new ItemStack(com.aetheria.gear.ElementalGear.CONVERGENCE_VIAL);
            if (!player.giveItemStack(vial)) player.dropItem(vial, false);
            player.sendMessage(net.minecraft.text.Text.translatable("message.aetheria.quest.convergence_vial_given").formatted(net.minecraft.util.Formatting.AQUA), false);
        }
    }

    /** One quiet line over the hotbar for everything that began in this pass, and a soft chime. Nothing in the chat. */
    private static void announce(ServerPlayerEntity player, List<QuestDefinition> begun) {
        if (begun.isEmpty()) return;
        var message = switch (begun.size()) {
            case 1 -> net.minecraft.text.Text.translatable("message.aetheria.quest.begun", titleText(begun.get(0)));
            case 2 -> net.minecraft.text.Text.translatable("message.aetheria.quest.begun_two", titleText(begun.get(0)), titleText(begun.get(1)));
            default -> net.minecraft.text.Text.translatable("message.aetheria.quest.begun_many", titleText(begun.get(0)), titleText(begun.get(1)), begun.size() - 2);
        };
        player.sendMessage(message, true);
        player.playSoundToPlayer(net.minecraft.sound.SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, net.minecraft.sound.SoundCategory.PLAYERS, .55F, 1.25F);
    }

    /** The line for "everything is done, but who receives it is not here". */
    public static net.minecraft.text.Text recipientFar(String questId) {
        var definition = Quests.byId(questId).orElse(null);
        String recipient = definition == null ? "" : StoryNpcs.recipient(definition);
        if (recipient.equals("minecraft:villager")) return net.minecraft.text.Text.translatable("message.aetheria.quest.recipient_far.villager");
        if (recipient.equals("aetheria:traveler")) return net.minecraft.text.Text.translatable("message.aetheria.quest.recipient_far.traveler");
        return net.minecraft.text.Text.translatable("message.aetheria.quest.recipient_far", StoryNpcs.NAMES.getOrDefault(recipient, recipient));
    }

    public static QuestRules.ClaimResult claim(ServerPlayerEntity player, String questId) {
        Optional<QuestDefinition> maybe = Quests.byId(questId);
        if (maybe.isEmpty()) {
            return QuestRules.ClaimResult.UNKNOWN;
        }
        return claim(player, questId, true);
    }

    public static QuestRules.ClaimResult claim(ServerPlayerEntity player, String questId, boolean refresh) {
        var maybe = Quests.byId(questId);
        if (maybe.isEmpty()) return QuestRules.ClaimResult.UNKNOWN;
        if (refresh) checkPeriodic(player);
        QuestDefinition definition = maybe.get();
        PlayerQuestData data = QuestDataAttachment.get(player);
        QuestRules.ClaimResult result = QuestRules.checkClaim(definition, data);
        if (result != QuestRules.ClaimResult.OK) {
            return result;
        }
        // Done, but handed in by hand to who asked: say that, not "objectives incomplete".
        if (refresh && !definition.npc().isEmpty() && !StoryNpcs.nearby(player, StoryNpcs.recipient(definition))) return QuestRules.ClaimResult.RECIPIENT_FAR;

        QuestDataAttachment.set(player, QuestTriggers.handedIn(definition, data.withoutActive(definition.id()).withClaimed(definition.id()).withMaterialDelivered(definition.id())));
        grantRewards(player, definition);
        // What this opens begins at once: the next chapter does not wait for the next second.
        autoStart(player, null);
        syncToClient(player);
        if (definition.id().matches("hist_0[3-7]_.*")) {
            String seal=switch(definition.id()){case "hist_03_selo_memoria"->"memory";case "hist_04_selo_cinza"->"ash";case "hist_05_selo_mare"->"tide";case "hist_06_selo_raiz"->"root";default->"void";};
            player.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(10,70,20));
            player.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(net.minecraft.text.Text.translatable("message.aetheria.seal.stabilised."+seal)));
            player.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(net.minecraft.text.Text.translatable("message.aetheria.seal.subtitle")));
            QuestEncounters.flourish(player, QuestEncounters.riteColor(definition.id()));
            Aetheria.LOGGER.info("[Story] stabilized player={} chapter={} seal={}",player.getUuid(),definition.id(),seal);
            notice(player,net.minecraft.text.Text.translatable("message.aetheria.quest.pact_holds"));
        }
        return QuestRules.ClaimResult.OK;
    }

    /** Progresso por morte de mob. Chamado no evento de morte. */
    public static void onKill(ServerPlayerEntity player, String entityTypeId) {
        onKill(player,entityTypeId,"");
    }
    private static void onKill(ServerPlayerEntity player, String entityTypeId,String arena) {
        // A hunt of the journey begins on its first kill, and that kill counts.
        autoStart(player, entityTypeId);
        var before = QuestDataAttachment.get(player);
        PlayerQuestData data = QuestDataAttachment.get(player);
        if (java.util.Set.of("aetheria:herobrine", "aetheria:astral_sentinel", "aetheria:cinder_archon", "aetheria:tide_warden", "aetheria:root_herald", "aetheria:void_echo", "aetheria:abyssal_leviathan", "aetheria:root_warden").contains(entityTypeId) || entityTypeId.startsWith("aetheria:") && com.aetheria.util.UnderworldRules.health(entityTypeId.substring(9)) > 200) {
            data = data.withProgress("__boss_" + entityTypeId, 0, 1);
            QuestDataAttachment.set(player, data);
        }
        if (data.active().isEmpty()) {
            return;
        }
        boolean changed = false;

        for (String questId : data.active()) {
            Optional<QuestDefinition> maybe = Quests.byId(questId);
            if (maybe.isEmpty()) {
                continue;
            }
            QuestDefinition definition = maybe.get();
            for (int index = 0; index < definition.objectives().size(); index++) {
                QuestObjective objective = definition.objectives().get(index);
                if (objective.type()==QuestObjectiveType.DEFEAT_BOSS && !QuestRules.campaignArenaMatches(definition.id(),arena)) continue;
                if (!QuestRules.stepOpen(definition, data, index) || (objective.type() != QuestObjectiveType.KILL_MOB && objective.type() != QuestObjectiveType.DEFEAT_BOSS) || !objective.target().equals(entityTypeId)) {
                    continue;
                }
                int current = data.progress(definition.id(), index);
                if (current >= objective.count()) {
                    continue;
                }
                data = data.withProgress(definition.id(), index, current + 1);
                changed = true;
            }
        }

        if (changed) {
            QuestDataAttachment.set(player, data);
            notifyProgress(player, before, data);
            syncToClient(player);
        }
    }

    // ------------------------------------------------------------------ objetivos novos (Fase 6)
    @FunctionalInterface
    private interface StepCredit { int credit(QuestDefinition quest, int index, QuestObjective step); }

    /**
     * Soma, em cada passo aberto do tipo dado, o que a regra conceder. Passos de contagem alta (habilidades, reações)
     * só avisam o jogador quando terminam; o rastreador mostra a contagem a cada sincronização.
     */
    private static boolean credit(ServerPlayerEntity player, QuestObjectiveType type, boolean quiet, StepCredit rule) {
        var before = QuestDataAttachment.get(player);
        if (before.active().isEmpty()) return false;
        var data = before; boolean finished = false;
        for (String questId : before.active()) {
            var q = Quests.byId(questId).orElse(null);
            if (q == null) continue;
            for (int i = 0; i < q.objectives().size(); i++) {
                var step = q.objectives().get(i);
                if (step.type() != type || !QuestRules.stepOpen(q, data, i)) continue;
                int current = data.progress(questId, i);
                if (current >= step.count()) continue;
                int add = rule.credit(q, i, step);
                if (add <= 0) continue;
                int next = Math.min(step.count(), current + add);
                data = data.withProgress(questId, i, next);
                finished |= next >= step.count();
            }
        }
        if (data.equals(before)) return false;
        QuestDataAttachment.set(player, data);
        if (!quiet || finished) notifyProgress(player, before, data);
        syncToClient(player);
        return true;
    }

    /** Leva um passo específico ao valor dado (ritos e defesas, que sabem de qual missão são). Nunca recua. */
    static void setStep(ServerPlayerEntity player, String questId, int index, int value) {
        var before = QuestDataAttachment.get(player);
        var q = Quests.byId(questId).orElse(null);
        if (q == null || !before.isActive(questId) || index < 0 || index >= q.objectives().size() || !QuestRules.stepOpen(q, before, index)) return;
        int capped = Math.min(q.objectives().get(index).count(), value);
        if (capped <= before.progress(questId, index)) return;
        var data = before.withProgress(questId, index, capped);
        QuestDataAttachment.set(player, data);
        notifyProgress(player, before, data);
        syncToClient(player);
    }

    /** Uma habilidade de classe foi lançada (CombatFeed, thread do servidor). */
    static void onAbility(ServerPlayerEntity player, com.aetheria.character.CharacterCatalog.Ability ability) {
        if (QuestDataAttachment.get(player).active().isEmpty()) return;
        String element = com.aetheria.util.AbilityMath.element(ability.effect());
        credit(player, QuestObjectiveType.USE_ABILITY, true,
                (q, i, step) -> QuestProgressRules.abilityMatches(step.target(), ability.owner(), ability.id(), ability.effect(), element) ? 1 : 0);
    }

    /** Uma reação elemental foi disparada: conta para quem a disparou e para os companheiros de clã por perto. */
    static void onReaction(ServerPlayerEntity player, com.aetheria.util.ComboRules.Reaction reaction) {
        reactionCredit(player, reaction, true);
        double range = QuestProgressRules.ALLY_RANGE * QuestProgressRules.ALLY_RANGE;
        for (var other : player.getServerWorld().getPlayers(o -> o != player && o.isAlive() && o.squaredDistanceTo(player) <= range && com.aetheria.social.Clans.allied(player, o)))
            reactionCredit(other, reaction, false);
    }

    private static void reactionCredit(ServerPlayerEntity player, com.aetheria.util.ComboRules.Reaction reaction, boolean own) {
        if (QuestDataAttachment.get(player).active().isEmpty()) return;
        credit(player, QuestObjectiveType.TRIGGER_COMBO, false, (q, i, step) -> QuestProgressRules.reactionMatches(step.target(), reaction.kind()) ? 1 : 0);
        // Quem aprende a combinar avança mais depressa nas lições de habilidade (só a reação do próprio jogador).
        if (own) credit(player, QuestObjectiveType.USE_ABILITY, true, (q, i, step) -> QuestProgressRules.reactionBonus(step.target()));
    }

    /** Registra criação/forja em estações próprias do mod ou serviços de ferreiro para que os passos CRAFT_ITEM contem imediatamente. */
    public static void recordCraft(ServerPlayerEntity player, Item item, int count) {
        if (player == null || item == null || count <= 0) return;
        player.increaseStat(net.minecraft.stat.Stats.CRAFTED.getOrCreateStat(item), count);
        checkPeriodic(player);
    }

    private static int craftedCount(ServerPlayerEntity player, String itemId) {
        var id = Identifier.tryParse(itemId);
        if (id == null || !Registries.ITEM.containsId(id)) return 0;
        return player.getStatHandler().getStat(net.minecraft.stat.Stats.CRAFTED.getOrCreateStat(Registries.ITEM.get(id)));
    }

    /** Progresso por conclusao de provacao. */
    public static void onTrialComplete(ServerPlayerEntity player, String trialId) {
        var before = QuestDataAttachment.get(player);
        PlayerQuestData data = QuestDataAttachment.get(player).withProgress("__trial_" + trialId, 0, 1);
        QuestDataAttachment.set(player, data);
        progressTrial(player, before, data, trialId);
    }

    /**
     * Um feito que conta só para as missões ativas agora (ex.: city_raid, uma cidade defendida de um ataque): não fica
     * lembrado, então uma missão aceita depois pede um feito novo.
     */
    public static void onEvent(ServerPlayerEntity player, String trialId) {
        var data = QuestDataAttachment.get(player);
        progressTrial(player, data, data, trialId);
    }

    private static void progressTrial(ServerPlayerEntity player, PlayerQuestData before, PlayerQuestData data, String trialId) {
        if (data.active().isEmpty()) {
            return;
        }
        boolean changed = false;

        for (String questId : data.active()) {
            Optional<QuestDefinition> maybe = Quests.byId(questId);
            if (maybe.isEmpty()) {
                continue;
            }
            QuestDefinition definition = maybe.get();
            for (int index = 0; index < definition.objectives().size(); index++) {
                QuestObjective objective = definition.objectives().get(index);
                if (objective.type() != QuestObjectiveType.CLEAR_TRIAL
                        || !objective.target().equals(trialId)) {
                    continue;
                }
                if (data.progress(definition.id(), index) >= objective.count()) {
                    continue;
                }
                data = data.withProgress(definition.id(), index, objective.count());
                changed = true;
            }
        }

        if (changed) {
            QuestDataAttachment.set(player, data);
            notifyProgress(player, before, data);
            syncToClient(player);
        }
    }

    /** Recalcula objetivos de estado: nivel e itens no inventario. */
    public static void checkPeriodic(ServerPlayerEntity player) {
        if (player.age >= SETTLE_TICKS) autoStart(player, null);
        var before = QuestDataAttachment.get(player);
        PlayerQuestData data = QuestDataAttachment.get(player);
        // Repõe uma vez as recompensas físicas de quests antigas concluídas; nunca concede o XP delas duas vezes.
        for (String id : data.claimed()) {
            var old = Quests.byId(id);
            if (old.isPresent() && !data.materialDelivered(id)) {
                data = data.withMaterialDelivered(id);
                QuestDataAttachment.set(player, data);
                grantMaterial(player, old.get());
            }
        }
        if (data.active().isEmpty()) return;
        int level = StatsAttachment.get(player).level();
        boolean changed = false;

        for (String questId : data.active()) {
            Optional<QuestDefinition> maybe = Quests.byId(questId);
            if (maybe.isEmpty()) {
                continue;
            }
            QuestDefinition definition = maybe.get();
            for (int index = 0; index < definition.objectives().size(); index++) {
                QuestObjective objective = definition.objectives().get(index);
                if (!QuestRules.stepOpen(definition, data, index)) continue;
                int target;
                switch (objective.type()) {
                    case REACH_LEVEL -> target = level;
                    case COLLECT_ITEM -> target = definition.sequential() ? Math.max(data.progress(definition.id(), index), countItem(player, objective.target())) : countItem(player, objective.target());
                    case REACH_LOCATION -> target = Math.max(data.progress(definition.id(), index), atLocation(player, objective.target()) ? objective.count() : 0);
                    case VISIT_BIOME -> target = Math.max(data.progress(definition.id(), index), inBiome(player, objective.target()) ? 1 : 0);
                    case VISIT_STRUCTURE -> target = Math.max(data.progress(definition.id(), index), inStructure(player, objective.target()) ? 1 : 0);
                    case CLEAR_TRIAL -> {
                        // O pacto com um dragão não tem evento próprio: é visto aqui, com o dragão domado por perto.
                        if (objective.target().equals(QuestEncounters.DRAGON_PACT) && data.progress("__trial_" + QuestEncounters.DRAGON_PACT, 0) == 0 && QuestEncounters.dragonPact(player))
                            data = data.withProgress("__trial_" + QuestEncounters.DRAGON_PACT, 0, 1);
                        target = Math.max(data.progress(definition.id(), index), data.progress("__trial_" + objective.target(), 0));
                    }
                    case OBSERVE_CREATURE -> target = Math.max(data.progress(definition.id(), index), QuestProgressRules.observed(objective.target(), com.aetheria.wildlife.FieldJournal.get(player).discovered()));
                    case CRAFT_ITEM -> {
                        int made = craftedCount(player, objective.target()), stored = data.craftBaseline(definition.id(), index);
                        if (stored == 0) { data = data.withCraftBaseline(definition.id(), index, QuestProgressRules.craftBaseline(made)); changed = true; continue; }
                        target = Math.max(data.progress(definition.id(), index), QuestProgressRules.crafted(made, stored));
                    }
                    case DEFEND_POINT -> {
                        // Os guardiões chegam quando o defensor está no círculo (nada a consultar enquanto uma onda está em curso).
                        if (data.progress(definition.id(), index) < objective.count() && !QuestEncounters.busy(player.getUuid())) {
                            var anchor = StoryLocations.resolve(objective.target(), StoryLocations.anchors(player.getServer()));
                            double radius = Double.parseDouble(objective.target().split(";")[4]);
                            if (anchor != null && player.getWorld().getRegistryKey().getValue().toString().equals(anchor.dimension()) && player.getPos().squaredDistanceTo(anchor.position()) <= radius * radius)
                                QuestEncounters.defend(player, definition, index, objective, anchor);
                        }
                        continue;
                    }
                    case KILL_MOB -> {
                        if (data.progress("__boss_" + objective.target(), 0) == 0) continue;
                        target = Math.max(data.progress(definition.id(), index), 1);
                    }
                    default -> {
                        continue;
                    }
                }
                int capped = Math.min(target, objective.count());
                if (capped != data.progress(definition.id(), index)) {
                    data = data.withProgress(definition.id(), index, capped);
                    changed = true;
                }
            }
        }

        if (changed) {
            QuestDataAttachment.set(player, data);
            notifyProgress(player, before, data);
            syncToClient(player);
        }
    }

    public static void reset(ServerPlayerEntity player) {
        QuestDataAttachment.set(player, PlayerQuestData.empty());
        syncToClient(player);
    }

    /** O catálogo e as âncoras que cada jogador recebeu por último; uma nova entidade de jogador (entrada, respawn) os recebe de novo. */
    private static final Map<ServerPlayerEntity, String> SENT_CATALOG = new java.util.WeakHashMap<>();
    private static Object encodedFor;
    private static String encodedCatalog;

    public static void syncToClient(ServerPlayerEntity player) {
        PlayerQuestData data = QuestDataAttachment.get(player);
        var definitions = Quests.dataDefinitions();
        if (definitions != encodedFor) { encodedCatalog = QuestJson.encode(definitions); encodedFor = definitions; }
        String anchors = new com.google.gson.Gson().toJson(StoryLocations.anchors(player.getServer()));
        // O progresso muda a cada poucos segundos; o catálogo só na entrada, no reload ou quando surge uma cidade ou um selo.
        String signature = System.identityHashCode(encodedCatalog) + "|" + anchors;
        if (!signature.equals(SENT_CATALOG.get(player))) {
            ServerPlayNetworking.send(player, new com.aetheria.network.QuestCatalogPayload(encodedCatalog, anchors));
            SENT_CATALOG.put(player, signature);
        }
        ServerPlayNetworking.send(player, new QuestSyncPayload(
                StatsAttachment.get(player).level(),
                List.copyOf(data.active()),
                List.copyOf(data.claimed()),
                Map.copyOf(data.progress())));
    }

    private static int countItem(ServerPlayerEntity player, String itemId) {
        Identifier identifier = Identifier.tryParse(itemId);
        if (identifier == null) {
            return 0;
        }
        Item item = Registries.ITEM.get(identifier);
        int total = 0;
        for (int slot = 0; slot < player.getInventory().size(); slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            if (!stack.isEmpty() && stack.getItem() == item) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void grantRewards(ServerPlayerEntity player, QuestDefinition definition) {
        if (definition.rewardXp() > 0) {
            PlayerStats stats = StatsAttachment.get(player);
            StatsService.set(player, stats.gainXp(definition.rewardXp()));
        }
        if (definition.rewardPoints() > 0) {
            var stats = StatsAttachment.get(player);
            StatsService.set(player, stats.withPoints(stats.statPoints() + definition.rewardPoints(), stats.skillPoints()));
        }
        grantMaterial(player, definition);
        notice(player, net.minecraft.text.Text.translatable("message.aetheria.quest.done", titleText(definition)));
        player.sendMessage(net.minecraft.text.Text.translatable("message.aetheria.quest.completed", definition.rewardXp()), false);
        com.aetheria.registry.ModSounds.song(player, "quest");
    }

    private static boolean inBiome(ServerPlayerEntity p, String id) {
        var biome = p.getWorld().getBiome(p.getBlockPos());
        return id.startsWith("#") ? biome.isIn(net.minecraft.registry.tag.TagKey.of(net.minecraft.registry.RegistryKeys.BIOME, Identifier.of(id.substring(1))))
                : biome.matchesKey(net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.BIOME, Identifier.of(id)));
    }
    static boolean inStructure(ServerPlayerEntity p, String id) {
        return p.getServerWorld().getStructureAccessor().getStructureContaining(p.getBlockPos(),
                net.minecraft.registry.tag.TagKey.of(net.minecraft.registry.RegistryKeys.STRUCTURE, Identifier.of(id))).hasChildren();
    }
    private static void grantMaterial(ServerPlayerEntity player, QuestDefinition definition) {
        for (var reward : definition.items()) {
            var item = Registries.ITEM.get(Identifier.of(reward.item()));
            var stack = new ItemStack(item, reward.count());
            player.giveItemStack(stack);
            if (!stack.isEmpty()) player.dropItem(stack, false);
        }
    }

    /** A quest's name for a message: the journey's are translated by whoever reads them (never by the server). */
    private static net.minecraft.text.Text titleText(QuestDefinition q) {
        return q.title().isEmpty() ? net.minecraft.text.Text.translatable(q.titleKey()) : net.minecraft.text.Text.literal(q.title());
    }
    private static void notice(ServerPlayerEntity p, net.minecraft.text.Text message) {
        p.sendMessage(message, true);
        p.playSound(net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), .35F, 1.2F);
    }
    private static void notifyProgress(ServerPlayerEntity p, PlayerQuestData before, PlayerQuestData after) {
        for (var id : after.active()) {
            var q = Quests.byId(id).orElse(null);
            if (q == null) continue;
            boolean changed = false;
            for (int i = 0; i < q.objectives().size(); i++) if (before.progress(id, i) != after.progress(id, i)) changed = true;
            if (changed) notice(p, net.minecraft.text.Text.translatable(QuestRules.isComplete(q, after) ? "message.aetheria.quest.objectives_done" : "message.aetheria.quest.updated", titleText(q)));
        }
    }
    private static boolean atLocation(ServerPlayerEntity p, String target) {
        var parts = target.split(";");
        if (parts.length != 5) return false;
        var anchor=StoryLocations.resolve(target,StoryLocations.anchors(p.getServer()));
        if(anchor==null||!p.getWorld().getRegistryKey().getValue().toString().equals(anchor.dimension()))return false;
        var center = anchor.position();
        double radius = Double.parseDouble(parts[4]);
        return p.getPos().squaredDistanceTo(center) <= radius * radius;
    }
    private static boolean matchesNpc(net.minecraft.entity.Entity entity, String id) {
        return (entity instanceof net.minecraft.entity.passive.MerchantEntity || entity instanceof com.aetheria.entity.TravelerEntity) &&
                (Registries.ENTITY_TYPE.getId(entity.getType()).toString().equals(id) || entity.getCommandTags().contains("aetheria_npc_" + id));
    }
    /** Viajantes tratam o próprio clique direito; os recados deles ainda contam a conversa. */
    public static void talkedTo(ServerPlayerEntity p, net.minecraft.entity.Entity npc) { interact(p, npc); }
    /** Chamado apenas a partir de uma interação real no servidor, com alcance verificado; nenhum payload de progresso do cliente. */
    private static boolean interact(ServerPlayerEntity p, net.minecraft.entity.Entity npc) {
        if (!p.isAlive() || p.isSpectator() || !npc.isAlive() || p.squaredDistanceTo(npc) > 36 || !p.canSee(npc)) return false;
        var before = QuestDataAttachment.get(p); var data = before;
        for (var id : before.active()) {
            var q = Quests.byId(id).orElse(null); if (q == null) continue;
            for (int i = 0; i < q.objectives().size(); i++) {
                var step = q.objectives().get(i);
                if (!QuestRules.stepOpen(q, data, i) || data.progress(id, i) >= step.count()) continue;
                if (step.type() == QuestObjectiveType.TALK_NPC && matchesNpc(npc, step.target())) {
                    data = data.withProgress(id, i, Math.min(step.count(), data.progress(id, i) + 1));
                } else if (step.type() == QuestObjectiveType.DELIVER_ITEM && matchesNpc(npc, step.npc()) && countItem(p, step.target()) >= step.count()) {
                    var item = Registries.ITEM.get(Identifier.of(step.target())); int remaining = step.count();
                    for (int slot = 0; slot < p.getInventory().size() && remaining > 0; slot++) {
                        var stack = p.getInventory().getStack(slot);
                        if (stack.isOf(item)) { int n = Math.min(remaining, stack.getCount()); stack.decrement(n); remaining -= n; }
                    }
                    data = data.withProgress(id, i, step.count());
                } else continue;
                if (q.npc().isEmpty() && !q.dialogue().isEmpty()) p.sendMessage(net.minecraft.text.Text.literal(npc.getName().getString() + ": " + q.dialogue().get(Math.min(i, q.dialogue().size() - 1))), false);
                break; // No máximo um passo por quest e por interação.
            }
        }
        if (data.equals(before)) return false;
        QuestDataAttachment.set(p, data); notifyProgress(p, before, data); syncToClient(p); return true;
    }


    public static void init() {
        QuestDataAttachment.init();
        QuestLoader.init();
        net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((p, world, hand, entity, hit) -> {
            if (hand != net.minecraft.util.Hand.MAIN_HAND) return net.minecraft.util.ActionResult.PASS;
            if (p instanceof ServerPlayerEntity sp && entity instanceof com.aetheria.entity.StoryNpcEntity npc) {
                interact(sp,npc); StoryNpcs.open(sp,npc,0); return net.minecraft.util.ActionResult.SUCCESS;
            }
            // Villagers and wandering traders talk first; sneaking goes straight to the vanilla trade screen. The Echo Guide
            // is a villager underneath but has its own conversation (exploration/GuideService): it is left to its own hands.
            if ((entity instanceof net.minecraft.entity.passive.VillagerEntity || entity instanceof net.minecraft.entity.passive.WanderingTraderEntity)
                    && !(entity instanceof com.aetheria.entity.EchoGuideEntity) && !p.isSneaking()) {
                if (p instanceof ServerPlayerEntity sp && entity instanceof net.minecraft.entity.passive.MerchantEntity merchant && !com.aetheria.dialogue.VillagerTalk.trading(sp)) {
                    interact(sp, entity); com.aetheria.dialogue.VillagerTalk.open(sp, merchant);
                }
                return net.minecraft.util.ActionResult.SUCCESS;
            }
            if (p instanceof ServerPlayerEntity serverPlayer && interact(serverPlayer, entity)) return net.minecraft.util.ActionResult.SUCCESS;
            return net.minecraft.util.ActionResult.PASS;
        });

        ServerTickEvents.END_SERVER_TICK.register(QuestService::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(QuestEncounters::tick);
        com.aetheria.character.CombatFeed.onCast(QuestService::onAbility);
        com.aetheria.character.CombatFeed.onReaction(QuestService::onReaction);
        // Um rito: um clique direito real num bloco dentro do círculo de um passo INTERACT_RITUAL aberto.
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((p, world, hand, hit) -> {
            if (hand != net.minecraft.util.Hand.MAIN_HAND || !(p instanceof ServerPlayerEntity sp) || QuestDataAttachment.get(sp).active().isEmpty()) return net.minecraft.util.ActionResult.PASS;
            return QuestEncounters.touch(sp, hit.getBlockPos()) ? net.minecraft.util.ActionResult.SUCCESS : net.minecraft.util.ActionResult.PASS;
        });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> QuestEncounters.forget(server, handler.player.getUuid()));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> QuestEncounters.clear());

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (source.getAttacker() instanceof ServerPlayerEntity player) {
                Identifier typeId = Registries.ENTITY_TYPE.getId(entity.getType());
                String arena = com.aetheria.city.SealSanctuaries.arenaOf(entity);
                onKill(player, typeId.toString(), arena);
                // A boss is beaten by everyone in the fight, not only by whoever dealt the last blow (F5): each player
                // still near it (48 blocks, alive, not a spectator) gets the step of the quest too.
                if (entity.getMaxHealth() >= 300 && entity.getWorld() instanceof net.minecraft.server.world.ServerWorld bossWorld)
                    for (ServerPlayerEntity other : bossWorld.getPlayers(o -> o != player && o.isAlive() && !o.isSpectator() && o.squaredDistanceTo(entity) < 48 * 48))
                        onKill(other, typeId.toString(), arena);
                var spec = com.aetheria.wildlife.CreatureCatalog.spec(entity.getType());
                if (entity instanceof net.minecraft.entity.mob.HostileEntity || spec != null && spec.hostile()) {
                    int xp = entity.getMaxHealth() >= 300 ? 180 : entity.getMaxHealth() >= 100 ? 35 : 8;
                    StatsService.set(player, StatsAttachment.get(player).gainXp(xp));
                }
            }
        });

        Aetheria.LOGGER.info("[Aetheria] Motor de missoes ativo ({} missoes).", Quests.all().size());
    }

    private static void tickServer(MinecraftServer server) {
        if (server.getTicks() % PERIODIC_INTERVAL_TICKS != 0) {
            return;
        }
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            checkPeriodic(player);
        }
    }

    private QuestService() {
    }
}
