package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import com.aetheria.client.*;
import com.aetheria.dragon.ElementalDragonEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Isolated real-game client QA driver for Rodada REI (Phases 1–7).
 * Runs ONLY when {@code -Daetheria.isolatedQa=true -Daetheria.rodadaReiQa=true}.
 * Drives a real client (alongside a second real client {@code AetheriaAlly} for Clans 2.0 checks),
 * captures UI & gameplay screenshots, reports client-side checks to {@code /rodadareiqa}, and cleanly stops the server.
 */
@Environment(EnvType.CLIENT)
public final class RodadaReiSmokeTest {
    private record Step(int tick, Runnable run) {}

    private final List<Step> steps = new ArrayList<>();
    private MinecraftClient c;
    private int tick, next, end, screenUntil;
    private boolean built, stopping, sawTravelScreen, sawClanScreen;

    private void at(int t, Runnable r) { steps.add(new Step(t, r)); }
    private void cmd(String s) { if (c.getNetworkHandler() != null) c.getNetworkHandler().sendChatCommand(s); }
    private void open(Screen screen, int holdTicks) { screenUntil = tick + holdTicks; c.setScreen(screen); }
    private void seen(String label, boolean ok) {
        Aetheria.LOGGER.info("[RodadaReiQA] client {} {}", ok ? "PASS" : "FAIL", label);
        cmd("rodadareiqa client " + label + " " + ok);
    }
    private void shot(String name) {
        c.inGameHud.getChatHud().clear(false);
        c.getToastManager().clear();
        ScreenshotRecorder.saveScreenshot(c.runDirectory, name, c.getFramebuffer(),
                m -> Aetheria.LOGGER.info("[RodadaReiQA] shot {}", m.getString()));
    }

