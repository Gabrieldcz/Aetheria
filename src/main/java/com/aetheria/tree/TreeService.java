package com.aetheria.tree;

import com.aetheria.Aetheria;
import com.aetheria.network.TreeSyncPayload;
import com.aetheria.skills.PlayerSkillData;
import com.aetheria.skills.SkillDataAttachment;
import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Desbloqueio de nos, aplicacao dos efeitos e respec.
 *
 * <p>Toda validacao roda no servidor. O cliente so pede; a resposta vem por sync.</p>
 */
public final class TreeService {

    private static final Identifier MODIFIER_PREFIX = Identifier.of(Aetheria.MOD_ID, "tree");

    public static TreeRules.Result unlock(ServerPlayerEntity player, String nodeId) {
        if(com.aetheria.character.CharacterCatalog.talent(nodeId)!=null)return com.aetheria.character.CharacterService.unlock(player,nodeId);
        if(com.aetheria.character.CharacterService.get(player).chosen())return TreeRules.Result.MISSING_PREREQUISITE;
        Optional<TreeNode> maybeNode = SkillTree.byId(nodeId);
        if (maybeNode.isEmpty()) {
            return TreeRules.Result.UNKNOWN_NODE;
        }
        TreeNode node = maybeNode.get();
        PlayerSkillData data = SkillDataAttachment.get(player);
        int level = StatsAttachment.get(player).level();

        TreeRules.Result result = TreeRules.check(node, Set.copyOf(data.nodes()), data.skillPoints(), level);
        if (result != TreeRules.Result.OK) {
            return result;
        }

        PlayerSkillData updated = data
                .withNode(node.id())
                .withSkillPoints(data.skillPoints() - node.cost());
        if (node.effect().grantsSkill()) {
            updated = updated.withLearned(node.effect().skillId());
        }
        SkillDataAttachment.set(player, updated);
        applyNodeEffect(player, node);
        syncToClient(player);
        return TreeRules.Result.OK;
    }

    /**
     * Devolve todos os pontos gastos e volta ao estado inicial.
     *
     * @return quantidade de pontos devolvida
     */
    public static int respec(ServerPlayerEntity player) {
        if(com.aetheria.character.CharacterService.get(player).chosen()){
            var before=com.aetheria.skills.SkillDataAttachment.get(player).skillPoints();
            if(!com.aetheria.character.CharacterService.reset(player))return 0;
            return com.aetheria.skills.SkillDataAttachment.get(player).skillPoints()-before;
        }
        PlayerSkillData data = SkillDataAttachment.get(player);

        int refund = 0;
        for (String nodeId : data.nodes()) {
            if (nodeId.equals(SkillTree.ROOT_ID)) {
                continue;
            }
            Optional<TreeNode> node = SkillTree.byId(nodeId);
            if (node.isPresent()) {
                refund += node.get().cost();
            }
        }

        clearAllModifiers(player);
        SkillDataAttachment.set(player, data.withProgress(
                data.skillPoints() + refund, List.of(), List.of(SkillTree.ROOT_ID)));
        syncToClient(player);
        return refund;
    }

    /**
     * Reconstroi o aprendizado a partir dos nos e reaplica os efeitos.
     *
     * <p>Chamado no login: se o jogador veio de uma versao anterior, ou se o catalogo
     * mudou, o estado derivado e recalculado em vez de confiado.</p>
     */
    public static void recompute(ServerPlayerEntity player) {
        if(com.aetheria.character.CharacterService.get(player).chosen()){com.aetheria.character.CharacterService.recompute(player);syncToClient(player);return;}
        PlayerSkillData data = SkillDataAttachment.get(player);
        Set<String> unlocked = new HashSet<>(data.nodes());
        if (!unlocked.contains(SkillTree.ROOT_ID)) {
            unlocked.add(SkillTree.ROOT_ID);
        }

        List<String> learned = SkillTree.all().stream()
                .filter(node -> unlocked.contains(node.id()))
                .filter(node -> node.effect().grantsSkill())
                .map(node -> node.effect().skillId())
                .distinct()
                .toList();

        SkillDataAttachment.set(player, data.withProgress(
                data.skillPoints(), learned, List.copyOf(unlocked)));

        for (TreeNode node : SkillTree.all()) {
            if (unlocked.contains(node.id())) {
                applyNodeEffect(player, node);
            }
        }
        syncToClient(player);
    }

    public static void syncToClient(ServerPlayerEntity player) {
        PlayerSkillData data = SkillDataAttachment.get(player);
        ServerPlayNetworking.send(player, new TreeSyncPayload(
                data.skillPoints(),
                StatsAttachment.get(player).level(),
                List.copyOf(data.nodes())));
    }

    private static void applyNodeEffect(ServerPlayerEntity player, TreeNode node) {
        if (!node.effect().modifiesAttribute()) {
            return;
        }
        RegistryEntry<EntityAttribute> attribute = attributeFor(node.effect().kind());
        if (attribute == null) {
            return;
        }
        StatsService.setModifier(player, attribute, modifierId(node.id()), node.effect().value());
    }

    private static void clearAllModifiers(ServerPlayerEntity player) {
        for (TreeNode node : SkillTree.all()) {
            if (!node.effect().modifiesAttribute()) {
                continue;
            }
            RegistryEntry<EntityAttribute> attribute = attributeFor(node.effect().kind());
            if (attribute != null) {
                StatsService.clearModifier(player, attribute, modifierId(node.id()));
            }
        }
    }

    private static Identifier modifierId(String nodeId) {
        return Identifier.of(Aetheria.MOD_ID, MODIFIER_PREFIX.getPath() + "/" + nodeId);
    }

    private static RegistryEntry<EntityAttribute> attributeFor(NodeEffectKind kind) {
        return switch (kind) {
            case MAX_HEALTH -> EntityAttributes.GENERIC_MAX_HEALTH;
            case ATTACK_DAMAGE -> EntityAttributes.GENERIC_ATTACK_DAMAGE;
            case MOVEMENT_SPEED -> EntityAttributes.GENERIC_MOVEMENT_SPEED;
            case LUCK -> EntityAttributes.GENERIC_LUCK;
            case NONE, GRANT_SKILL -> null;
        };
    }

    private TreeService() {
    }
}
