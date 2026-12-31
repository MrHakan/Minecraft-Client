package me.mrhakan.agalarhack.skin;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.mixin.PostChainAccessor;
import me.mrhakan.agalarhack.mixin.PostPassAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * What the light of a skin has to know about the world: where the camera looks, where the sun stands, how much sky there is.
 *
 * <p>The light itself is a screen effect like the ones the game has for looking through the eyes of a creeper, in the
 * skin's pack. The game runs it at the end of every frame and gives its passes numbers that never change. Those of the
 * block called {@code Scene} are exchanged for the ones of the frame just before, and put back right after, because the game
 * throws away what is in there when it loads its resources again.
 */
public final class SceneLight {
    private static final String BLOCK = "Scene";
    private static final int SIZE = new Std140SizeCalculator().putMat4f().putMat4f().putVec4().putVec4().putVec4().putVec4().putVec4().get();
    private static final Matrix4f projection = new Matrix4f();
    private static final List<Runnable> back = new ArrayList<>();
    private static MappableRingBuffer numbers;
    private static float open = 1, dry = 1;
    private static long before;
    private static boolean failed;

    private SceneLight() { }

    /** The projection the world is drawn with, the bobbing of a walk included. */
    public static void drawnWith(Matrix4f matrix) { projection.set(matrix); }
    public static Matrix4f drawnWith() { return projection; }

    /** Before the effects of a frame are drawn. */
    public static void begin(List<PostChain> effects, GameRenderState state) {
        if (failed || !GameSkin.worn()) return;
        try {
            for (PostChain effect : effects) for (PostPass pass : ((PostChainAccessor) effect).agalarhack$passes()) {
                Map<String, GpuBuffer> uniforms = ((PostPassAccessor) pass).agalarhack$uniforms();
                GpuBuffer own = uniforms.get(BLOCK);
                if (own == null) continue;
                if (back.isEmpty()) write(state);
                uniforms.put(BLOCK, numbers.currentBuffer());
                back.add(() -> uniforms.put(BLOCK, own));
            }
        } catch (RuntimeException failure) {
            // Without these numbers the effect still runs, only without a tree and without mist.
            failed = true;
            AgalarHackClient.LOGGER.error("The light of the skin could not be told about the world", failure);
        }
    }

    /** And right after. */
    public static void end() {
        if (back.isEmpty()) return;
        back.forEach(Runnable::run);
        back.clear();
        numbers.rotate();
    }

    private static void write(GameRenderState state) {
        if (numbers == null) numbers = new MappableRingBuffer(() -> "Agalar Hack scene", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, SIZE);
        Minecraft mc = Minecraft.getInstance();
        CameraRenderState camera = state.levelRenderState.cameraRenderState;
        SkyRenderState sky = state.levelRenderState.skyRenderState;
        long now = System.nanoTime();
        float passed = Math.min((now - before) / 1e9f, 0.25f);
        before = now;
        // Eyes take a moment to get used to a cave, and so does the mist.
        open += ((mc.level == null ? 1 : mc.level.getBrightness(LightLayer.SKY, camera.blockPos) / 15f) - open) * Math.min(1, passed * 2.5f);
        // Neither under water nor blind is there a sky, and nothing of the skin's own may shine through there.
        dry += ((camera.fogType == FogType.NONE && !camera.entityRenderState.doesMobEffectBlockSky ? 1 : 0) - dry) * Math.min(1, passed * 8);
        boolean above = sky.skybox == DimensionType.Skybox.OVERWORLD;
        Matrix4f toScreen = new Matrix4f(projection).mul(camera.viewRotationMatrix);
        // The game turns the sun about the axis that points north, from the east over the top to the west.
        Vector3f sun = new Vector3f(-Mth.sin(sky.sunAngle), Mth.cos(sky.sunAngle), 0);
        float day = above ? smooth((sun.y + 0.14f) / 0.38f) : 0, rain = above ? 1 - sky.rainBrightness : 0;
        Vector4f at = toScreen.transform(new Vector4f(sun.x, sun.y, sun.z, 0));
        boolean ahead = at.w > 0.05f;
        float shines = !above || !ahead ? 0 : smooth((sun.y + 0.10f) / 0.16f) * (1 - 0.9f * rain) * dry * smooth((at.w - 0.05f) / 0.4f);
        Matrix4f toWorld = toScreen.invert(new Matrix4f());
        float width = state.windowRenderState.width, height = Math.max(1, state.windowRenderState.height);
        try (GpuBufferSlice.MappedView view = numbers.currentBuffer().map(false, true)) {
            Std140Builder.intoBuffer(view.data()).putMat4f(toWorld).putMat4f(toScreen)
                    .putVec4(sun.x, sun.y, sun.z, day)
                    .putVec4(ahead ? at.x / at.w * 0.5f + 0.5f : 0.5f, ahead ? at.y / at.w * 0.5f + 0.5f : 0.5f, shines, width / height)
                    .putVec4(camera.fogData.color.x(), camera.fogData.color.y(), camera.fogData.color.z(), rain)
                    .putVec4(camera.fogData.renderDistanceStart, camera.fogData.renderDistanceEnd, 0, 0)
                    .putVec4(above ? 1 : 0, open, seconds(now, GameDress.moves()), 1 - dry);
        }
    }

    /** What clouds drift by, lamps blink and grain dances by. It stands still for whoever wants nothing to move. */
    static float seconds(long nanos, boolean moves) { return moves ? nanos % 3_600_000_000_000L / 1e9f : 0; }

    private static float smooth(float t) { float x = Math.clamp(t, 0, 1); return x * x * (3 - 2 * x); }
}
