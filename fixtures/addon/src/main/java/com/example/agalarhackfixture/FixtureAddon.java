package com.example.agalarhackfixture;

import me.mrhakan.agalarhack.api.AddonContext;
import me.mrhakan.agalarhack.api.AddonWidget;
import me.mrhakan.agalarhack.api.AgalarHackAddon;
import me.mrhakan.agalarhack.api.AgalarHackApi;
import me.mrhakan.agalarhack.commands.Command;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A third-party addon, in its own package, compiled and packaged into its own jar.
 *
 * <p>This exists because the in-tree game-test addon proves the entrypoint and nothing about
 * packaging: its classes are on the client's own classpath and its entrypoint is declared in the
 * game-test mod's {@code fabric.mod.json}. This one is built as a separate artifact with its own
 * mod metadata and is discovered by the Fabric loader from that jar, which is what an installed
 * addon actually is.
 *
 * <p>Deliberately not under {@code me.mrhakan.agalarhack}: if any of this compiled only because it
 * shared a package with the client, that would be worth finding out here rather than from an addon
 * author.
 */
public class FixtureAddon implements AgalarHackAddon {
    public static final String MODULE = "ExternalFixtureModule";
    public static final String COMMAND = "externalfixture";

    private int ticks, closedTicks, joined, left, heard, drawn;
    private boolean broken;

    @Override
    public void onAgalarHackReady(AddonContext context) {
        // The version check exactly as docs/ADDONS.md recommends it, through the method rather than
        // a constant. If this were a constant, javac would inline it and this check would compare
        // the literal against itself in a jar that was built once and then run against anything.
        if (!AgalarHackApi.supports(2)) {
            context.logger().warn("built against API 2, found {}; not registering",
                    AgalarHackApi.version());
            return;
        }
        context.logger().info("external addon {} {} registering", context.id(), context.version());
        context.addModule(new Module(MODULE, Category.MISC, "Registered by an external addon jar") {
            @Override
            public void selfSettings() {
                // A setting of the addon's own, so the test can tell whether the client applied
                // settings to a module that arrived from outside its own jar.
                addBooleanSetting("externalFlag", true, "Declared by the external addon");
            }
        });
        context.addCommand(new Command(COMMAND, "Registered by an external addon jar", COMMAND) {
            @Override public void onCommand(String[] args) {
                // Said out loud so that a test in another jar can read it.
                context.notify(AddonContext.Notice.SUCCESS, "fixture: " + ticks + " ticks, " + joined + " joined, " + left + " left, heard " + heard + ", drawn " + drawn + (closedTicks > 0 ? ", closed one still called" : ""));
                if (args.length > 1 && args[1].equals("break")) broken = true;
            }
        });
        context.addWidget(new AddonWidget() {
            @Override public String id() { return "box"; }
            @Override public String title() { return "Fixture box"; }
            @Override public int width() { return 24; }
            @Override public int height() { return 12; }
            @Override public void render(GuiGraphicsExtractor graphics) { drawn++; graphics.fill(0, 0, 24, 12, 0xFF00FF00); }
        });
        context.events().onTick(() -> { ticks++; if (broken) throw new IllegalStateException("the fixture was told to break"); });
        context.events().onWorldJoined(() -> joined++);
        context.events().onWorldLeft(() -> left++);
        context.events().onChat(chat -> { if (chat.text().contains("fixture-hide")) { heard++; chat.hide(); } });
        context.events().onTick(() -> closedTicks++).close();
    }
}
