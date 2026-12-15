package com.aetheria.client;

import com.aetheria.Aetheria;
import com.aetheria.network.CastSkillPayload;
import com.aetheria.network.QuestSyncPayload;
import com.aetheria.network.ResourcesSyncPayload;
import com.aetheria.network.TreeSyncPayload;
import com.aetheria.network.StatsSyncPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * Lado cliente: teclas de habilidade, recepcao do estado de recursos e HUD.
 *
 * <p>O cliente so envia o id da skill. Ele nao calcula custo, nao valida cooldown e nao
 * aplica efeito — se fizesse, seria trivial trapacear.</p>
 */
@Environment(EnvType.CLIENT)
public final class AetheriaClient implements ClientModInitializer {

    /** Ordem fixa entre tecla e skill. */
    private static final String[] SKILL_IDS = {
            "echo_strike", "charge", "arcane_bolt", "shadow_step"
    };

    private static final int[] DEFAULT_KEYS = {
            GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_F, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_G
    };

    private static final KeyBinding[] BINDINGS = new KeyBinding[SKILL_IDS.length];

    private static KeyBinding treeKey;
    private static KeyBinding questKey;
    private static KeyBinding statsKey;
    private static KeyBinding bestiaryKey;
    private static KeyBinding characterKey;
    private static KeyBinding hudKey;
    private static KeyBinding setKey;
    private static KeyBinding dodgeKey;
    private static KeyBinding clanKey;
    /** Tick do mundo em que a próxima esquiva pode ser pedida: a estimativa do próprio cliente, para a tecla não inundar o servidor. */
    private static long dodgeReady;

