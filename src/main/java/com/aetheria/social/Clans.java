package com.aetheria.social;

import com.aetheria.character.CharacterCatalog;
import com.aetheria.character.CharacterService;
import com.aetheria.network.ClanActionPayload;
import com.aetheria.network.ClanSyncPayload;
import com.aetheria.network.PartyHudPayload;
import com.aetheria.stats.StatsAttachment;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.PersistentState;

import java.util.*;

/**
 * Clãs 2.0: grupos cooperativos de RPG com proteção compartilhada, gerenciamento por interface ({@code /cla menu} / ClanScreen),
 * lema e cor de brasão editáveis, chat de clã dedicado ({@code /c <msg>}), HUD de grupo leve na mesma dimensão,
 * e crédito cooperativo compartilhado em eventos do mundo, campeões elementais e invasões de cidades.
 */
public final class Clans {
    public static final int MAX_MEMBERS = 12, INVITE_TICKS = 1200, MAX_MOTTO_LEN = 48, DEFAULT_COLOR = 0xE8C46A;
    public static final int[] CREST_COLORS = {0xE8C46A, 0xD94B4B, 0x4A90E2, 0x52B788, 0xA86CE8, 0xE68A3E, 0x3EC1D3, 0xE8E2D4};
    public static final List<String> CREST_NAMES = List.of("gold", "crimson", "azure", "emerald", "amethyst", "amber", "cyan", "ivory");

    record Invite(String clan, UUID from, long expires) {}
    private static final Map<UUID, Invite> INVITES = new HashMap<>();
    /** Acompanha quais jogadores têm no momento um PartyHud não vazio, para enviarmos um único packet de limpeza quando os aliados saem. */
    private static final Set<UUID> PARTY_SHOWN = new HashSet<>();
    private static State cached;

    public static final class State extends PersistentState {
        private static final Type<State> TYPE = new Type<>(State::new, State::read, null);
        /** Clan name (as typed) -> leader first, then members. */
        final Map<String, List<UUID>> clans = new LinkedHashMap<>();
        /** Jogador -> nome do clã: consulta O(1) em todo evento de dano. */
        final Map<UUID, String> member = new HashMap<>();
        /** Lema e cor RGB do brasão do clã, opcionais (compatíveis com saves mais antigos). */
        final Map<String, String> mottos = new HashMap<>();
        final Map<String, Integer> colors = new HashMap<>();

        private static State read(NbtCompound n, RegistryWrapper.WrapperLookup l) {
            var s = new State();
            var all = n.getCompound("clans");
            for (String name : all.getKeys()) {
                var list = new ArrayList<UUID>();
                for (var e : all.getList(name, NbtElement.STRING_TYPE)) {
                    try { list.add(UUID.fromString(e.asString())); } catch (IllegalArgumentException ignored) {}
                }
                if (list.isEmpty()) continue;
                s.clans.put(name, list);
                for (var id : list) s.member.put(id, name);
            }
            var m = n.getCompound("mottos");
            for (String name : m.getKeys()) if (s.clans.containsKey(name)) s.mottos.put(name, sanitizeMotto(m.getString(name)));
            var c = n.getCompound("colors");
            for (String name : c.getKeys()) if (s.clans.containsKey(name)) s.colors.put(name, c.getInt(name));
            return s;
        }

        @Override
        public NbtCompound writeNbt(NbtCompound n, RegistryWrapper.WrapperLookup l) {
            var all = new NbtCompound();
            clans.forEach((name, list) -> {
                var t = new NbtList();
                for (var id : list) t.add(NbtString.of(id.toString()));
                all.put(name, t);
            });
            n.put("clans", all);
            var m = new NbtCompound();
            mottos.forEach((k, v) -> { if (clans.containsKey(k) && v != null && !v.isEmpty()) m.putString(k, v); });
            n.put("mottos", m);
            var c = new NbtCompound();
            colors.forEach((k, v) -> { if (clans.containsKey(k)) c.putInt(k, v); });
            n.put("colors", c);
            return n;
        }
    }

