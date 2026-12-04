package com.aetheria.city;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CityDiscoveryTest {
    @Test
    void discoveryIsIdempotentAndSanitizesBlankOrDuplicateEntries() {
        var data = new CityDiscovery.Data(Arrays.asList("limiar", "", null, "limiar", "vidral"));
        assertEquals(List.of("limiar", "vidral"), data.cities());
        assertTrue(data.has("limiar"));
        assertTrue(data.has("vidral"));
        assertFalse(data.has("forjaluto"));

        var same = data.with("limiar");
        assertSame(data, same);
        assertSame(data, data.with(""));
        assertSame(data, data.with(null));

        var added = data.with("valcoroa");
        assertEquals(List.of("limiar", "vidral", "valcoroa"), added.cities());
        assertTrue(added.has("valcoroa"));
    }
}
