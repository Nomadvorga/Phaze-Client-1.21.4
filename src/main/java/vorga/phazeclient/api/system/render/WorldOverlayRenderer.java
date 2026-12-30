package vorga.phazeclient.api.system.render;

import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.ShaderProgramKeys;
import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.*;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import vorga.phazeclient.api.system.nametag.NametagBatchRenderer;
import vorga.phazeclient.implement.features.modules.integration.FTHelperRenderer;
import vorga.phazeclient.implement.features.modules.integration.HolyWorldHelperRenderer;
import vorga.phazeclient.implement.features.modules.overlay.HitRange;
import vorga.phazeclient.implement.features.modules.trajectory.PredictionsRenderer;
import vorga.phazeclient.implement.hitrange.HitRangeCircleRenderer;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public final class WorldOverlayRenderer {
    private static final Map<Key, Batch> BATCHES = new LinkedHashMap<>();
    // The cache may contain hundreds of idle atlas pages. Only visit this frame's writers on submission.
    private enum Stage { SURFACES, LINES, BACKDROPS, LABEL_TEXT, GLYPHS }
    private static final List<List<Batch>> ACTIVE = List.of(new ArrayList<>(), new ArrayList<>(),
            new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
    private static final LabelDepth LABEL_DEPTH = new LabelDepth();
    private static final Identifier LABEL_PAGE = Identifier.of("phaze", "nametag_page");
    private static final Identifier BACKDROP = Identifier.of("phaze", "nametag_backdrop");
    private static final Identifier TEXTURED = Identifier.of("phaze", "textured");
    // Native 1.21.4 keeps line width in GL state; the batch key isolates each requested width.
    private static final Key LINE_DEPTH = geometry(VertexFormat.DrawMode.LINES, VertexFormats.LINES, true);
    private static final Key LINE_VISIBLE = geometry(VertexFormat.DrawMode.LINES, VertexFormats.LINES, false);
    private static final Key FACE_DEPTH = geometry(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR, true);
    private static final Key FACE_VISIBLE = geometry(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR, false);
    private static final Key BACKDROP_DEPTH = backdrop(true);
    private static final Key BACKDROP_VISIBLE = backdrop(false);
    private static final Key PLAIN_DEPTH = plain(true);
    private static final Key PLAIN_VISIBLE = plain(false);
    private static final MatrixStack OVERLAY_MATRICES = new MatrixStack();
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static boolean recording;
    private static boolean drawing;
    private static long frame;
    private static Vec3d camera;
    private static RenderTickCounter tickCounter;
    private static final PlayerEntityRenderState SELF_STATE = new PlayerEntityRenderState();
    private static final MatrixStack PLAYER_MATRICES = new MatrixStack();
    private WorldOverlayRenderer() {}

    public static void beginFrame(Matrix4f view, Matrix4f projection, Camera worldCamera, RenderTickCounter counter) {
        if (IrisCompat.isShadowPass()) return;
        if (recording) discardActive(); // previous world pass was interrupted
        if ((frame & 63) == 0) retireIdleBatches();
        frame++;
        LABEL_DEPTH.beginFrame();
        VIEW.set(view);
        PROJECTION.set(projection);
        camera = worldCamera.getPos();
        tickCounter = counter;
        recording = true;
    }

    private static void retireIdleBatches() {
        for (var iterator = BATCHES.entrySet().iterator(); iterator.hasNext();) {
            Batch batch = iterator.next().getValue();
            if (frame - batch.lastUsed > 300) {
                batch.allocator.close();
                iterator.remove();
            }
        }
    }

    public static boolean isRecording() { return recording && !IrisCompat.isShadowPass(); }

    public static Matrix4f projectionMatrix() { return projectionMatrix(new Matrix4f()); }
    public static Matrix4f projectionMatrix(Matrix4f target) { return target.set(PROJECTION); }

    public static BufferBuilder buffer(VertexFormat.DrawMode mode, VertexFormat format, float width, boolean depth) {
        if (mode == VertexFormat.DrawMode.LINES && format == VertexFormats.LINES) {
            return buffer(new Key(mode, format, null, Math.max(1, width), depth, null, false, false));
        }
        if (mode == VertexFormat.DrawMode.QUADS && format == VertexFormats.POSITION_COLOR) {
            return buffer(depth ? FACE_DEPTH : FACE_VISIBLE);
        }
        return buffer(geometry(mode, format, depth));
    }

    private static Key geometry(VertexFormat.DrawMode mode, VertexFormat format, boolean depth) {
        return new Key(mode, format, null, 1, depth, null, false, false);
    }

    private static Key backdrop(boolean depth) {
        return new Key(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR,
                BACKDROP, 1, depth, null, false, false);
    }

    private static Key plain(boolean depth) {
        return new Key(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR,
                BACKDROP, 1, depth, null, false, false);
    }

    public static BufferBuilder plainLabelBuffer(boolean depth) {
        return buffer(depth ? PLAIN_DEPTH : PLAIN_VISIBLE);
    }

    public static BufferBuilder nametagBuffer(boolean depth) {
        return buffer(depth ? BACKDROP_DEPTH : BACKDROP_VISIBLE);
    }

    public static BufferBuilder texturedBuffer(Identifier texture, boolean depth) {
        return buffer(new Key(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR, texture, 1, depth, null, false, false));
    }

    // Iris extends the world glyph format while collecting vertices. These batches are consumed
    // after world rendering, using the original font pipeline and its unextended stride.
    private static final VertexFormat OVERLAY_GLYPH = overlayGlyphFormat();

    private static VertexFormat overlayGlyphFormat() { return VertexFormats.POSITION_COLOR_TEXTURE_LIGHT; }

    private static VertexFormat deferredFormat(RenderLayer layer) { return layer.getVertexFormat(); }

    private static BufferBuilder buffer(Key key) {
        Batch batch = BATCHES.computeIfAbsent(key, ignored -> new Batch());
        batch.lastUsed = frame;
        if (batch.builder == null) {
            batch.activeKey = key;
            ACTIVE.get(key.stage().ordinal()).add(batch);
            VertexFormat format = key.format == VertexFormats.POSITION_COLOR_TEXTURE_LIGHT ? OVERLAY_GLYPH : key.format;
            batch.builder = new BufferBuilder(batch.allocator, key.mode, format);
        }
        return batch.builder;
    }

    // The font renderer asks for a buffer per glyph. Reuse the last writer only within its pass.
    private static RenderLayer lastLayer;
    private static BufferBuilder lastWriter;

    public static final VertexConsumerProvider CONSUMERS = layer -> {
        if (lastLayer == layer && lastWriter != null) return lastWriter;
        if (layer.getVertexFormat() == VertexFormats.LINES && layer == RenderLayer.getLines()) {
            return buffer(VertexFormat.DrawMode.LINES, VertexFormats.LINES, 1, true);
        }
        if (layer.getVertexFormat() == VertexFormats.POSITION_COLOR) {
            return buffer(layer.getDrawMode(), layer.getVertexFormat(), 1, true);
        }
        BufferBuilder writer = buffer(new Key(layer.getDrawMode(), deferredFormat(layer), null, 1, true, layer, false, false));
        lastLayer = layer;
        lastWriter = writer;
        return writer;
    };

    private static RenderLayer lastLabelLayer;
    private static BufferBuilder lastLabelWriter;
    public static final VertexConsumerProvider LABELS = layer -> {
        if (lastLabelLayer == layer && lastLabelWriter != null) return lastLabelWriter;
        BufferBuilder writer = buffer(new Key(layer.getDrawMode(), deferredFormat(layer), LABEL_PAGE,
                1, true, layer, false, false));
        lastLabelLayer = layer;
        return lastLabelWriter = writer;
    };

    public static void captureLabelDepth() {
        if (!ACTIVE.get(Stage.LABEL_TEXT.ordinal()).isEmpty() && isRecording()) {
            LABEL_DEPTH.capture(MinecraftClient.getInstance().getFramebuffer());
        }
    }

    private static final Identifier GLYPHS = Identifier.of("phaze", "glyphs");

    public static final VertexConsumerProvider FADING_TEXT = layer -> buffer(new Key(VertexFormat.DrawMode.QUADS,
            VertexFormats.POSITION_TEXTURE_COLOR, GLYPHS, 1, false, layer, false, false));

    public static VertexConsumerProvider consumers(VertexConsumerProvider vanilla) { return isRecording() ? CONSUMERS : vanilla; }

    public static void draw() {
        if (!recording || IrisCompat.isShadowPass()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean polygon = GL11.glIsEnabled(GL11.GL_POLYGON_OFFSET_FILL);
        float polygonFactor = GL11.glGetFloat(GL11.GL_POLYGON_OFFSET_FACTOR);
        float polygonUnits = GL11.glGetFloat(GL11.GL_POLYGON_OFFSET_UNITS);
        int depthFunction = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        int drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        ProjectionType projectionType = RenderSystem.getProjectionType();
        int sourceRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int targetRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int sourceAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int targetAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        float lineWidth = RenderSystem.getShaderLineWidth();
        float[] color = RenderSystem.getShaderColor().clone();
        Fog fog = RenderSystem.getShaderFog();
        ShaderProgram shader = RenderSystem.getShader();
        int texture = RenderSystem.getShaderTexture(0);
        RenderSystem.getModelViewStack().pushMatrix();
        try {
            drawing = true;
            client.getFramebuffer().beginWrite(false);
            RenderSystem.getModelViewStack().set(VIEW);
            RenderSystem.setProjectionMatrix(PROJECTION, ProjectionType.PERSPECTIVE);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.setShaderFog(Fog.DUMMY);
            RenderSystem.disablePolygonOffset();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            MatrixStack matrices = new MatrixStack();
            FTHelperRenderer.renderHighlight(matrices, camera, tickCounter);
            FTHelperRenderer.renderSnowballs(matrices, camera, tickCounter);
            HolyWorldHelperRenderer.render(matrices, camera, tickCounter);
            PredictionsRenderer.render(matrices, camera, tickCounter);
            vorga.phazeclient.implement.waypoints.WaypointRenderer.render(matrices, camera);
            drawSelf(client, matrices);
            flush();
        } finally {
            drawing = false;
            recording = false;
            discardActive();
            RenderSystem.getModelViewStack().popMatrix();
            RenderSystem.setProjectionMatrix(projection, projectionType);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            RenderSystem.setShader(shader);
            RenderSystem.setShaderTexture(0, texture);
            RenderSystem.setShaderFog(fog);
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
            RenderSystem.lineWidth(lineWidth);
            RenderSystem.depthMask(depthMask);
            RenderSystem.depthFunc(depthFunction);
            RenderSystem.polygonOffset(polygonFactor, polygonUnits);
            if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            if (polygon) RenderSystem.enablePolygonOffset(); else RenderSystem.disablePolygonOffset();
            RenderSystem.blendFuncSeparate(sourceRgb, targetRgb, sourceAlpha, targetAlpha);
            if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
        }
    }

    private static void drawSelf(MinecraftClient client, MatrixStack matrices) {
        HitRange module = HitRange.getInstance();
        if (client.player == null || module == null || !module.isEnabled() || !module.showSelf.isValue()) return;
        var player = client.player;
        float delta = tickCounter.getTickDelta(false);
        SELF_STATE.x = MathHelper.lerp(delta, player.lastRenderX, player.getX());
        SELF_STATE.y = MathHelper.lerp(delta, player.lastRenderY, player.getY());
        SELF_STATE.z = MathHelper.lerp(delta, player.lastRenderZ, player.getZ());
        SELF_STATE.id = player.getId();
        SELF_STATE.playerName = player.getName();
        SELF_STATE.displayName = player.getDisplayName();
        SELF_STATE.sneaking = player.isInSneakingPose();
        matrices.push();
        try {
            matrices.translate(SELF_STATE.x - camera.x, SELF_STATE.y - camera.y, SELF_STATE.z - camera.z);
            HitRangeCircleRenderer.drawCircle(matrices, CONSUMERS, SELF_STATE);
        } finally { matrices.pop(); }
    }

    public static void queuePlayerCircle(PlayerEntityRenderState state) {
        if (!isRecording() || camera == null) return;
        PLAYER_MATRICES.push();
        try {
            PLAYER_MATRICES.translate(state.x - camera.x, state.y - camera.y, state.z - camera.z);
            HitRangeCircleRenderer.drawCircle(PLAYER_MATRICES, state, 0.0F);
        } finally { PLAYER_MATRICES.pop(); }
    }

    private static void forgetWriter() {
        lastLayer = null;
        lastWriter = null;
        lastLabelLayer = null;
        lastLabelWriter = null;
    }

    public static void flush() {
        forgetWriter();
        flush(Stage.SURFACES);
        flush(Stage.LINES);
        int depth = LABEL_DEPTH.bindForPass();
        try {

            flush(Stage.BACKDROPS);
            flush(Stage.LABEL_TEXT);
        } finally {
            LABEL_DEPTH.restore(depth);
            LABEL_DEPTH.beginFrame();
        }
        flush(Stage.GLYPHS);
    }

    private static void flush(Stage stage) {
        List<Batch> queue = ACTIVE.get(stage.ordinal());
        for (int i = 0; i < queue.size(); ++i) {
            Batch batch = queue.get(i);
            Key key = batch.activeKey;
            try (BuiltBuffer built = batch.end(key)) {
                if (built != null) drawBuffer(key, built);
            }
        }
        queue.clear();
    }

    private static void discardActive() {
        forgetWriter();
        for (int i = 0; i < ACTIVE.size(); i++) {
            List<Batch> queue = ACTIVE.get(i);
            try {
                for (int j = 0; j < queue.size(); j++) queue.get(j).discard();
            } finally { queue.clear(); }
        }
    }

    public static void drawBuffer(BuiltBuffer built, float width, boolean depth, Identifier texture) {
        drawBuffer(built, width, depth, texture, false, false);
    }

    public static void drawBuffer(BuiltBuffer built, float width, boolean depth, Identifier texture, boolean additive, boolean cull) {
        if (built == null) return;
        var parameters = built.getDrawParameters();
        Key key = new Key(parameters.mode(), parameters.format(), texture, Math.max(1, width), depth, null, additive, cull);
        if (drawing) drawBuffer(key, built);
        else try (ImmediateState ignored = new ImmediateState()) { drawBuffer(key, built); }
    }

    private static void drawBuffer(Key key, BuiltBuffer built) {
        if (key.texture == BACKDROP) { NametagBatchRenderer.submit(built, key.depth); return; }
        RenderSystem.enableBlend();
        if (key.additive) RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE); else RenderSystem.defaultBlendFunc();
        if (key.cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
        if (key.depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.lineWidth(key.width);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShaderFog(Fog.DUMMY);
        if (key.depth && !key.isLines() && key.format == VertexFormats.POSITION_COLOR) {
            RenderSystem.polygonOffset(-1, -1); RenderSystem.enablePolygonOffset();
        } else RenderSystem.disablePolygonOffset();
        Identifier texture = key.layer == null ? key.texture : texture(key.layer);
        if (texture != null) {
            RenderSystem.setShaderTexture(0, texture);
            RenderSystem.setShader(key.format == VertexFormats.POSITION_COLOR_TEXTURE_LIGHT
                    ? ShaderProgramKeys.RENDERTYPE_TEXT_SEE_THROUGH : ShaderProgramKeys.POSITION_TEX_COLOR);
        } else RenderSystem.setShader(key.format == VertexFormats.LINES ? ShaderProgramKeys.RENDERTYPE_LINES : ShaderProgramKeys.POSITION_COLOR);
        BufferRenderer.drawWithGlobalProgram(built);
    }

    /** Immediate helper calls have the same state isolation as the complete world pass. */
    private static final class ImmediateState implements AutoCloseable {
        private final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND), depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST),
                cull = GL11.glIsEnabled(GL11.GL_CULL_FACE), polygon = GL11.glIsEnabled(GL11.GL_POLYGON_OFFSET_FILL),
                depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        private final int sourceRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB), targetRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB),
                sourceAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA), targetAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA),
                texture = RenderSystem.getShaderTexture(0);
        private final float polygonFactor = GL11.glGetFloat(GL11.GL_POLYGON_OFFSET_FACTOR),
                polygonUnits = GL11.glGetFloat(GL11.GL_POLYGON_OFFSET_UNITS), width = RenderSystem.getShaderLineWidth();
        private final float[] color = RenderSystem.getShaderColor().clone();
        private final ShaderProgram shader = RenderSystem.getShader();
        private final Fog fog = RenderSystem.getShaderFog();
        @Override public void close() {
            RenderSystem.setShader(shader); RenderSystem.setShaderTexture(0, texture); RenderSystem.setShaderFog(fog);
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]); RenderSystem.lineWidth(width);
            RenderSystem.depthMask(depthMask); RenderSystem.polygonOffset(polygonFactor, polygonUnits);
            if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            if (polygon) RenderSystem.enablePolygonOffset(); else RenderSystem.disablePolygonOffset();
            RenderSystem.blendFuncSeparate(sourceRgb, targetRgb, sourceAlpha, targetAlpha);
            if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
        }
    }

    private static Identifier texture(RenderLayer layer) {
        RenderLayer.MultiPhaseParameters phases = ((vorga.phazeclient.mixins.OverlayLayerAccessor) layer).phaze$getPhases();
        return ((vorga.phazeclient.mixins.OverlayTextureAccessor) ((vorga.phazeclient.mixins.OverlayLayerParametersAccessor) (Object) phases)
                .phaze$getTexture()).phaze$getId().orElse(null);
    }

    public static void clear() {
        forgetWriter();
        recording = false;
        camera = null;
        tickCounter = null;
        Throwable failure = null;
        try {
            for (Batch batch : BATCHES.values()) {
                try {
                    try { batch.discard(); } finally { batch.allocator.close(); }
                } catch (RuntimeException | Error problem) {
                    if (failure == null) failure = problem; else failure.addSuppressed(problem);
                }
            }
        } finally {
            for (List<Batch> queue : ACTIVE) queue.clear();
            BATCHES.clear();
            try { LABEL_DEPTH.close(); }
            catch (RuntimeException | Error problem) {
                if (failure == null) failure = problem; else failure.addSuppressed(problem);
            }

        }
        if (failure instanceof Error error) throw error;
        if (failure instanceof RuntimeException exception) throw exception;
    }

    private record Key(VertexFormat.DrawMode mode, VertexFormat format, Identifier texture, float width, boolean depth,
                       RenderLayer layer, boolean additive, boolean cull) {
        Stage stage() {
            if (texture == BACKDROP) return Stage.BACKDROPS;
            if (texture == LABEL_PAGE) return Stage.LABEL_TEXT;
            if (layer != null) return Stage.GLYPHS;
            return isLines() ? Stage.LINES : Stage.SURFACES;
        }
        boolean isLines() {
            return mode == VertexFormat.DrawMode.LINES
                    || mode == VertexFormat.DrawMode.DEBUG_LINES || mode == VertexFormat.DrawMode.DEBUG_LINE_STRIP;
        }
    }

    private static final class Batch {
        final BufferAllocator allocator = new BufferAllocator(4096);
        Key activeKey;
        BufferBuilder builder;
        long lastUsed;
        BuiltBuffer end(Key key) {
            BufferBuilder started = builder;
            builder = null;
            BuiltBuffer built = started.endNullable();
            try {
                if (built != null && key.texture != BACKDROP && key.mode == VertexFormat.DrawMode.QUADS && key.format == VertexFormats.POSITION_COLOR) {
                    built.sortQuads(allocator, VertexSorter.BY_DISTANCE);
                }
                return built;
            } catch (RuntimeException | Error failure) {
                if (built != null) built.close();
                throw failure;
            }
        }
        void discard() {
            builder = null;
            try (var pending = allocator.getAllocated()) {} finally { allocator.clear(); }
        }
    }
}