    private void build() {
        int t = 40;
        at(t, () -> {
            cmd("rodadareiqa reset");
            cmd("gamemode creative");
            cmd("gamerule doDaylightCycle false");
            cmd("gamerule doMobSpawning false");
            cmd("gamerule sendCommandFeedback false");
            cmd("gamerule keepInventory true");
            cmd("time set noon");
            cmd("weather clear");
        });
        // Teleport into Limiar & ensure loaded chunks/embellishment first, then verify everything cleanly.
        t += 120;
        at(t, () -> {
            c.options.setPerspective(Perspective.FIRST_PERSON);
            cmd("rodadareiqa city_prep");
        });
        t += 40;
        at(t, () -> cmd("rodadareiqa city_check"));
        at(t + 25, () -> shot("01-limiar-training-dummy.png"));

        // Economy, Regional Shops, Reputation, Innkeeper, Blacksmith Repair & Infusion +3, Bail, Festival
        t += 45;
        at(t, () -> cmd("rodadareiqa economy_services_check"));
        at(t + 30, () -> cmd("time set 14000"));
        at(t + 65, () -> shot("03-limiar-festival-night.png"));

        // 4 Elemental Inscriptions + Solo Convergence Vial on pure Warrior (also loads arena chunks around 200,115,200)
        t += 85;
        at(t, () -> {
            cmd("time set noon");
            cmd("rodadareiqa inscriptions_vial_check");
        });

        // End Ruin furnished interior (placed in already-loaded chunks beside the arena), Atlantis Heart Shrine, Underworld steles, Explorer Maps
        t += 45;
        at(t, () -> cmd("rodadareiqa structures_realms_check"));
        at(t + 35, () -> shot("04-end-ruin-archive.png"));

        // Clans 2.0 with REAL 2nd client (AetheriaAlly): real /cla lema, /cla cor, /c chat, ClanScreen, PartyHud, Lock-On ignores ally
        t += 50;
        at(t, () -> cmd("rodadareiqa clan_setup"));
        at(t + 15, () -> {
            cmd("cla lema Pelo Reino de Aetheria");
            cmd("cla cor azure");
            cmd("c Saudacoes a Vanguarda!");
        });
        at(t + 35, () -> {
            screenUntil = tick + 60;
            cmd("rodadareiqa clan_verify");
        });
        at(t + 70, () -> {
            seen("clanScreenOpens", sawClanScreen || c.currentScreen instanceof ClanScreen);
            if (!sawClanScreen) shot("05-clan-screen.png");
        });
        at(t + 80, () -> c.setScreen(null));
        at(t + 95, () -> {
            // Test real client Lock-On staring straight at AetheriaAlly (4 blocks south)
            LockOn.debugToggle(c);
            seen("lockOnIgnoresClanmate", LockOn.target() == null);
            shot("06-party-hud-with-ally.png");
        });

        // All 4 Elemental Champions actively fighting in survival, executing BOTH Signature A and Signature B!
        t += 110;
        String[] elements = {"earth", "fire", "water", "air"};
        for (int i = 0; i < elements.length; i++) {
            String el = elements[i];
            int s = t + i * 270;
            at(s, () -> {
                c.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                cmd("rodadareiqa champion_start " + el);
            });
            at(s + 64, () -> shot("07-champion-" + el + "-combat.png"));
            at(s + 245, () -> cmd("rodadareiqa champion_check " + el));
        }
        t += elements.length * 270 + 20;

        // Dragon 2.0: synergy mount, banking flight, DragonHud, Horn of Calling
        at(t, () -> {
            c.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            cmd("rodadareiqa dragon_setup");
        });
        at(t + 25, () -> {
            boolean riding = c.player != null && c.player.getVehicle() instanceof ElementalDragonEntity d && d.ally();
            seen("dragonHudRiding", riding);
            shot("08-dragon-hud-and-synergy.png");
        });
        at(t + 35, () -> cmd("rodadareiqa dragon_horn_check"));
        at(t + 50, () -> shot("09-dragon-called-by-horn.png"));
        // Fast Travel Screen (both Limiar & Vidral are built now!) + real fast-travel Limiar -> Vidral
        at(t + 62, () -> {
            c.options.setPerspective(Perspective.FIRST_PERSON);
            screenUntil = tick + 55;
            cmd("rodadareiqa travel_open");
        });
        at(t + 102, () -> {
            seen("travelScreenOpens", sawTravelScreen || c.currentScreen instanceof TravelScreen);
            if (!sawTravelScreen) shot("02-travel-screen.png");
        });
        at(t + 112, () -> {
            c.setScreen(null);
            cmd("rodadareiqa travel_execute");
        });

        // UI Screens: ArsenalGuide (with 4 elemental weapons), EnchantmentGuide page 2, Bestiary Reset, KeyGuide
        t += 135;
        at(t, () -> {
            c.options.setPerspective(Perspective.FIRST_PERSON);
            var arsenal = new ArsenalGuideScreen();
            arsenal.select(50); // tectonic_hammer!
            seen("arsenalGuideHasElementals", ArsenalGuideScreen.totalEntries() >= 54);
            open(arsenal, 22);
        });
        at(t + 14, () -> shot("10-arsenal-guide-elemental.png"));

        at(t + 24, () -> {
            var ench = new EnchantmentGuideScreen(new ArsenalGuideScreen());
            ench.setPage(1); // page 2: 4 elemental inscriptions
            open(ench, 22);
        });
        at(t + 38, () -> shot("11-enchantment-guide-page2.png"));

        at(t + 48, () -> {
            var bestiary = new BestiaryScreen();
            bestiary.clearFilters();
            open(bestiary, 22);
        });
        at(t + 62, () -> shot("12-bestiary-screen.png"));

        at(t + 72, () -> {
            var keys = new KeyGuideScreen(null);
            open(keys, 22);
        });
        at(t + 86, () -> shot("13-key-guide.png"));
        at(t + 96, () -> c.setScreen(null));

        // Finish & stop server cleanly
        at(t + 110, () -> cmd("rodadareiqa finish"));
        at(t + 130, () -> {
            Aetheria.LOGGER.info("[RodadaReiQA] clientScenarioFinished ticks={}", tick);
            stopping = true;
            cmd("stop");
        });
        end = t + 180;
        steps.sort(Comparator.comparingInt(Step::tick));
    }

    public void tick(MinecraftClient client) {
        c = client;
        if (c.player == null || c.world == null) {
            if (stopping) c.scheduleStop();
            return;
        }
        if (!built) {
            build();
            built = true;
            Aetheria.LOGGER.info("[RodadaReiQA] scenario built: {} steps, {} ticks", steps.size(), end);
        }
        tick++;
        c.getToastManager().clear();
        if (!sawTravelScreen && c.currentScreen instanceof TravelScreen) {
            sawTravelScreen = true;
            shot("02-travel-screen.png");
        }
        if (!sawClanScreen && c.currentScreen instanceof ClanScreen) {
            sawClanScreen = true;
            shot("05-clan-screen.png");
        }
        if (tick > screenUntil && c.currentScreen != null) c.setScreen(null);
        if (c.player.isDead()) c.player.requestRespawn();
        while (next < steps.size() && steps.get(next).tick() <= tick) {
            try {
                steps.get(next).run().run();
            } catch (RuntimeException e) {
                Aetheria.LOGGER.error("[RodadaReiQA] FAIL client step at tick {}: {}", steps.get(next).tick(), e.toString());
            }
            next++;
        }
        if (tick >= end) c.scheduleStop();
    }
}