    static State state(MinecraftServer s) {
        if (cached == null) cached = s.getOverworld().getPersistentStateManager().getOrCreate(State.TYPE, "aetheria_clans");
        return cached;
    }

    /** Sanitizador puro de lema: remove códigos de formatação legados e limita o tamanho de forma limpa. */
    public static String sanitizeMotto(String raw) {
        if (raw == null) return "";
        String cleaned = raw.replaceAll("§.", "").replace("§", "").replace('\n', ' ').replace('\r', ' ').trim();
        return cleaned.length() > MAX_MOTTO_LEN ? cleaned.substring(0, MAX_MOTTO_LEN).trim() : cleaned;
    }

    /** Resolve uma cor de brasão da lista curada pelo nome (ou passa para a próxima se vazio/desconhecido). */
    public static int colorByName(String name) {
        if (name == null) return DEFAULT_COLOR;
        String key = name.trim().toLowerCase(Locale.ROOT);
        int idx = CREST_NAMES.indexOf(key);
        return idx >= 0 ? CREST_COLORS[idx] : DEFAULT_COLOR;
    }

    public static int nextColor(int current) {
        for (int i = 0; i < CREST_COLORS.length; i++) {
            if (CREST_COLORS[i] == current) return CREST_COLORS[(i + 1) % CREST_COLORS.length];
        }
        return CREST_COLORS[0];
    }

    /** O clã de um jogador, ou null. */
    public static String clanOf(MinecraftServer s, UUID player) { return s == null ? null : state(s).member.get(player); }
    public static String mottoOf(MinecraftServer s, String clan) { return s == null || clan == null ? "" : state(s).mottos.getOrDefault(clan, ""); }
    public static int colorOf(MinecraftServer s, String clan) { return s == null || clan == null ? DEFAULT_COLOR : state(s).colors.getOrDefault(clan, DEFAULT_COLOR); }

    /** Verdadeiro quando os dois jogadores compartilham um clã (um jogador é sempre aliado de si mesmo). */
    public static boolean allied(ServerPlayerEntity a, ServerPlayerEntity b) {
        if (a == b) return true;
        var s = a.getServer();
        if (s == null) return false;
        String c = state(s).member.get(a.getUuid());
        return c != null && c.equals(state(s).member.get(b.getUuid()));
    }

    /** Retorna os colegas de clã vivos, na mesma dimensão, a até {@code radius} blocos de {@code origin} (sempre incluindo {@code origin}). */
    public static List<ServerPlayerEntity> alliesNear(ServerWorld w, ServerPlayerEntity origin, double radius) {
        if (origin == null || w == null) return List.of();
        var s = w.getServer();
        String clan = clanOf(s, origin.getUuid());
        if (clan == null) return List.of(origin);
        double r2 = radius * radius;
        var out = new ArrayList<ServerPlayerEntity>();
        out.add(origin);
        for (UUID id : state(s).clans.getOrDefault(clan, List.of())) {
            if (id.equals(origin.getUuid())) continue;
            var mate = s.getPlayerManager().getPlayer(id);
            if (mate != null && mate.isAlive() && !mate.isSpectator() && mate.getServerWorld() == w && mate.squaredDistanceTo(origin) <= r2) {
                out.add(mate);
            }
        }
        return out;
    }

    /** O jogador por trás de um golpe: o próprio atacante, ou o dono da flecha, tridente ou feitiço que acertou. */
    static ServerPlayerEntity culprit(Entity attacker, Entity direct) {
        if (attacker instanceof ServerPlayerEntity p) return p;
        if (direct instanceof ProjectileEntity proj && proj.getOwner() instanceof ServerPlayerEntity p) return p;
        return null;
    }

