package me.mrhakan.agalarhack.config;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KitCodecTest {
    @Test void whatGoesInComesOut() {
        Map<String, Map<String, Integer>> kits = new LinkedHashMap<>();
        kits.put("pvp", new LinkedHashMap<>(Map.of("minecraft:end_crystal", 128)));
        kits.put("travel", new LinkedHashMap<>(Map.of("minecraft:firework_rocket", 192)));
        assertEquals(kits, KitCodec.decode(KitCodec.encode(kits)));
    }

    @Test void badEntriesAreSkippedAndTheRestIsKept() {
        var kits = KitCodec.decode("""
                {"schemaVersion": 1, "kits": {"Good": {"golden_apple": 16, "minecraft:totem_of_undying": 2.9, "no such!": 4, "dirt": 0, "stone": "many"},
                 "two words": {"dirt": 1}, "empty": {}, "list": [1, 2]}}""");
        assertEquals(Map.of("good", Map.of("minecraft:golden_apple", 16, "minecraft:totem_of_undying", 2)), kits);
    }

    @Test void aDamagedFileIsRefused() {
        assertThrows(RuntimeException.class, () -> KitCodec.decode("{"));
        assertThrows(IllegalArgumentException.class, () -> KitCodec.decode("[]"));
        assertThrows(IllegalArgumentException.class, () -> KitCodec.decode("{\"schemaVersion\": 1}"));
        assertThrows(IllegalArgumentException.class, () -> KitCodec.decode("{\"schemaVersion\": 9, \"kits\": {}}"));
        assertThrows(IllegalArgumentException.class, () -> KitCodec.decode("x".repeat(KitCodec.MAX_BYTES + 1)));
    }

    @Test void namesAreOneWord() {
        assertEquals("base-2", KitCodec.name(" Base-2 "));
        assertNull(KitCodec.name("two words"));
        assertNull(KitCodec.name(""));
        assertNull(KitCodec.name(null));
    }
}
