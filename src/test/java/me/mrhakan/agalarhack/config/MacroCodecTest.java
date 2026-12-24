package me.mrhakan.agalarhack.config;

import com.mojang.blaze3d.platform.InputConstants;
import me.mrhakan.agalarhack.services.MacroDefinitions;
import me.mrhakan.agalarhack.services.MacroDefinitions.Kind;
import me.mrhakan.agalarhack.services.MacroDefinitions.Macro;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MacroCodecTest {
    @Test void roundTripPreservesEveryField() {
        var original = java.util.List.of(
                new Macro(InputConstants.KEY_H, false, Kind.CHAT, "hello there"),
                new Macro(InputConstants.MOUSE_BUTTON_4, true, Kind.TOGGLE, "Flight"));
        assertEquals(original, MacroCodec.decode(MacroCodec.encode(original)));
    }

    @Test void macrosFromBeforeSdlKeepTheirKeys() {
        var decoded = MacroCodec.decode("""
            {"schemaVersion":1,"macros":[
              {"key":72,"mouse":false,"kind":"chat","action":"h"},
              {"key":1,"mouse":true,"kind":"chat","action":"right click"},
              {"key":-101,"mouse":true,"kind":"chat","action":"right click, bind form"},
              {"key":314,"mouse":false,"kind":"chat","action":"F25, which no longer exists"}
            ]}""");
        assertEquals(java.util.List.of(
                new Macro(InputConstants.KEY_H, false, Kind.CHAT, "h"),
                new Macro(InputConstants.MOUSE_BUTTON_RIGHT, true, Kind.CHAT, "right click"),
                new Macro(InputConstants.MOUSE_BUTTON_RIGHT, true, Kind.CHAT, "right click, bind form")), decoded);
        // Saved again it is the named form, so the numbers are never read twice.
        String saved = MacroCodec.encode(decoded);
        assertTrue(saved.contains("key.keyboard.h") && saved.contains("key.mouse.right"), saved);
        assertEquals(decoded, MacroCodec.decode(saved));
    }

    @Test void unusableEntriesAreSkippedSoTheRestStillLoad() {
        String raw = """
            {"schemaVersion":1,"macros":[
              {"key":72,"mouse":false,"kind":"chat","action":"good"},
              {"key":"notanumber","kind":"chat","action":"bad"},
              {"key":73,"kind":"nonsense","action":"bad"},
              {"key":74,"kind":"chat"},
              "not an object"
            ]}""";
        var decoded = MacroCodec.decode(raw);
        assertEquals(1, decoded.size());
        assertEquals("good", decoded.get(0).action());
    }

    @Test void missingMouseFlagDefaultsToKeyboard() {
        var decoded = MacroCodec.decode("{\"macros\":[{\"key\":72,\"kind\":\"cmd\",\"action\":\"toggle Flight\"}]}");
        assertFalse(decoded.get(0).mouse());
        assertEquals(Kind.COMMAND, decoded.get(0).kind());
    }

    @Test void structuralDamageIsRejectedSoTheFileIsPreserved() {
        assertThrows(RuntimeException.class, () -> MacroCodec.decode("[]"));
        assertThrows(RuntimeException.class, () -> MacroCodec.decode("{\"schemaVersion\":1}"));
        assertThrows(RuntimeException.class, () -> MacroCodec.decode("{\"macros\":{}}"));
        assertThrows(IllegalArgumentException.class, () -> MacroCodec.decode(null));
        assertThrows(IllegalArgumentException.class,
                () -> MacroCodec.decode("{\"schemaVersion\":99,\"macros\":[]}"));
    }

    @Test void oversizedFilesAreRejectedBeforeParsing() {
        String padded = "{\"macros\":[],\"pad\":\"" + "x".repeat(MacroCodec.MAX_BYTES) + "\"}";
        assertThrows(IllegalArgumentException.class, () -> MacroCodec.decode(padded));
    }

    @Test void decodingIsBoundedByTheMacroLimit() {
        var many = new java.util.ArrayList<Macro>();
        for (int i = 4; i < MacroDefinitions.MAX_MACROS + 20; i++) many.add(new Macro(i, false, Kind.CHAT, "x"));
        assertEquals(MacroDefinitions.MAX_MACROS, MacroCodec.decode(MacroCodec.encode(many)).size());
    }
}