    /** Informa a um jogador quem são seus colegas de clã (uma lista vazia para quem não tem clã). */
    public static void sync(ServerPlayerEntity p) {
        var s = p.getServer();
        if (s == null || !ServerPlayNetworking.canSend(p, com.aetheria.network.AlliesPayload.ID)) return;
        var st = state(s);
        String clan = st.member.get(p.getUuid());
        var mates = new ArrayList<UUID>();
        if (clan != null) for (var id : st.clans.getOrDefault(clan, List.of())) if (!id.equals(p.getUuid())) mates.add(id);
        ServerPlayNetworking.send(p, new com.aetheria.network.AlliesPayload(mates));
    }

    /** Envia o snapshot completo da ClanScreen para um jogador. */
    public static void sendMenu(ServerPlayerEntity p) {
        var s = p.getServer();
        if (s == null || !ServerPlayNetworking.canSend(p, ClanSyncPayload.ID)) return;
        var st = state(s);
        String clan = st.member.get(p.getUuid());
        String motto = clan == null ? "" : st.mottos.getOrDefault(clan, "");
        int color = clan == null ? DEFAULT_COLOR : st.colors.getOrDefault(clan, DEFAULT_COLOR);
        boolean isLeader = false;
        var members = new ArrayList<ClanSyncPayload.Member>();
        if (clan != null) {
            var list = st.clans.getOrDefault(clan, List.of());
            isLeader = !list.isEmpty() && list.getFirst().equals(p.getUuid());
            for (int i = 0; i < list.size(); i++) {
                UUID id = list.get(i);
                var online = s.getPlayerManager().getPlayer(id);
                String name = nameOf(s, id);
                String vocation = online != null ? CharacterService.get(online).vocation() : "";
                int level = online != null ? StatsAttachment.get(online).level() : 0;
                String dim = online != null ? online.getServerWorld().getRegistryKey().getValue().getPath() : "";
                members.add(new ClanSyncPayload.Member(id, name, vocation, level, dim, online != null, i == 0));
            }
        }
        String pendingClan = "", pendingFrom = "";
        var inv = INVITES.get(p.getUuid());
        if (inv != null && inv.expires() >= s.getTicks() && st.clans.containsKey(inv.clan())) {
            pendingClan = inv.clan();
            pendingFrom = nameOf(s, inv.from());
        }
        var candidates = new ArrayList<String>();
        if (isLeader) {
            for (var other : s.getPlayerManager().getPlayerList()) {
                if (other != p && !st.member.containsKey(other.getUuid())) {
                    candidates.add(other.getName().getString());
                }
            }
        }
        ServerPlayNetworking.send(p, new ClanSyncPayload(clan == null ? "" : clan, motto, color, isLeader, pendingClan, pendingFrom, members, candidates));
    }

    /** Depois de qualquer mudança de membros: todos os que estão online recebem de novo a própria lista. */
    public static void syncAll(MinecraftServer s) {
        for (var p : s.getPlayerManager().getPlayerList()) sync(p);
    }

