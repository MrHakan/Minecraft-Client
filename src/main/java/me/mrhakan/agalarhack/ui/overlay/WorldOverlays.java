package me.mrhakan.agalarhack.ui.overlay;

import java.util.List;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.ClientServices;
import me.mrhakan.agalarhack.services.OverlayTimings;
import me.mrhakan.agalarhack.services.RenderService;
import me.mrhakan.agalarhack.ui.ViewCulling;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/**
 * World-space overlays built for Minecraft 26.4's submit-node render pipeline.
 *
 * <p>Adding an overlay means writing one {@link WorldOverlay} and listing it here. The list order is
 * the draw order: labels are submitted in it, then every overlay's lines go into the one shared
 * line buffer in it.
 *
 * <p>While something asks for {@link OverlayTimings}, each overlay's labels and lines are timed into
 * one per-frame sample under its module's name, and each pass separately as well. Otherwise the only
 * added cost is opening the frame.
 */
public final class WorldOverlays {
    private static final List<WorldOverlay<?>> OVERLAYS = List.of(
            new EntityOverlays.EspOverlay(),
            new BlockOverlays.StorageOverlay(),
            new BlockOverlays.BlockOverlay(),
            new PathOverlays.TrajectoryOverlay(),
            new BlockOverlays.SpawnOverlay(),
            new BlockOverlays.HoleOverlay(),
            new BlockOverlays.ChunkOverlay(),
            new BlockOverlays.SchematicOverlay(),
            new EntityOverlays.ProjectileOverlay(),
            new EntityOverlays.TracerOverlay(),
            new PathOverlays.BreadcrumbOverlay(),
            new PathOverlays.RouteOverlay(),
            new EntityOverlays.NametagOverlay(),
            new EntityOverlays.ItemOverlay(),
            new EntityOverlays.LogoutOverlay(),
            new EntityOverlays.TntOverlay(),
            new PathOverlays.WaypointOverlay(),
            new PathOverlays.FreecamBodyOverlay());

    private WorldOverlays() {
    }

    /** What ESP drew in its last frame. */
    public record EspDrawn(int labels, int boxes, int tracers) { }

    /**
     * For the game test that checks ESP's view culling: labels and boxes off screen are skipped,
     * tracers never are. Read on the render thread.
     */
    public static EspDrawn lastEspDrawn() {
        return new EspDrawn(EntityOverlays.espLabelsDrawn, EntityOverlays.espBoxesDrawn, EntityOverlays.espTracersDrawn);
    }

    /** The overlays in draw order, for tests and diagnostics. */
    public static List<WorldOverlay<?>> overlays() {
        return OVERLAYS;
    }

    public static void collect(LevelSubmitContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        // Resolved once per frame and handed to the deferred line pass, which runs after collection.
        Module[] active = new Module[OVERLAYS.size()];
        boolean any = false;
        for (int index = 0; index < active.length; index++) {
            active[index] = OVERLAYS.get(index).resolve(AgalarHackClient.moduleManager);
            any |= active[index] != null;
        }
        // Opened before the early return, so overlays that stopped drawing leave the figures too.
        OverlayTimings.Frame cost = ClientServices.require(OverlayTimings.class).beginFrame(active.length);
        if (!any) return;
        if (cost != null) {
            for (int index = 0; index < active.length; index++) {
                if (active[index] != null) cost.drawn(index, OVERLAYS.get(index).moduleName());
            }
        }

        var renderService = ClientServices.require(RenderService.class);
        // Built once per frame from the frustum the game already prepared, then shared by every
        // box-shaped overlay. Line overlays deliberately do not use it; see ViewCulling.
        OverlayFrame frame = new OverlayFrame(mc, ctx, ctx.levelState().cameraRenderState.pos, ViewCulling.of(ctx));
        for (int index = 0; index < active.length; index++) {
            WorldOverlay<?> overlay = OVERLAYS.get(index);
            Module module = active[index];
            if (module != null && overlay.hasLabels()) {
                long started = cost == null ? 0 : System.nanoTime();
                renderService.guard(module, () -> overlay.labels(frame, module));
                if (cost != null) cost.addLabels(index, System.nanoTime() - started);
            }
        }

        var submittedLevel = mc.level;
        var submittedPlayer = mc.player;
        ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), RenderTypes.lines(), (pose, buffer) -> {
            if (mc.level != submittedLevel || mc.player != submittedPlayer || mc.player == null) return;
            for (int index = 0; index < active.length; index++) {
                WorldOverlay<?> overlay = OVERLAYS.get(index);
                Module module = active[index];
                if (module != null && overlay.hasLines()) {
                    long started = cost == null ? 0 : System.nanoTime();
                    renderService.guard(module, () -> overlay.lines(frame, module, pose, buffer));
                    if (cost != null) cost.addLines(index, System.nanoTime() - started);
                }
            }
        });
    }
}