    @Override
    public void onInitializeClient() {
        com.aetheria.client.config.ClientPreferences.load();
        ArsenalClient.init();
        com.aetheria.client.accessory.AccessoryClient.init();
        com.aetheria.client.backpack.BackpackClient.init();
        com.aetheria.client.comfort.ComfortClient.init();
        // The city's title before the lock-on, so a locked target's frame is drawn over it, not under it.
        HudRenderCallback.EVENT.register(CityTitleHud::render);
        LockOn.init();
        DragonRiderKeys.init();
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.CityTitlePayload.ID,(p,ctx)->ctx.client().execute(()->{CityTitleHud.receive(p);BossMusic.cityTheme(ctx.client(),p.id());}));
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.horizonViewQa"))ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.HorizonViewSmokeTest()::tick);
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.bossBattleQa"))ClientTickEvents.END_CLIENT_TICK.register(Boolean.getBoolean("aetheria.respawnQa") ? new com.aetheria.client.debug.RespawnSmokeTest()::tick : new com.aetheria.client.debug.BossBattleSmokeTest()::tick);
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.BossMusicPayload.ID,(p,ctx)->ctx.client().execute(()->BossMusic.receive(p)));
        ClientTickEvents.END_CLIENT_TICK.register(BossMusic::tick);
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.CombatEffectPayload.ID,(p,ctx)->ctx.client().execute(()->CombatEffects.receive(p)));
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.CameraShakePayload.ID,(p,ctx)->ctx.client().execute(()->{if(Boolean.getBoolean("aetheria.isolatedQa"))com.aetheria.Aetheria.LOGGER.info("[ShakeQA] received ticks={} strength={}",p.ticks(),p.strength());CombatEffects.quake(p.ticks(),p.strength());}));
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.HitStopPayload.ID,(p,ctx)->ctx.client().execute(()->HitStop.trigger(p.ticks())));
        ClientTickEvents.END_CLIENT_TICK.register(CombatEffects::tick);
        // QA profiles only: the server asks this client to use what it holds on the block it looks at, as a right click would.
        if(Boolean.getBoolean("aetheria.isolatedQa"))net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((text,overlay)->{
            var mc=net.minecraft.client.MinecraftClient.getInstance();
            if(!text.getString().equals("[QA] use")||mc.player==null||!(mc.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult hit))return;
            com.aetheria.Aetheria.LOGGER.info("[UseQA] {} on {} -> {}",mc.player.getMainHandStack(),mc.world.getBlockState(hit.getBlockPos()).getBlock(),mc.interactionManager.interactBlock(mc.player,net.minecraft.util.Hand.MAIN_HAND,hit));});
        ClientTickEvents.END_CLIENT_TICK.register(LaserBeams::tick);
        AbilityEffects.init();
        ComboStateMarkers.init();
        KeyGuideClient.init();
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_TRANSLUCENT.register(LaserBeams::render);
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.ecologySmokeTest"))ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.EcologySmokeTest()::tick);
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.woodworkSmokeTest"))ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.WoodworkSmokeTest()::tick);
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.arsenalSmokeTest"))ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.ArsenalSmokeTest()::tick);
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.arsenalObserverTest"))ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.ArsenalObserverSmokeTest()::tick);
        hudKey=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.hud_settings",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_H,"category.aetheria"));
        characterKey=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.character",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_P,"category.aetheria"));
        setKey=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.skill_set",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_GRAVE_ACCENT,"category.aetheria"));
        dodgeKey=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.dodge",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_C,"category.aetheria"));
        clanKey=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.clan",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_N,"category.aetheria"));
        DamageNumbers.init();
        com.aetheria.client.hud.HudBatch.init();
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.AlliesPayload.ID,(p,ctx)->ctx.client().execute(()->ClientAllies.receive(p)));
        ModEntityRenderers.init();
        com.aetheria.atlantis.AtlantisClient.init();
        com.aetheria.client.model.EchoRenderers.init();
        com.aetheria.client.model.FantasyRenderers.init();
        com.aetheria.client.ocean.SeaLifeClient.init();
        // F12: birds, butterflies and fireflies over the land, drawn by the client only.
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(AmbientLand::tick);
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(AmbientLand::render);
        // F14: the desert's mirage and the heat trembling over the sand.
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(AmbientDesert::tick);
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(AmbientDesert::render);
        for(String wood:java.util.List.of("prism","moon","cinder")){
            var leaves=com.aetheria.expansion.RealmNature.BLOCKS.get(wood+"_leaves");
            for(String part:java.util.List.of("door","trapdoor"))net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(com.aetheria.expansion.RealmNature.BLOCKS.get(wood+"_"+part),net.minecraft.client.render.RenderLayer.getCutout());
            net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(com.aetheria.expansion.RealmNature.BLOCKS.get(wood+"_sapling"),net.minecraft.client.render.RenderLayer.getCutout());
            net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(leaves,net.minecraft.client.render.RenderLayer.getCutoutMipped());
            net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.BLOCK.register((s,w,p,i)->w!=null&&p!=null?net.minecraft.client.color.world.BiomeColors.getFoliageColor(w,p):0x7CA4BB,leaves);
            net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.ITEM.register((stack,i)->wood.equals("prism")?0x778BE0:wood.equals("moon")?0x7766AD:0xAA704E,leaves);
        }
        bestiaryKey=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.bestiary",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_B,"category.aetheria"));

        for (int index = 0; index < SKILL_IDS.length; index++) {
            BINDINGS[index] = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                    "key.aetheria.skill_" + (index + 1),
                    InputUtil.Type.KEYSYM,
                    DEFAULT_KEYS[index],
                    "category.aetheria"));
        }

        treeKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.aetheria.tree",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_K,
                "category.aetheria"));

        questKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.aetheria.quests",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_J,
                "category.aetheria"));

        statsKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.stats",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_O, "category.aetheria"));
        ClientPlayNetworking.registerGlobalReceiver(StatsSyncPayload.ID, (payload, context) ->
                context.client().execute(() -> ClientStats.update(payload)));
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.DialoguePayload.ID,(payload,context)->context.client().execute(()->context.client().setScreen(new DialogueScreen(payload))));
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.GuideDialoguePayload.ID, (payload, context) ->
                context.client().execute(() -> context.client().setScreen(new GuideDialogueScreen(payload))));
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.CharacterSyncPayload.ID,(payload,context)->context.client().execute(()->ClientCharacter.update(payload)));
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.FieldNotesPayload.ID,(payload,context)->context.client().execute(()->ClientFieldNotes.update(payload)));
        // the Traveler's Diary: its notes, the mark in the corner, and the book item opening it
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.DiaryPayload.ID,(payload,context)->context.client().execute(()->com.aetheria.client.journey.ClientDiary.accept(payload)));
        com.aetheria.client.journey.DiaryToast.init();
        com.aetheria.journey.DiaryItem.opener=()->{var mc=net.minecraft.client.MinecraftClient.getInstance();if(mc.currentScreen==null)mc.setScreen(new com.aetheria.client.journey.TravelerDiaryScreen());};
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.SkillCastVisualPayload.ID,(payload,context)->context.client().execute(()->ClientCharacter.cast(payload)));
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.ContractSyncPayload.ID,(payload,context)->context.client().execute(()->GuildContractScreen.update(payload)));
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.TravelSyncPayload.ID,(payload,context)->context.client().execute(()->context.client().setScreen(new TravelScreen(payload))));
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.ClanSyncPayload.ID,(payload,context)->context.client().execute(()->ClanScreen.receive(payload)));
        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.PartyHudPayload.ID,(payload,context)->context.client().execute(()->PartyHud.receive(payload)));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            com.aetheria.client.journey.ClientDiary.reset();
            ClientQuests.update(new QuestSyncPayload(1, java.util.List.of(), java.util.List.of(), java.util.Map.of()));
            BossMusic.reset();
            LockOn.reset();HitStop.reset();
            ClientAllies.reset();
            PartyHud.reset();
            DamageNumbers.reset();
            dodgeReady = 0;
            CityTitleHud.reset();
            CombatEffects.reset();
            ClientStats.reset();
            ClientFieldNotes.reset();
            ClientCharacter.reset();
            GuildContractScreen.reset();
            ClientTree.update(new TreeSyncPayload(0, 1, java.util.List.of()));
            ClientResources.update(new ResourcesSyncPayload(100, 100, 50, 50));
            ResourceHud.reset();com.aetheria.client.hud.EffectRow.reset();
        });

        ClientPlayNetworking.registerGlobalReceiver(ResourcesSyncPayload.ID, (payload, context) ->
                context.client().execute(() -> ClientResources.update(payload)));

        ClientPlayNetworking.registerGlobalReceiver(TreeSyncPayload.ID, (payload, context) ->
                context.client().execute(() -> ClientTree.update(payload)));

        ClientPlayNetworking.registerGlobalReceiver(com.aetheria.network.QuestCatalogPayload.ID, (payload, context) ->
                context.client().execute(() -> {com.aetheria.quests.Quests.replaceData(com.aetheria.quests.QuestJson.decode(payload.json()));ClientQuests.locations(payload.locations());}));

        ClientPlayNetworking.registerGlobalReceiver(QuestSyncPayload.ID, (payload, context) ->
                context.client().execute(() -> ClientQuests.update(payload)));

        ClientTickEvents.END_CLIENT_TICK.register(AetheriaClient::onEndClientTick);
        ClientTickEvents.END_CLIENT_TICK.register(BiomeAmbience::tick);
        if(net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()&&Boolean.getBoolean("aetheria.isolationCheck"))ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.IsolationCheck()::tick);
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.polishSmokeTest"))ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.PolishSmokeTest()::tick);
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.worldSmokeTest"))ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.WorldSmokeTest()::tick);
        ClientTickEvents.END_CLIENT_TICK.register(ClientCharacter::tick);
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.classSmokeTest"))ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.ClassSmokeTest()::tick);
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.elementalQa"))ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.ElementalSmokeTest()::tick);
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.rodadaReiQa"))ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.RodadaReiSmokeTest()::tick);
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.ecologyPopulationSmokeTest"))ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.EcologyPopulationSmokeTest()::tick);
        if (com.aetheria.util.DevelopmentChecks.enabled("aetheria.oceanSmokeTest")) ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.OceanSmokeTest()::tick);
        HudRenderCallback.EVENT.register(ResourceHud::render);
        HudRenderCallback.EVENT.register(PartyHud::render);
        HudRenderCallback.EVENT.register(DragonHud::render);
        HudRenderCallback.EVENT.register(QuestTracker::render);
        if (com.aetheria.util.DevelopmentChecks.enabled("aetheria.realmSmokeTest"))
            ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.RealmSmokeTest()::tick);
        if (com.aetheria.util.DevelopmentChecks.enabled("aetheria.adventureSmokeTest"))
            ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.AdventureSmokeTest()::tick);
        if (com.aetheria.util.DevelopmentChecks.enabled("aetheria.naturalStructureVisualSmokeTest"))
            ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.NaturalStructureVisualSmokeTest()::tick);
        if (com.aetheria.util.DevelopmentChecks.enabled("aetheria.uiSmokeTest")) {
            ClientTickEvents.END_CLIENT_TICK.register(new com.aetheria.client.debug.UiSmokeTest()::tick);
        }

        Aetheria.LOGGER.info("[Aetheria] Cliente pronto: {} teclas de skill, arvore em K, HUD de recursos ativo.",
                BINDINGS.length);
    }

    public static net.minecraft.text.Text questKeyLabel() { return questKey.getBoundKeyLocalizedText(); }
    /** A tecla atualmente associada à tecla de habilidade 0-3, curta o bastante para o canto de um slot. */
    public static String skillKeyLabel(int key) { return shortLabel(BINDINGS[key]); }
    public static String setKeyLabel() { return shortLabel(setKey); }
    public static String dodgeKeyLabel() { return shortLabel(dodgeKey); }
    public static boolean dodgeBound() { return dodgeKey != null && !dodgeKey.isUnbound(); }
    /** 0 acabou de esquivar .. 1 pronto, como o cliente viu por último, para o HUD. */
    public static float dodgeRecovered(long now) { return com.aetheria.util.DodgeRules.recovered(now, dodgeReady); }
    /** Pede ao servidor uma esquiva com as teclas de movimento pressionadas agora; o servidor decide. */
    public static boolean dodge(MinecraftClient client) {
        if (client.player == null || client.world == null || !ClientCharacter.chosen()) return false;
        long now = client.world.getTime();
        if (!com.aetheria.util.DodgeRules.ready(now, dodgeReady) || ClientResources.get().vigor() < com.aetheria.util.DodgeRules.COST) return false;
        var input = client.player.input;
        ClientPlayNetworking.send(new com.aetheria.network.DodgePayload((input.pressingForward ? 1 : 0) - (input.pressingBack ? 1 : 0), (input.pressingLeft ? 1 : 0) - (input.pressingRight ? 1 : 0)));
        dodgeReady = now + com.aetheria.util.DodgeRules.COOLDOWN;
        return true;
    }
    /** Os rótulos são desenhados a cada frame pelo HUD: cada um é montado uma vez por tecla associada e reaproveitado até a tecla ser trocada. */
    private static final java.util.Map<KeyBinding, String[]> LABELS = new java.util.IdentityHashMap<>();
    private static String shortLabel(KeyBinding binding) {
        if (binding == null) return "?";
        String bound = binding.getBoundKeyTranslationKey();
        String[] cached = LABELS.get(binding);
        if (cached != null && cached[0].equals(bound)) return cached[1];
        String label = binding.getBoundKeyLocalizedText().getString().toUpperCase(java.util.Locale.ROOT);
        if (label.length() > 3) label = label.substring(0, 3);
        LABELS.put(binding, new String[]{bound, label});
        return label;
    }

    private static void onEndClientTick(MinecraftClient client) {
        if (client.player == null) {
            return;
        }
        for (int index = 0; index < BINDINGS.length; index++) {
            while (BINDINGS[index].wasPressed()) {
                if(client.currentScreen==null){String id=ClientCharacter.chosen()?ClientCharacter.active(index):SKILL_IDS[index];if(id.isEmpty())client.player.sendMessage(net.minecraft.text.Text.translatable("message.aetheria.skill.none_equipped"),true);else ClientPlayNetworking.send(new CastSkillPayload(id,LockOn.targetId(),com.aetheria.client.config.ClientPreferences.get().aimAssist));}
            }
        }
        while(dodgeKey.wasPressed())if(client.currentScreen==null)dodge(client);
        while(setKey.wasPressed())if(client.currentScreen==null&&ClientCharacter.chosen()&&client.world!=null){
            ClientCharacter.swapSet(client.world.getTime());client.player.playSound(net.minecraft.sound.SoundEvents.UI_BUTTON_CLICK.value(),.22F,ClientCharacter.set()==0?1.35F:1.6F);
            if(!ClientCharacter.secondSetUsed())client.player.sendMessage(net.minecraft.text.Text.translatable("message.aetheria.skill_set.empty"),true);
        }
        while(hudKey.wasPressed())if(client.currentScreen==null)client.setScreen(new HudSettingsScreen());
        while(characterKey.wasPressed())if(client.currentScreen==null)client.setScreen(new CharacterScreen());
        while (treeKey.wasPressed()) {
            if (client.currentScreen == null) {
                client.setScreen(new ClassTreeScreen());
            }
        }
        while (questKey.wasPressed()) {
            if (client.currentScreen == null) {
                client.setScreen(new QuestScreen());
            }
        }
        while (statsKey.wasPressed()) {
            if (client.currentScreen == null) client.setScreen(new StatsScreen());
        }
        while(bestiaryKey.wasPressed())if(client.currentScreen==null)client.setScreen(new BestiaryScreen());
        while(clanKey.wasPressed())if(client.currentScreen==null)ClientPlayNetworking.send(new com.aetheria.network.ClanActionPayload("open",""));
    }
}