    /** Sincronização leve do HUD de grupo: roda a cada 10 ticks, zero packets enviados a jogadores sozinhos/sem clã. */
    private static void tickPartyHud(MinecraftServer s) {
        if (s.getTicks() % 10 != 4) return;
        var st = state(s);
        if (st.clans.isEmpty() && PARTY_SHOWN.isEmpty()) return;
        for (var p : s.getPlayerManager().getPlayerList()) {
            if (!ServerPlayNetworking.canSend(p, PartyHudPayload.ID)) continue;
            String clan = st.member.get(p.getUuid());
            if (clan == null) {
                if (PARTY_SHOWN.remove(p.getUuid())) ServerPlayNetworking.send(p, new PartyHudPayload("", DEFAULT_COLOR, List.of()));
                continue;
            }
            var list = st.clans.get(clan);
            if (list == null || list.size() <= 1) {
                if (PARTY_SHOWN.remove(p.getUuid())) ServerPlayNetworking.send(p, new PartyHudPayload("", DEFAULT_COLOR, List.of()));
                continue;
            }
            var allies = new ArrayList<PartyHudPayload.Ally>(5);
            for (UUID id : list) {
                if (id.equals(p.getUuid())) continue;
                var mate = s.getPlayerManager().getPlayer(id);
                if (mate == null || mate.isSpectator() || mate.getServerWorld() != p.getServerWorld()) continue;
                String voc = CharacterService.get(mate).vocation();
                var v = CharacterCatalog.vocation(voc);
                int classColor = v != null ? v.color() : 0xFFE8C46A;
                int dist = (int) Math.round(Math.sqrt(mate.squaredDistanceTo(p)));
                allies.add(new PartyHudPayload.Ally(mate.getName().getString(), voc, classColor, mate.getHealth(), mate.getMaxHealth(), dist));
            }
            if (allies.isEmpty()) {
                if (PARTY_SHOWN.remove(p.getUuid())) ServerPlayNetworking.send(p, new PartyHudPayload("", DEFAULT_COLOR, List.of()));
                continue;
            }
            allies.sort(Comparator.comparingInt(PartyHudPayload.Ally::distance));
            if (allies.size() > 5) allies.subList(5, allies.size()).clear();
            PARTY_SHOWN.add(p.getUuid());
            ServerPlayNetworking.send(p, new PartyHudPayload(clan, colorOf(s, clan), allies));
        }
    }

