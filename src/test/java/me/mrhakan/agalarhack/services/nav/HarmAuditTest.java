package me.mrhakan.agalarhack.services.nav;

import java.io.IOException;
import java.net.URI;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Asks the game itself which of its blocks do something to whoever walks into, onto or down on them.
 *
 * <p>A list of dangerous blocks written from memory is right until the next version. This one is read
 * out of the classes of the version being built against, so a block that is new and hurts fails the
 * build until {@link BlockTraits} has been taught about it, and it is named here.
 */
class HarmAuditTest {
    private static final String BLOCKS = "/net/minecraft/world/level/block";
    /** What a block calls to do harm or to hold on to somebody. */
    private static final Set<String> HARMS = Set.of("hurt", "hurtServer", "hurtOrSimulate", "lavaHurt", "lavaIgnite", "igniteForSeconds",
            "setRemainingFireTicks", "makeStuckInBlock", "addEffect", "addDeltaMovement", "explode");

    /** Every class of block that harms, and what the navigator makes of it. */
    private static final Map<String, String> KNOWN = Map.ofEntries(
            Map.entry("BaseFireBlock", "HURTS"), Map.entry("SweetBerryBushBlock", "HURTS"), Map.entry("WitherRoseBlock", "HURTS"),
            Map.entry("WebBlock", "HURTS"), Map.entry("PowderSnowBlock", "HURTS"), Map.entry("LavaCauldronBlock", "HOT"),
            Map.entry("CactusBlock", "HOT"), Map.entry("CampfireBlock", "HOT while lit"), Map.entry("MagmaBlock", "HOT and SEARS"),
            Map.entry("PotentSulfurBlockEntity", "a geyser: LiveTerrain keeps out of the column above"),
            Map.entry("BeaconBlockEntity", "does good"), Map.entry("ConduitBlockEntity", "does good, and hurts monsters"), Map.entry("BellBlockEntity", "shows raiders"),
            Map.entry("BedBlock", "explodes for whoever sleeps in it in the wrong place, which nobody does on the way"),
            Map.entry("RespawnAnchorBlock", "explodes for whoever uses it, which nobody does on the way"),
            Map.entry("EyeblossomBlock", "poisons bees"));

    /** Every class with a landing of its own, and what the navigator makes of it. */
    private static final Map<String, String> LANDINGS = Map.of("Block", "Harm.fall, with the reduction of beds",
            "HayBlock", "SOFT", "HoneyBlock", "SOFT", "SlimeBlock", "BOUNCY", "PowderSnowBlock", "HURTS, so no floor", "FarmlandBlock", "is trampled, and hurts like any other",
            "PointedDripstoneBlock", "HOT, so no floor", "IcicleBlock", "HOT, so no floor", "TurtleEggBlock", "breaks, and hurts like any other");

    @Test void everyBlockThatHurtsIsKnown() throws IOException {
        assertEquals(new TreeSet<>(KNOWN.keySet()), found((name, method) -> HARMS.contains(method), Kind.CALLS), "the blocks of the game that hurt are not the ones the navigator knows");
    }

    @Test void everyLandingIsKnown() throws IOException {
        assertEquals(new TreeSet<>(LANDINGS.keySet()), found((name, method) -> method.equals("fallOn"), Kind.DECLARES), "the blocks of the game that change a fall are not the ones the navigator knows");
    }

    /** Every class that does something when trodden on, and what the navigator makes of it. */
    private static final Map<String, String> TRODDEN = Map.of("Block", "nothing", "MagmaBlock", "HOT and SEARS", "SlimeBlock", "SLOW enough as it is",
            "BrittleIceBlock", "caution", "TurtleEggBlock", "caution", "SculkSensorBlock", "caution", "SculkShriekerBlock", "caution", "RedStoneOreBlock", "lights up");

    @Test void everythingThatMindsBeingTroddenOnIsKnown() throws IOException {
        assertEquals(new TreeSet<>(TRODDEN.keySet()), found((name, method) -> method.equals("stepOn"), Kind.DECLARES), "the blocks of the game that do something when trodden on are not the ones the navigator knows");
    }

    private enum Kind { CALLS, DECLARES }
    private interface Wanted { boolean is(String type, String method); }

    /** The blocks a class of which, their block entity included, calls or declares such a method. */
    private static TreeSet<String> found(Wanted wanted, Kind kind) throws IOException {
        TreeSet<String> names = new TreeSet<>();
        URI jar;
        try { jar = HarmAuditTest.class.getResource(BLOCKS + "/Block.class").toURI(); } catch (java.net.URISyntaxException impossible) { throw new AssertionError(impossible); }
        try (FileSystem files = FileSystems.newFileSystem(jar, Map.of()); Stream<Path> blocks = Files.list(files.getPath(BLOCKS)); Stream<Path> entities = Files.list(files.getPath(BLOCKS + "/entity"))) {
            for (Path file : Stream.concat(blocks, entities).filter(path -> path.toString().endsWith(".class")).toList()) {
                String name = file.getFileName().toString().replaceAll("(\\$.*)?\\.class$", "");
                new ClassReader(Files.readAllBytes(file)).accept(new ClassVisitor(Opcodes.ASM9) {
                    @Override public MethodVisitor visitMethod(int access, String method, String desc, String signature, String[] exceptions) {
                        if (kind == Kind.DECLARES) { if (wanted.is(name, method)) names.add(name); return null; }
                        return new MethodVisitor(Opcodes.ASM9) {
                            @Override public void visitMethodInsn(int opcode, String owner, String called, String type, boolean face) { if (wanted.is(owner, called)) names.add(name); }
                            @Override public void visitInvokeDynamicInsn(String called, String type, org.objectweb.asm.Handle boot, Object... with) {
                                for (Object one : with) if (one instanceof org.objectweb.asm.Handle handle && wanted.is(handle.getOwner(), handle.getName())) names.add(name);
                            }
                        };
                    }
                }, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
            }
        }
        return names;
    }
}
