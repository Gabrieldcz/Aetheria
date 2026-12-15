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
 * Driver de QA de cliente de jogo real e isolado para a Rodada REI (Fases 1–7).
 * Roda SÓ quando {@code -Daetheria.isolatedQa=true -Daetheria.rodadaReiQa=true}.
 * Controla um cliente real (junto com um segundo cliente real {@code AetheriaAlly} para as checagens de Clãs 2.0),
 * tira capturas de tela da UI e da jogabilidade, reporta as checagens do lado cliente para {@code /rodadareiqa} e para o servidor de forma limpa.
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

    /**
     * AETHERIA_QA_REI=shake: what two spells do to the other of two real players, first as strangers, then as clanmates.
     * The absolute zero's tremor: each client logs those that reach it ([ShakeQA]). The paladin's Aegis: who it shields.
     */
    private void buildShake() {
        at(40, () -> { cmd("rodadareiqa reset"); cmd("gamemode creative"); cmd("gamerule doMobSpawning false"); cmd("gamerule sendCommandFeedback false"); });
        at(80, () -> cmd("rodadareiqa shake_prep"));
        at(140, () -> cmd("rodadareiqa shake_cast strangers"));
        at(200, () -> cmd("rodadareiqa aegis_prep"));
        at(230, () -> cmd("rodadareiqa aegis_cast"));
        at(245, () -> cmd("rodadareiqa aegis_state strangers"));
        at(340, () -> cmd("rodadareiqa clan_setup"));
        at(370, () -> cmd("rodadareiqa shake_prep"));
        at(430, () -> cmd("rodadareiqa shake_cast clanmates"));
        at(490, () -> cmd("rodadareiqa aegis_prep"));
        at(520, () -> cmd("rodadareiqa aegis_cast"));
        at(535, () -> cmd("rodadareiqa aegis_state clanmates"));
        at(620, () -> { Aetheria.LOGGER.info("[RodadaReiQA] shake scenario finished"); stopping = true; cmd("stop"); });
        end = 680;
    }

    /**
     * AETHERIA_QA_REI=temple: two real players solve the buried temple together with flint and steel. First out of turn
     * (one lights the dawn, the other the dusk: all go out), then the sun's way, taking turns.
     */
    private void buildTemple() {
        at(40, () -> { cmd("rodadareiqa reset"); cmd("gamemode creative"); cmd("gamerule doMobSpawning false"); cmd("gamerule sendCommandFeedback false"); cmd("tp @s 310 125 308"); });
        at(100, () -> cmd("place template aetheria:lairs/templo_do_sol 300 100 300"));
        String me = "AetheriaQA", friend = "AetheriaAlly";
        String[][] turns = {{me, "dawn"}, {friend, "dusk"}, {me, "dawn"}, {friend, "noon"}, {me, "dusk"}};
        at(130, () -> { cmd("tp @s 310 112 308"); cmd("gamemode creative AetheriaAlly"); cmd("tp AetheriaAlly 311 112 308"); });
        for (int i = 0; i < turns.length; i++) {
            int s = 500 + i * 80; String who = turns[i][0], part = turns[i][1]; int n = i + 1;
            at(s, () -> cmd("suntemple stand " + who + " " + part));
            at(s + 30, () -> shot("temple-" + n + "-before.png"));
            at(s + 35, () -> cmd("tellraw " + who + " \"[QA] use\""));
            at(s + 60, () -> { shot("temple-" + n + "-after.png"); cmd("suntemple state"); });
        }
        int done = 500 + turns.length * 80;
        at(done, () -> cmd("suntemple look"));
        at(done + 30, () -> shot("temple-open.png"));
        at(done + 60, () -> { Aetheria.LOGGER.info("[RodadaReiQA] temple scenario finished"); stopping = true; cmd("stop"); });
        end = done + 120;
    }

    private void build() {
        if ("shake".equals(System.getenv("AETHERIA_QA_REI"))) { buildShake(); return; }
        if ("temple".equals(System.getenv("AETHERIA_QA_REI"))) { buildTemple(); return; }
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
        // Teleporta para Limiar e garante chunks carregados/ornamentação primeiro, depois confere tudo de forma limpa.
        t += 120;
        at(t, () -> {
            c.options.setPerspective(Perspective.FIRST_PERSON);
            cmd("rodadareiqa city_prep");
        });
        t += 40;
        at(t, () -> cmd("rodadareiqa city_check"));
        at(t + 25, () -> shot("01-limiar-training-dummy.png"));

        // Economia, Lojas Regionais, Reputação, Estalajadeiro, Reparo e Infusão +3 do Ferreiro, Fiança, Festival
        t += 45;
        at(t, () -> cmd("rodadareiqa economy_services_check"));
        at(t + 30, () -> cmd("time set 14000"));
        at(t + 65, () -> shot("03-limiar-festival-night.png"));

        // 4 Inscrições Elementais + Frasco de Convergência Solo num Guerreiro puro (também carrega os chunks da arena em volta de 200,115,200)
        t += 85;
        at(t, () -> {
            cmd("time set noon");
            cmd("rodadareiqa inscriptions_vial_check");
        });

        // Interior mobiliado da Ruína do Fim (colocada em chunks já carregados ao lado da arena), Altar do Coração de Atlântida, estelas do Submundo, Mapas de Explorador
        t += 45;
        at(t, () -> cmd("rodadareiqa structures_realms_check"));
        at(t + 35, () -> shot("04-end-ruin-archive.png"));

        // Clãs 2.0 com um 2º cliente REAL (AetheriaAlly): /cla lema, /cla cor, chat /c, ClanScreen, PartyHud reais, Lock-On ignora aliado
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
            // Testa o Lock-On do cliente real olhando direto para AetheriaAlly (4 blocos ao sul)
            LockOn.debugToggle(c);
            seen("lockOnIgnoresClanmate", LockOn.target() == null);
            shot("06-party-hud-with-ally.png");
        });

        // Os 4 Campeões Elementais lutando de verdade em sobrevivência, executando AMBAS as Assinaturas A e B!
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

        // Dragão 2.0: montaria com sinergia, voo inclinado nas curvas, DragonHud, Trompa do Chamado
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
        // Tela de Viagem Rápida (Limiar e Vidral já estão construídas!) + viagem rápida real Limiar -> Vidral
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

        // Telas de UI: ArsenalGuide (com 4 armas elementais), EnchantmentGuide página 2, Reset do Bestiário, KeyGuide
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
            ench.setPage(1); // página 2: 4 inscrições elementais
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
            var keys = new com.aetheria.client.journey.TravelerDiaryScreen(com.aetheria.journey.DiaryRules.Section.CONTROLS);
            open(keys, 22);
        });
        at(t + 86, () -> shot("13-key-guide.png"));
        at(t + 96, () -> c.setScreen(null));

        // Termina e para o servidor de forma limpa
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