    public static void init() {
        PayloadTypeRegistry.playS2C().register(ClanSyncPayload.ID, ClanSyncPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ClanActionPayload.ID, ClanActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PartyHudPayload.ID, PartyHudPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ClanActionPayload.ID, (payload, ctx) ->
                ctx.server().execute(() -> handleAction(ctx.player(), payload.action(), payload.arg())));
        ServerTickEvents.END_SERVER_TICK.register(Clans::tickPartyHud);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> { cached = null; INVITES.clear(); PARTY_SHOWN.clear(); });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> PARTY_SHOWN.remove(handler.player.getUuid()));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> {
            if (!handler.player.isDisconnected()) sync(handler.player);
        }));
        // Colegas de clã não podem se matar: nenhuma lâmina, flecha ou feitiço de um atinge o outro.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((LivingEntity victim, net.minecraft.entity.damage.DamageSource source, float amount) -> {
            if (!(victim instanceof ServerPlayerEntity v)) return true;
            var by = culprit(source.getAttacker(), source.getSource());
            return by == null || by == v || !allied(by, v);
        });
        CommandRegistrationCallback.EVENT.register((d, r, e) -> {
            for (String root : new String[]{"cla", "clan"}) {
                d.register(CommandManager.literal(root)
                        .executes(c -> info(c.getSource()))
                        .then(CommandManager.literal("menu").executes(c -> { sendMenu(c.getSource().getPlayerOrThrow()); return 1; }))
                        .then(CommandManager.literal("criar").then(CommandManager.argument("nome", StringArgumentType.word()).executes(c -> create(c.getSource(), StringArgumentType.getString(c, "nome")))))
                        .then(CommandManager.literal("convidar").then(CommandManager.argument("jogador", EntityArgumentType.player()).executes(c -> invite(c.getSource(), EntityArgumentType.getPlayer(c, "jogador")))))
                        .then(CommandManager.literal("aceitar").executes(c -> accept(c.getSource())))
                        .then(CommandManager.literal("recusar").executes(c -> decline(c.getSource())))
                        .then(CommandManager.literal("sair").executes(c -> leave(c.getSource())))
                        .then(CommandManager.literal("expulsar").then(CommandManager.argument("jogador", EntityArgumentType.player()).executes(c -> kick(c.getSource(), EntityArgumentType.getPlayer(c, "jogador")))))
                        .then(CommandManager.literal("promover").then(CommandManager.argument("jogador", EntityArgumentType.player()).executes(c -> promote(c.getSource(), EntityArgumentType.getPlayer(c, "jogador")))))
                        .then(CommandManager.literal("lema").then(CommandManager.argument("texto", StringArgumentType.greedyString()).executes(c -> setMotto(c.getSource(), StringArgumentType.getString(c, "texto")))))
                        .then(CommandManager.literal("cor").then(CommandManager.argument("cor", StringArgumentType.word())
                                .suggests((c, b) -> CommandSource.suggestMatching(CREST_NAMES, b))
                                .executes(c -> setColor(c.getSource(), StringArgumentType.getString(c, "cor")))))
                        .then(CommandManager.literal("info").executes(c -> info(c.getSource()))));
            }
            for (String chatRoot : new String[]{"c", "cc"}) {
                d.register(CommandManager.literal(chatRoot)
                        .then(CommandManager.argument("mensagem", StringArgumentType.greedyString())
                                .executes(c -> chat(c.getSource(), StringArgumentType.getString(c, "mensagem")))));
            }
        });
    }

    private static void handleAction(ServerPlayerEntity p, String action, String arg) {
        if (p == null || p.isDisconnected()) return;
        var src = p.getCommandSource();
        try {
            switch (action) {
                case "open" -> { sendMenu(p); return; }
                case "create" -> create(src, arg.trim());
                case "invite" -> {
                    var target = p.getServer().getPlayerManager().getPlayer(arg.trim());
                    if (target != null) invite(src, target);
                    else tell(p, "clan.aetheria.not_online", Formatting.RED, arg.trim());
                }
                case "accept" -> accept(src);
                case "decline" -> decline(src);
                case "leave" -> leave(src);
                case "kick" -> kickByName(p, arg.trim());
                case "promote" -> promoteByName(p, arg.trim());
                case "motto" -> setMotto(src, arg);
                case "color" -> cycleColor(p);
                default -> {}
            }
        } catch (Exception ignored) {
        }
        sendMenu(p);
    }

    private static void tell(ServerPlayerEntity p, String key, Formatting f, Object... args) { p.sendMessage(Text.translatable(key, args).formatted(f), false); }
    private static String nameOf(MinecraftServer s, UUID id) {
        var p = s.getPlayerManager().getPlayer(id);
        if (p != null) return p.getName().getString();
        var profile = s.getUserCache() == null ? null : s.getUserCache().getByUuid(id).orElse(null);
        return profile != null ? profile.getName() : id.toString().substring(0, 8);
    }
    private static void broadcast(MinecraftServer s, String clan, String key, Object... args) {
        var list = state(s).clans.get(clan);
        if (list == null) return;
        for (var id : list) {
            var p = s.getPlayerManager().getPlayer(id);
            if (p != null) tell(p, key, Formatting.AQUA, args);
        }
    }

    static int chat(ServerCommandSource src, String message) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = src.getPlayerOrThrow();
        var s = src.getServer();
        var st = state(s);
        String clan = st.member.get(p.getUuid());
        if (clan == null) { tell(p, "clan.aetheria.no_clan", Formatting.RED); return 0; }
        String clean = message.replaceAll("§.", "").replace("§", "").trim();
        if (clean.isEmpty()) return 0;
        int rgb = colorOf(s, clan);
        Text formatted = Text.translatable("clan.aetheria.chat_format", clan, p.getName().getString(), clean)
                .styled(style -> style.withColor(rgb));
        for (UUID id : st.clans.getOrDefault(clan, List.of())) {
            var mate = s.getPlayerManager().getPlayer(id);
            if (mate != null) {
                mate.sendMessage(formatted, false);
                if (mate != p) mate.playSoundToPlayer(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.35F, 1.35F);
            }
        }
        return 1;
    }

    static int create(ServerCommandSource src, String name) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = src.getPlayerOrThrow();
        var st = state(src.getServer());
        if (st.member.containsKey(p.getUuid())) { tell(p, "clan.aetheria.already_member", Formatting.RED, st.member.get(p.getUuid())); return 0; }
        if (name.length() < 2 || name.length() > 16 || !name.matches("[A-Za-z0-9_\\-\\u00C0-\\u00FA]+")) { tell(p, "clan.aetheria.bad_name", Formatting.RED); return 0; }
        for (String other : st.clans.keySet()) if (other.equalsIgnoreCase(name)) { tell(p, "clan.aetheria.name_taken", Formatting.RED, other); return 0; }
        st.clans.put(name, new ArrayList<>(List.of(p.getUuid())));
        st.member.put(p.getUuid(), name);
        st.colors.put(name, DEFAULT_COLOR);
        st.markDirty();
        syncAll(src.getServer());
        com.aetheria.exploration.AetheriaAdvancements.grant(p, "found_clan");
        tell(p, "clan.aetheria.created", Formatting.GOLD, name);
        return 1;
    }

    static int setMotto(ServerCommandSource src, String raw) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = src.getPlayerOrThrow();
        var s = src.getServer();
        var st = state(s);
        String clan = st.member.get(p.getUuid());
        if (clan == null) { tell(p, "clan.aetheria.no_clan", Formatting.RED); return 0; }
        if (!st.clans.get(clan).getFirst().equals(p.getUuid())) { tell(p, "clan.aetheria.leader_only", Formatting.RED); return 0; }
        String motto = sanitizeMotto(raw);
        st.mottos.put(clan, motto);
        st.markDirty();
        broadcast(s, clan, "clan.aetheria.motto_set", motto);
        return 1;
    }

    static int setColor(ServerCommandSource src, String colorName) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = src.getPlayerOrThrow();
        var s = src.getServer();
        var st = state(s);
        String clan = st.member.get(p.getUuid());
        if (clan == null) { tell(p, "clan.aetheria.no_clan", Formatting.RED); return 0; }
        if (!st.clans.get(clan).getFirst().equals(p.getUuid())) { tell(p, "clan.aetheria.leader_only", Formatting.RED); return 0; }
        int rgb = colorByName(colorName);
        st.colors.put(clan, rgb);
        st.markDirty();
        tell(p, "clan.aetheria.color_set", Formatting.GOLD, colorName);
        return 1;
    }

    private static void cycleColor(ServerPlayerEntity p) {
        var s = p.getServer();
        var st = state(s);
        String clan = st.member.get(p.getUuid());
        if (clan == null || !st.clans.get(clan).getFirst().equals(p.getUuid())) return;
        int next = nextColor(st.colors.getOrDefault(clan, DEFAULT_COLOR));
        st.colors.put(clan, next);
        st.markDirty();
    }

    static int invite(ServerCommandSource src, ServerPlayerEntity target) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = src.getPlayerOrThrow();
        var s = src.getServer();
        var st = state(s);
        String clan = st.member.get(p.getUuid());
        if (clan == null) { tell(p, "clan.aetheria.no_clan", Formatting.RED); return 0; }
        if (!st.clans.get(clan).getFirst().equals(p.getUuid())) { tell(p, "clan.aetheria.leader_only", Formatting.RED); return 0; }
        if (target == p) return 0;
        if (st.member.containsKey(target.getUuid())) { tell(p, "clan.aetheria.target_in_clan", Formatting.RED, target.getName().getString(), st.member.get(target.getUuid())); return 0; }
        if (st.clans.get(clan).size() >= MAX_MEMBERS) { tell(p, "clan.aetheria.full", Formatting.RED, MAX_MEMBERS); return 0; }
        INVITES.put(target.getUuid(), new Invite(clan, p.getUuid(), s.getTicks() + INVITE_TICKS));
        tell(p, "clan.aetheria.invite_sent", Formatting.AQUA, target.getName().getString());
        target.sendMessage(Text.translatable("clan.aetheria.invite_received", p.getName().getString(), clan).formatted(Formatting.GOLD)
                .append(Text.literal(" [/cla aceitar]").styled(t -> t.withColor(Formatting.GREEN).withClickEvent(new net.minecraft.text.ClickEvent(net.minecraft.text.ClickEvent.Action.RUN_COMMAND, "/cla aceitar"))))
                .append(Text.literal(" [/cla recusar]").styled(t -> t.withColor(Formatting.RED).withClickEvent(new net.minecraft.text.ClickEvent(net.minecraft.text.ClickEvent.Action.RUN_COMMAND, "/cla recusar")))), false);
        return 1;
    }

    static int accept(ServerCommandSource src) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = src.getPlayerOrThrow();
        var s = src.getServer();
        var st = state(s);
        var inv = INVITES.remove(p.getUuid());
        if (inv == null || inv.expires() < s.getTicks() || !st.clans.containsKey(inv.clan())) { tell(p, "clan.aetheria.no_invite", Formatting.RED); return 0; }
        if (st.member.containsKey(p.getUuid())) { tell(p, "clan.aetheria.already_member", Formatting.RED, st.member.get(p.getUuid())); return 0; }
        if (st.clans.get(inv.clan()).size() >= MAX_MEMBERS) { tell(p, "clan.aetheria.full", Formatting.RED, MAX_MEMBERS); return 0; }
        st.clans.get(inv.clan()).add(p.getUuid());
        st.member.put(p.getUuid(), inv.clan());
        st.markDirty();
        syncAll(s);
        com.aetheria.exploration.AetheriaAdvancements.grant(p, "found_clan");
        broadcast(s, inv.clan(), "clan.aetheria.joined", p.getName().getString(), inv.clan());
        return 1;
    }

    static int decline(ServerCommandSource src) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = src.getPlayerOrThrow();
        var inv = INVITES.remove(p.getUuid());
        if (inv == null) { tell(p, "clan.aetheria.no_invite", Formatting.RED); return 0; }
        tell(p, "clan.aetheria.declined", Formatting.GRAY, inv.clan());
        var from = src.getServer().getPlayerManager().getPlayer(inv.from());
        if (from != null) tell(from, "clan.aetheria.declined_by", Formatting.GRAY, p.getName().getString());
        return 1;
    }

    static int leave(ServerCommandSource src) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = src.getPlayerOrThrow();
        var s = src.getServer();
        var st = state(s);
        String clan = st.member.get(p.getUuid());
        if (clan == null) { tell(p, "clan.aetheria.no_clan", Formatting.RED); return 0; }
        broadcast(s, clan, "clan.aetheria.left", p.getName().getString(), clan);
        remove(st, clan, p.getUuid());
        syncAll(s);
        return 1;
    }

    static int kick(ServerCommandSource src, ServerPlayerEntity target) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = src.getPlayerOrThrow();
        var s = src.getServer();
        var st = state(s);
        String clan = st.member.get(p.getUuid());
        if (clan == null) { tell(p, "clan.aetheria.no_clan", Formatting.RED); return 0; }
        if (!st.clans.get(clan).getFirst().equals(p.getUuid())) { tell(p, "clan.aetheria.leader_only", Formatting.RED); return 0; }
        if (target == p || !clan.equals(st.member.get(target.getUuid()))) { tell(p, "clan.aetheria.not_member", Formatting.RED, target.getName().getString()); return 0; }
        broadcast(s, clan, "clan.aetheria.kicked", target.getName().getString(), clan);
        remove(st, clan, target.getUuid());
        syncAll(s);
        return 1;
    }

    private static void kickByName(ServerPlayerEntity p, String targetName) {
        var s = p.getServer();
        var st = state(s);
        String clan = st.member.get(p.getUuid());
        if (clan == null || !st.clans.get(clan).getFirst().equals(p.getUuid())) return;
        for (UUID id : List.copyOf(st.clans.get(clan))) {
            if (!id.equals(p.getUuid()) && nameOf(s, id).equalsIgnoreCase(targetName)) {
                broadcast(s, clan, "clan.aetheria.kicked", nameOf(s, id), clan);
                remove(st, clan, id);
                syncAll(s);
                return;
            }
        }
    }

    static int promote(ServerCommandSource src, ServerPlayerEntity target) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = src.getPlayerOrThrow();
        return promoteUuid(p, target.getUuid()) ? 1 : 0;
    }

    private static void promoteByName(ServerPlayerEntity p, String targetName) {
        var s = p.getServer();
        var st = state(s);
        String clan = st.member.get(p.getUuid());
        if (clan == null) return;
        for (UUID id : List.copyOf(st.clans.get(clan))) {
            if (!id.equals(p.getUuid()) && nameOf(s, id).equalsIgnoreCase(targetName)) {
                promoteUuid(p, id);
                return;
            }
        }
    }

    private static boolean promoteUuid(ServerPlayerEntity p, UUID targetId) {
        var s = p.getServer();
        var st = state(s);
        String clan = st.member.get(p.getUuid());
        if (clan == null) { tell(p, "clan.aetheria.no_clan", Formatting.RED); return false; }
        var list = st.clans.get(clan);
        if (!list.getFirst().equals(p.getUuid())) { tell(p, "clan.aetheria.leader_only", Formatting.RED); return false; }
        if (targetId.equals(p.getUuid()) || !list.remove(targetId)) { tell(p, "clan.aetheria.not_member", Formatting.RED, nameOf(s, targetId)); return false; }
        list.addFirst(targetId);
        st.markDirty();
        broadcast(s, clan, "clan.aetheria.promoted", nameOf(s, targetId), clan);
        return true;
    }

    /** Sair (ou ser expulso); um líder que sai passa o clã ao membro mais antigo, e um clã vazio se dissolve. */
    private static void remove(State st, String clan, UUID id) {
        var list = st.clans.get(clan);
        list.remove(id);
        st.member.remove(id);
        if (list.isEmpty()) {
            st.clans.remove(clan);
            st.mottos.remove(clan);
            st.colors.remove(clan);
        }
        st.markDirty();
    }

    static int info(ServerCommandSource src) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = src.getPlayerOrThrow();
        var s = src.getServer();
        var st = state(s);
        String clan = st.member.get(p.getUuid());
        if (clan == null) { tell(p, "clan.aetheria.help", Formatting.GRAY); return 0; }
        var list = st.clans.get(clan);
        var names = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) names.append(", ");
            names.append(nameOf(s, list.get(i)));
            if (i == 0) names.append(" ★");
        }
        tell(p, "clan.aetheria.info", Formatting.AQUA, clan, list.size(), MAX_MEMBERS, names.toString());
        String motto = st.mottos.getOrDefault(clan, "");
        if (!motto.isEmpty()) tell(p, "clan.aetheria.info_motto", Formatting.GOLD, motto);
        return 1;
    }

    /** Para testes e QA: torna dois jogadores colegas de clã (ou os separa) sem a dança dos convites. */
    public static void force(MinecraftServer s, String clan, ServerPlayerEntity... players) {
        var st = state(s);
        for (var p : players) {
            String old = st.member.get(p.getUuid());
            if (old != null) remove(st, old, p.getUuid());
        }
        if (clan == null) { syncAll(s); return; }
        st.clans.computeIfAbsent(clan, k -> new ArrayList<>());
        st.colors.putIfAbsent(clan, DEFAULT_COLOR);
        for (var p : players) {
            st.clans.get(clan).add(p.getUuid());
            st.member.put(p.getUuid(), clan);
        }
        st.markDirty();
        syncAll(s);
    }

    private Clans() {}
}
