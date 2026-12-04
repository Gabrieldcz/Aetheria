package com.aetheria.city;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class GuardMultiShunTest {
    @Test
    void multipleShunnedTargetsNeverMaskReachableFoe() {
        UUID a = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID b = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID c = UUID.fromString("00000000-0000-0000-0000-000000000003");
        var list = List.of(
                new CityStreetLife.TargetCandidate<>("wall_zombie_1", a, 3.0, true, false),
                new CityStreetLife.TargetCandidate<>("wall_zombie_2", b, 5.0, true, false),
                new CityStreetLife.TargetCandidate<>("reachable_skeleton", c, 11.0, false, false)
        );
        assertEquals("wall_zombie_1", CityStreetLife.pickBestTarget(list, Set.of()));
        assertEquals("wall_zombie_2", CityStreetLife.pickBestTarget(list, Set.of(a)));
        // Evitar os dois mobs inalcançáveis precisa expor na hora o terceiro inimigo válido!
        assertEquals("reachable_skeleton", CityStreetLife.pickBestTarget(list, Set.of(a, b)));
        assertNull(CityStreetLife.pickBestTarget(list, Set.of(a, b, c)));
    }

    @Test
    void attackingMobAndWantedPlayerPriorityPreserved() {
        UUID passive = UUID.fromString("00000000-0000-0000-0000-000000000010");
        UUID wanted = UUID.fromString("00000000-0000-0000-0000-000000000011");
        UUID attacker = UUID.fromString("00000000-0000-0000-0000-000000000012");
        var list = List.of(
                new CityStreetLife.TargetCandidate<>("idle_mob", passive, 4.0, false, false),
                new CityStreetLife.TargetCandidate<>("wanted_player", wanted, 6.0, false, true),
                new CityStreetLife.TargetCandidate<>("attacking_mob", attacker, 11.0, true, false)
        );
        // attacking_mob: 11 - 10 = 1.0; wanted_player: 6 - 4 = 2.0; idle_mob: 4.0
        assertEquals("attacking_mob", CityStreetLife.pickBestTarget(list, Set.of()));
        assertEquals("wanted_player", CityStreetLife.pickBestTarget(list, Set.of(attacker)));
        assertEquals("idle_mob", CityStreetLife.pickBestTarget(list, Set.of(attacker, wanted)));
    }
}
