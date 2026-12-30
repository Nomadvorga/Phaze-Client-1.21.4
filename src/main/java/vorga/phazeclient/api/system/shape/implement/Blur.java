package vorga.phazeclient.api.system.shape.implement;

import vorga.phazeclient.base.util.render.GuiMatrix;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.*;
import net.minecraft.client.render.VertexFormat;
import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;
import vorga.phazeclient.api.system.hud.Render2DState;
import net.minecraft.client.render.BufferRenderer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.screen.ChatScreen;
import vorga.phazeclient.api.system.shape.implement.BlurFramebuffers.MenuBlurSlot;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import vorga.phazeclient.api.system.draw.DrawEngineImpl;
import vorga.phazeclient.api.system.shape.Shape;
import vorga.phazeclient.api.system.shape.ShapeProperties;
import vorga.phazeclient.base.util.color.ColorUtil;
import vorga.phazeclient.api.system.hud.BatchedHudBuffer;
import vorga.phazeclient.api.system.hud.HudBlurPlanner;
import vorga.phazeclient.api.system.hud.HudBlurResolveKey;
import vorga.phazeclient.api.system.hud.HudCapture;
import vorga.phazeclient.api.system.hud.MenuBlurCache;
import vorga.phazeclient.api.system.shape.batched.GuiBatch;
import vorga.phazeclient.implement.features.modules.client.Theme;


import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;


public class Blur implements Shape {
    public static final Blur INSTANCE = new Blur();
    private static final ShaderProgramKey MASK_SHADER_KEY = new ShaderProgramKey(net.minecraft.util.Identifier.of("phaze", "core/blur"), VertexFormats.POSITION_COLOR, Defines.EMPTY);
    private static final ShaderProgramKey DUAL_KAWASE_SHADER_KEY = new ShaderProgramKey(net.minecraft.util.Identifier.of("phaze", "core/blur_dual_kawase"), VertexFormats.POSITION, Defines.EMPTY);

    public static boolean hudImmediateDrawsSuppressed = false;
    private static final float HUD_GAUSSIAN_STRENGTH_MULTIPLIER = 2.5F;
    private static final float HUD_FINE_KAWASE_THRESHOLD = 8.0F;

    private final DrawEngineImpl drawEngine = new DrawEngineImpl();
    private final BlurFramebuffers targets = new BlurFramebuffers();
    private final MenuBlurCache<BlurRegion> menuBlurCache = new MenuBlurCache<>();

    private boolean hudBatchMode = false;
    private final NametagBlurState nametags = new NametagBlurState();
    private int labelDivisor = 2;
    private boolean hudInputValid = false;
    private boolean useLiveHudSource;
    private final HudBlurSchedule schedule = new HudBlurSchedule();
    private final HudKawasePasses hudPasses = new HudKawasePasses(targets);
    private Object lastObservedScreen = null;
    private final Vector3f scratchScale = new Vector3f();
    private final Vector4f scratchRound = new Vector4f();
    private static final Vector4f ZERO_ROUND = new Vector4f();

    public void beginCachedFrame() {
        releaseLiveHudSource();
        MinecraftClient client = MinecraftClient.getInstance();
        observeScreen(client == null ? null : client.currentScreen);
        hudInputValid = false;
        hudBatchMode = true;
        schedule.beginFrame();
    }

    private void observeScreen(Object screen) {
        if (screen == lastObservedScreen) return;
        // Only share region hints. Every transition still requires fresh world input and fresh resolves.
        boolean keepRegions = isWorldOrChat(lastObservedScreen) && isWorldOrChat(screen);
        lastObservedScreen = screen;
        BatchedHudBuffer.INSTANCE.invalidate();
        invalidatePixels();
        schedule.selectLayout(screen != null && screen.getClass() == ChatScreen.class, keepRegions);
    }

    private static boolean isWorldOrChat(Object screen) {
        return screen == null || screen.getClass() == ChatScreen.class;
    }

    private void invalidatePixels() {
        hudInputValid = false;
        useLiveHudSource = false;
        schedule.invalidatePixels();
        invalidateMenuBlurCache();
    }

    private void invalidateSnapshots() {
        invalidatePixels();
        schedule.clearGeometry();
    }

    public void captureBaseFrameForBlur(boolean allowReuse) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null || client.getFramebuffer() == null) {
            return;
        }

        ensureTargets(client);
        if (!hudInputValid) captureHudInput(client, allowReuse);
    }

    public void endCachedFrame() {
        releaseLiveHudSource();
        hudBatchMode = false;
        schedule.endFrame();
    }

    private void releaseLiveHudSource() {
        if (useLiveHudSource) useLiveHudSource = hudInputValid = false;
    }

    public void cleanup() {
        RenderSystem.assertOnRenderThread();
        Throwable failure = null;
        try { GuiBatch.flush(); } catch (RuntimeException | Error problem) { failure = problem; }
        var released = targets.detach();
        hudPasses.clear();
        hudBatchMode = false;
        nametags.reset();
        hudInputValid = useLiveHudSource = false;
        schedule.reset();
        invalidateMenuBlurCache();
        lastObservedScreen = null;
        failure = BlurFramebuffers.delete(released, failure);
        if (failure instanceof Error error) throw error;
        if (failure instanceof RuntimeException exception) throw exception;
    }

    @Override
    public void render(ShapeProperties shape) {
        render(shape, false, false, 0, 0, 0);
    }

    public void renderGaussian(ShapeProperties shape) {
        renderGaussian(shape, false);
    }

    public void renderGaussianOverlay(ShapeProperties shape) {
        renderGaussian(shape, true);
    }

    private void renderGaussian(ShapeProperties shape, boolean overlaySource) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null || client.getFramebuffer() == null) {
            return;
        }
        vorga.phazeclient.api.system.shape.batched.BatchedRectangle.flushIfBatching();
        observeScreen(client.currentScreen);
        if (!prepareFramebuffers(client, false, false)) {
            return;
        }
        Theme theme = Theme.getInstance();
        float blurRadius = Math.max(0.0F, shape.getQuality()) * theme.getHudBlurRadiusMultiplier();
        BlurRegion blurRegion = computeHudGaussianRegion(client, shape, blurRadius);
        long now = System.nanoTime();

        boolean useOverlay = overlaySource && menuBlurCache.hasOverlay() && targets.menuOverlayInput != null;
        if (!useOverlay && menuBlurCache.needsCapture(now)) {
            captureFramebufferInput(client, targets.menuInput);
            menuBlurCache.captured(now);
        }

        MenuBlurCache.Entry<BlurRegion> entry = menuBlurCache.select(blurRegion, useOverlay, blurRadius);
        MenuBlurSlot slot = targets.acquireMenuBlurSlot(entry);
        if (!entry.valid()) {
            slot.resolvedKey = null;
            Framebuffer source = useOverlay ? targets.menuOverlayInput : targets.menuInput;
            if (!applyDualKawaseBlur(source, blurRadius, blurRegion, slot.framebuffer)) return;
            entry.prepared(now);
        }
        float scale = (float) client.getWindow().getScaleFactor();
        float alpha = vorga.phazeclient.api.system.draw.PhazeAlpha.get();
        Matrix4f matrix4f = shape.getMatrix().peek().getPositionMatrix();
        Vector3f size = matrix4f.getScale(scratchScale).mul(scale);
        Vector4f round = scratchRound.set(shape.getRound()).mul(size.y);
        float softness = Math.max(0.001F, shape.getSoftness());
        float width = shape.getWidth() * size.x;
        float height = shape.getHeight() * size.y;
        float padX = Math.max(0.5F, softness * size.x * 0.5F);
        float padY = Math.max(0.5F, softness * size.y * 0.5F);
        float localPadX = padX / Math.max(0.001F, size.x);
        float localPadY = padY / Math.max(0.001F, size.y);
        int color = ColorUtil.multAlpha(shape.getColor().x, alpha);
        int blurMode = theme.getHudBlurMode();
        Integer compositeSource = slot.framebuffer.getColorAttachment();
        float compositeRadius = blurRadius;
        if (blurMode != 5) {
            Integer resolved = resolveMenuBlur(slot, shape, matrix4f, localPadX, localPadY,
                    width, height, blurRadius, blurMode);
            if (resolved != null) {
                compositeSource = resolved;
                compositeRadius = 0;
                blurMode = 0;
            }
        }

        drawComposite(
                gaussianQuad(shape, matrix4f, localPadX, localPadY, color),
                compositeSource,
                null,
                width, height,
                round,
                softness,
                compositeRadius,
                blurMode,
                noTint(),
                1.0F,
                false,
                padX,
                padY);
    }

    private BuiltBuffer gaussianQuad(ShapeProperties shape, Matrix4f matrix, float padX, float padY, int color) {
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        drawEngine.quad(matrix, buffer, shape.getX() - padX, shape.getY() - padY,
                shape.getWidth() + padX * 2.0F, shape.getHeight() + padY * 2.0F, color);
        return buffer.end();
    }

    private Integer resolveMenuBlur(MenuBlurSlot slot, ShapeProperties shape, Matrix4f matrix,
                                         float padX, float padY, float width, float height, float radius, int mode) {
        if (mode == 5) return null;
        var client = MinecraftClient.getInstance();
        Framebuffer main = client.getFramebuffer();
        int source = slot.framebuffer.getColorAttachment();
        int target = GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
        float guiWidth = client.getWindow().getScaledWidth(), guiHeight = client.getWindow().getScaledHeight();
        float x=shape.getX()-padX, y=shape.getY()-padY, w=shape.getWidth()+padX*2, h=shape.getHeight()+padY*2;
        if (slot.resolvedKey != null && slot.resolvedKey.matches(source, target, slot.entry.sourceRevision(), slot.entry.lastRefreshNs(),
                radius,mode,x,y,w,h,main.textureWidth,main.textureHeight,guiWidth,guiHeight,matrix)) return slot.resolved.getColorAttachment();
        slot.ensureResolve();
        slot.resolvedKey = null;
        try (Render2DState ignored = Render2DState.capture()) {
            slot.resolved.beginWrite(true);
            RenderSystem.disableScissor();
            drawComposite(gaussianQuad(shape,matrix,padX,padY,0xFFFFFFFF),source,null,width,height,ZERO_ROUND,1,radius,mode,noTint(),1,true,0,0);
        }
        slot.resolvedKey = new HudBlurResolveKey(source,target,slot.entry.sourceRevision(),slot.entry.lastRefreshNs(),radius,mode,x,y,w,h,
                main.textureWidth,main.textureHeight,guiWidth,guiHeight,matrix);
        return slot.resolved.getColorAttachment();
    }

    public void renderCached(ShapeProperties shape) {
        if (hudImmediateDrawsSuppressed) {
            return;
        }
        render(shape, true, false, 0, 0, 0);
    }

    /** Returns true when the queued blur also owns the fill and border. Otherwise the caller draws both. */
    public boolean renderCachedPanel(ShapeProperties shape, int fillColor, int borderColor, float borderThickness) {
        return !hudImmediateDrawsSuppressed && render(shape, true, true, fillColor, borderColor, borderThickness);
    }

    /** Called at late world submission, when all opaque player models are in the main target. */
    public Integer nametagInput(MinecraftClient client) {
        ensureTargets(client);
        Framebuffer target;
        try (Render2DState ignored = Render2DState.capture()) {
            target = targets.labelSource(labelDivisor);
        }
        int width = target.textureWidth, height = target.textureHeight;
        if (!nametags.prepared(width, height)) {
            long now = System.nanoTime();
            if (nametags.needsCapture(width, height, now)) {
                // Read the finished scene directly. No full-size copy and no read/write feedback.
                Framebuffer source = client.getFramebuffer();
                if (labelDivisor == 4) {
                    runDualKawasePass(source, targets.halfA, 0.75F, true, null);
                    source = targets.halfA;
                }
                runDualKawasePass(source, target, 0.75F, true, null);
                nametags.captured(width, height, now);
            }
        }
        return target.getColorAttachment();
    }

    public float labelKernelStep(float radiusPixels) {
        return Math.min(1.15F, radiusPixels / (3.111111F * labelDivisor));
    }

    public void beginWorldSpaceFrame(float radius) {
        MinecraftClient client = radius > 0 ? MinecraftClient.getInstance() : null;
        int divisor = radius > 14 ? 4 : 2;
        if (labelDivisor != divisor) nametags.invalidateCapture();
        labelDivisor = divisor;
        nametags.begin(client == null ? null : client.player);
    }

    public void renderCachedBatch(List<ShapeProperties> shapes) {
        if (hudImmediateDrawsSuppressed || shapes == null || shapes.isEmpty()) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null || client.getFramebuffer() == null) {
            return;
        }
        vorga.phazeclient.api.system.shape.batched.BatchedRectangle.flushIfBatching();
        if (!prepareFramebuffers(client, true, true)) {
            return;
        }

        PreparedBlurState batchState = resolvePreparedBatchBlurState(client, shapes);
        for (ShapeProperties shape : shapes) {
            if (shape == null) continue;
            if (batchState != null && computeHudGaussianRegion(client, shape, 0.0F) == null) continue;
            renderPreparedShape(client, shape, true, batchState, false, 0, 0, 0);
        }
    }

    private boolean render(ShapeProperties shape, boolean cacheFrame, boolean panel,
                           int fillColor, int borderColor, float borderThickness) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null || client.getFramebuffer() == null) {
            return false;
        }

        vorga.phazeclient.api.system.shape.batched.BatchedRectangle.flushIfBatching();

        if (!prepareFramebuffers(client, cacheFrame, true)) {
            return false;
        }

        return renderPreparedShape(client, shape, cacheFrame, null, panel, fillColor, borderColor, borderThickness);
    }

    private boolean renderPreparedShape(MinecraftClient client, ShapeProperties shape, boolean useHudCache,
                                        PreparedBlurState batchState, boolean panel,
                                        int fillColor, int borderColor, float borderThickness) {
        PreparedBlurState preparedState = batchState != null ? batchState : resolvePreparedBlurState(client, shape, useHudCache);
        if (preparedState == null) return false;

        float scale = (float) client.getWindow().getScaleFactor();
        float alpha = vorga.phazeclient.api.system.draw.PhazeAlpha.get();
        Vector3f size = shape.getMatrix().peek().getPositionMatrix().getScale(scratchScale).mul(scale);
        Vector4f round = scratchRound.set(shape.getRound()).mul(size.y);
        float softness = Math.max(0.001F, shape.getSoftness());
        float width = shape.getWidth() * size.x;
        float height = shape.getHeight() * size.y;
        float padX = Math.max(0.5F, softness * size.x * 0.5F);
        float padY = Math.max(0.5F, softness * size.y * 0.5F);
        float localPadX = padX / Math.max(0.001F, size.x);
        float localPadY = padY / Math.max(0.001F, size.y);
        int color = ColorUtil.multAlpha(shape.getColor().x, alpha);

        Matrix4f matrix4f = shape.getMatrix().peek().getPositionMatrix();
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        drawEngine.quad(
                matrix4f,
                buffer,
                shape.getX() - localPadX,
                shape.getY() - localPadY,
                shape.getWidth() + localPadX * 2.0F,
                shape.getHeight() + localPadY * 2.0F,
                color
        );

        drawComposite(
                buffer.end(),
                preparedState.sourceTexture(),
                null,
                width, height,
                round,
                softness,
                preparedState.blurRadius(),
                preparedState.blurMode(),
                noTint(),
                1.0F,
                false,
                padX,
                padY, panel, fillColor, borderColor, borderThickness * size.y);
        return panel;
    }

    private PreparedBlurState resolvePreparedBlurState(MinecraftClient client, ShapeProperties shape, boolean useHudCache) {
        BlurRegion visible = computeHudGaussianRegion(client, shape, 0.0F);
        if (visible == null) return null;
        Theme theme = Theme.getInstance();
        int mode = theme.getHudBlurMode();
        float radius = Math.max(0.0F, shape.getQuality()) * theme.getHudBlurRadiusMultiplier();
        if (useHudCache && mode == 2 && radius > 0 && hudInputValid) {
            PreparedBlurState prepared = resolveHudFilter(radius, visible);
            if (prepared != null) return prepared;
        }
        Framebuffer source = useHudCache ? hudSource() : targets.immediateInput;
        return source == null ? null : new PreparedBlurState(source.getColorAttachment(), mode, radius);
    }

    private PreparedBlurState resolveHudFilter(float radius, BlurRegion visible) {
        // The pass plan already expands each source footprint for every tap, including bilinear reads.
        float requested = radius * HUD_GAUSSIAN_STRENGTH_MULTIPLIER;
        float strength = schedule.request(requested, visible);
        if (strength <= HUD_FINE_KAWASE_THRESHOLD) {
            return new PreparedBlurState(hudSource().getColorAttachment(), 4, strength);
        }
        prepareHudBlurGroups();
        Framebuffer prepared = applyOptimizedHudKawaseBlur(strength, visible);
        if (prepared == null) return null;
        return new PreparedBlurState(prepared.getColorAttachment(), strength < 12.0F ? 5 : 0,
                strength < 12.0F ? strength : 0.0F);
    }

    private PreparedBlurState resolvePreparedBatchBlurState(MinecraftClient client, List<ShapeProperties> shapes) {
        if (client == null || shapes == null || shapes.isEmpty() || !hudInputValid) {
            return null;
        }
        Theme theme = Theme.getInstance();
        if (theme == null || theme.getHudBlurMode() != 2) {
            return null;
        }

        float sharedRadius = -1.0f;
        BlurRegion union = null;
        long regionArea = 0L;
        for (ShapeProperties shape : shapes) {
            if (shape == null) continue;
            float radius = Math.max(0.0F, shape.getQuality()) * theme.getHudBlurRadiusMultiplier();
            if (radius <= 0.0f) return null;
            if (sharedRadius < 0.0f) {
                sharedRadius = radius;
            } else if (sharedRadius != radius) {
                return null;
            }
            BlurRegion region = computeHudGaussianRegion(client, shape, 0.0F);
            if (region != null) {
                union = union == null ? region : union.union(region);
                regionArea += (long) region.width * region.height;
            }
        }
        if (sharedRadius <= 0.0f || union == null) {
            return null;
        }
        if ((long) union.width * union.height > regionArea) return null;

        return resolveHudFilter(sharedRadius, union);
    }

    private boolean prepareFramebuffers(MinecraftClient client, boolean cacheFrame, boolean refreshNonCachedInput) {
        ensureTargets(client);
        if (cacheFrame) {
            if (useLiveHudSource) releaseLiveHudSource();
            if (!hudInputValid) captureHudInput(client, false);
        } else if (refreshNonCachedInput) {
            captureFramebufferInput(client, targets.immediateInput);
        }
        return true;
    }

    private void ensureTargets(MinecraftClient client) {
        int framebufferWidth = Math.max(1, client.getWindow().getFramebufferWidth());
        int framebufferHeight = Math.max(1, client.getWindow().getFramebufferHeight());
        boolean resized = targets.needsResize(framebufferWidth, framebufferHeight);
        if (resized) {
            if (targets.input != null) {
                vorga.phazeclient.api.system.shape.batched.GuiBatch.flush();
                hudPasses.clear();
            }
            // Revoke all previous captures even when a driver fails halfway through resizing.
            invalidateSnapshots();
            nametags.invalidateCapture();
            try (Render2DState ignored = Render2DState.capture()) {
                targets.resize(framebufferWidth, framebufferHeight);
            }
        }

    }

    public void captureMenuOverlayFrame() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null || client.getFramebuffer() == null) {
            return;
        }

        vorga.phazeclient.api.system.shape.batched.BatchedRectangle.flushIfBatching();
        observeScreen(client.currentScreen);
        if (!prepareFramebuffers(client, false, false)) {
            return;
        }

        captureFramebufferInput(client, targets.overlay());
        menuBlurCache.capturedOverlay();
    }

    private void captureHudInput(MinecraftClient client, boolean allowReuse) {
        GuiBatch.flush();
        hudInputValid = false;
        useLiveHudSource = false;
        captureFramebufferInput(client, targets.input);
        hudInputValid = true;
        if (allowReuse && isWorldOrChat(client.currentScreen) && client.world != null) {
            var camera = client.gameRenderer.getCamera();
            var pos = camera.getPos();
            schedule.captureLive(System.nanoTime(), camera.getYaw(), camera.getPitch(), pos.x, pos.y, pos.z);
        } else schedule.captureFresh();
    }

    private Framebuffer hudSource() { return targets.input; }

    private void captureFramebufferInput(MinecraftClient client, Framebuffer target) {
        Framebuffer source = vorga.phazeclient.api.system.hud.HudBuffer.getRealMainFramebuffer();
        if (source == null) source = client.getFramebuffer();
        if (source != null) blitFramebuffer(source, target, GL11C.GL_NEAREST, null);
    }

    private static void blitFramebuffer(Framebuffer source, Framebuffer target, int filter, BlurRegion clip) {
        try (Render2DState ignored = Render2DState.capture()) {
            RenderSystem.disableScissor();
            GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, source.fbo);
            GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, target.fbo);
            if (clip != null) RenderSystem.enableScissor(clip.x,clip.y,clip.width,clip.height);
            GL30C.glBlitFramebuffer(0,0,source.textureWidth,source.textureHeight,0,0,target.textureWidth,target.textureHeight,GL11C.GL_COLOR_BUFFER_BIT,filter);
        }
    }

    private boolean applyDualKawaseBlur(
            Framebuffer sourceInput,
            float blurRadius,
            BlurRegion region,
            Framebuffer output
    ) {
        if (sourceInput == null || output == null || targets.halfA == null || targets.halfB == null || targets.quarterA == null || targets.quarterB == null) {
            return false;
        }

        float quantizedRadius = MathHelper.clamp(blurRadius, 0.0f, 24.0f);

        float normalized = MathHelper.clamp(quantizedRadius / 8.0f, 0.0f, 1.0f);
        float downOffset1 = quantizedRadius * 0.08f;
        float downOffset2 = quantizedRadius * 0.10f;
        runDualKawasePass(sourceInput, targets.halfA, downOffset1, true, region);
        runDualKawasePass(targets.halfA, targets.quarterA, downOffset2, true, region);

        int passes = 2;
        Framebuffer src = targets.quarterA;
        Framebuffer dst = targets.quarterB;
        for (int i = 0; i < passes; i++) {
            float offset = quantizedRadius * (0.18f + i * (0.02f + normalized * 0.015f));
            runDualKawasePass(src, dst, offset, true, region);
            Framebuffer tmp = src;
            src = dst;
            dst = tmp;
        }

        float upOffset1 = quantizedRadius * 0.09f;
        runDualKawasePass(src, targets.halfB, upOffset1, false, region);
        blitColorRegion(targets.halfB, output, region, GL11C.GL_LINEAR);

        return true;
    }

    private void blitColorRegion(Framebuffer source, Framebuffer target, BlurRegion region, int filter) {

        BlurRegion targetRegion = scaleBlurRegion(region, target.textureWidth, target.textureHeight);
        blitFramebuffer(source, target, filter, targetRegion);
    }

    private BlurRegion scaleBlurRegion(BlurRegion region, int targetWidth, int targetHeight) {
        if (region == null || targets.input == null) {
            return new BlurRegion(0, 0, targetWidth, targetHeight);
        }

        float scaleX = targetWidth / (float) targets.input.textureWidth;
        float scaleY = targetHeight / (float) targets.input.textureHeight;
        int left = MathHelper.clamp(MathHelper.floor(region.x * scaleX) - 2, 0, targetWidth);
        int bottom = MathHelper.clamp(MathHelper.floor(region.y * scaleY) - 2, 0, targetHeight);
        int right = MathHelper.clamp(MathHelper.ceil((region.x + region.width) * scaleX) + 2, 0, targetWidth);
        int top = MathHelper.clamp(MathHelper.ceil((region.y + region.height) * scaleY) + 2, 0, targetHeight);
        return new BlurRegion(left, bottom, Math.max(1, right - left), Math.max(1, top - bottom));
    }

    private Framebuffer applyOptimizedHudKawaseBlur(float blurRadius, BlurRegion region) {
        if (targets.hudHalfInput == null || targets.quarterA == null || targets.quarterB == null || region == null) {
            return null;
        }
        float radius = MathHelper.clamp(blurRadius, 0.0f, 24.0f);
        int ready = schedule.find(radius, region);
        if (ready >= 0) return targets.acquireHudBlurSlot(ready);
        var rect = new HudBlurPlanner.Rect(region.x, region.y, region.width, region.height);
        BlurRegion write = HudBlurSchedule.writeRegion(rect, targets.input.textureWidth, targets.input.textureHeight,
                targets.hudHalfInput.textureWidth, targets.hudHalfInput.textureHeight);
        int index = schedule.select(write);
        Framebuffer target = targets.acquireHudBlurSlot(index);
        if (schedule.discardOverlaps(index, write, 1)) GuiBatch.flush();
        hudPasses.run(hudSource(), target, radius, List.of(rect));
        schedule.publish(index, radius, region, write);
        return target;
    }

    private void prepareHudBlurGroups() {
        if (targets.hudHalfInput == null || targets.input == null) return;
        var groups = schedule.groups(targets.input.textureWidth, targets.input.textureHeight,
                targets.hudHalfInput.textureWidth, targets.hudHalfInput.textureHeight);
        for (int i = 0; i < groups.size(); i++) {
            var group = groups.get(i);
            if (schedule.retained(group)) continue;
            int index = schedule.select(group.union());
            Framebuffer target = targets.acquireHudBlurSlot(index);
            if (schedule.discardOverlaps(index, group.union(), group.regions().size())) GuiBatch.flush();
            hudPasses.run(hudSource(), target, group.plan().radius(), group.plan().regions());
            schedule.publish(index, group);
        }
    }

    public void invalidateHudKawaseCachePublic() {
        schedule.invalidatePixels();
    }

    private void invalidateMenuBlurCache() {
        menuBlurCache.invalidate();
        targets.invalidateMenuResolves();
    }

    private void runDualKawasePass(Framebuffer source, Framebuffer target, float offset, boolean downsample, BlurRegion region) {
        BlurRegion clip=scaleBlurRegion(region,target.textureWidth,target.textureHeight);
        hudPasses.draw(source,target,offset,downsample,List.of(new HudBlurPlanner.Rect(clip.x,clip.y,clip.width,clip.height)));
    }





    private void drawComposite(BuiltBuffer built, Integer blurred, Integer previous, float sizeX, float sizeY, Vector4f radius,
                               float smoothness,float blurRadius,int blurMode,Vector4f tintColor,float frameMix,boolean rectMask,float padX,float padY) {
        drawComposite(built,blurred,previous,sizeX,sizeY,radius,smoothness,blurRadius,blurMode,tintColor,frameMix,rectMask,padX,padY,false,0,0,0);
    }
    private void drawComposite(BuiltBuffer built, Integer blurred, Integer previous, float sizeX, float sizeY, Vector4f radius,
                               float smoothness,float blurRadius,int blurMode,Vector4f tintColor,float frameMix,boolean rectMask,float padX,float padY,boolean panel,int fillColor,int borderColor,float borderThickness) {
        if (built == null) return;
        boolean submitted=false;
        try (Render2DState ignored=Render2DState.capture()) {
            int secondary = blurMode == 5 ? hudSource().getColorAttachment() : previous == null ? blurred : previous;
            RenderSystem.enableBlend();
            HudCapture.guiBlendFunc();
            RenderSystem.disableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.setShaderColor(1,1,1,1);
            RenderSystem.setShaderTexture(0,blurred);
            RenderSystem.setShaderTexture(1,secondary);
            ShaderProgram shader=RenderSystem.setShader(MASK_SHADER_KEY);
            if(shader==null) throw new IllegalStateException("Missing blur shader");
            shader.getUniformOrDefault("Size").set(sizeX,sizeY);
            shader.getUniformOrDefault("Radius").set(radius);
            shader.getUniformOrDefault("RectMask").set(rectMask?1:0);
            shader.getUniformOrDefault("Smoothness").set(smoothness);
            shader.getUniformOrDefault("BlurRadius").set(blurRadius);
            shader.getUniformOrDefault("BlurMode").set(blurMode);
            shader.getUniformOrDefault("TintColor").set(tintColor);
            shader.getUniformOrDefault("FrameMix").set(previous==null?1:frameMix);
            shader.getUniformOrDefault("BlurScreenSize").set((float)targets.input.textureWidth,(float)targets.input.textureHeight);
            shader.getUniformOrDefault("MaskPadding").set(padX,padY);
            shader.getUniformOrDefault("CompositePanel").set(panel?1:0);
            int fill=vorga.phazeclient.api.system.draw.PhazeAlpha.tint(fillColor),border=vorga.phazeclient.api.system.draw.PhazeAlpha.tint(borderColor);
            shader.getUniformOrDefault("PanelFill").set(((fill>>>16)&255)/255F,((fill>>>8)&255)/255F,(fill&255)/255F,(fill>>>24)/255F);
            shader.getUniformOrDefault("PanelBorder").set(((border>>>16)&255)/255F,((border>>>8)&255)/255F,(border&255)/255F,(border>>>24)/255F);
            shader.getUniformOrDefault("BorderThickness").set(borderThickness);

            try (var filtering = hudPasses.sampleLinear(blurred, secondary)) {
                submitted=true;
                BufferRenderer.drawWithGlobalProgram(built);
            }
        } finally { if(!submitted) built.close(); }
    }




    public float getPlayerSpeed(MinecraftClient client) {
        if (client == null || client.player == null) {
            return 0.0f;
        }
        if (nametags.speedPrepared()) return nametags.speed();
        var pos = client.player.getPos();
        return nametags.sample(pos.x, pos.y, pos.z, System.nanoTime());
    }

    private BlurRegion computeHudGaussianRegion(MinecraftClient client, ShapeProperties shape, float blurRadius) {
        if (client == null || client.getWindow() == null || shape == null || shape.getMatrix() == null) {
            return null;
        }

        float scale = (float) client.getWindow().getScaleFactor();
        var matrix = shape.getMatrix().peek().getPositionMatrix();
        float softness = Math.max(0.001F, shape.getSoftness());
        float cx = shape.getX() + shape.getWidth() * 0.5F;
        float cy = shape.getY() + shape.getHeight() * 0.5F;
        float x = (matrix.m00() * cx + matrix.m10() * cy + matrix.m30()) * scale;
        float y = (matrix.m01() * cx + matrix.m11() * cy + matrix.m31()) * scale;
        float w = (shape.getWidth() + softness) * scale * 0.5F;
        float h = (shape.getHeight() + softness) * scale * 0.5F;
        float extentX = Math.abs(matrix.m00()) * w + Math.abs(matrix.m10()) * h;
        float extentY = Math.abs(matrix.m01()) * w + Math.abs(matrix.m11()) * h;
        int margin = Math.max(2, MathHelper.ceil(blurRadius) + 2);

        int framebufferWidth = Math.max(1, client.getWindow().getFramebufferWidth());
        int framebufferHeight = Math.max(1, client.getWindow().getFramebufferHeight());
        int left = MathHelper.clamp(MathHelper.floor(x - extentX) - margin, 0, framebufferWidth);
        int top = MathHelper.clamp(MathHelper.floor(y - extentY) - margin, 0, framebufferHeight);
        int right = MathHelper.clamp(MathHelper.ceil(x + extentX) + margin, 0, framebufferWidth);
        int bottom = MathHelper.clamp(MathHelper.ceil(y + extentY) + margin, 0, framebufferHeight);

        if (right <= left || bottom <= top) {
            return null;
        }

        return new BlurRegion(left, framebufferHeight - bottom, right - left, bottom - top);
    }

    record BlurRegion(int x, int y, int width, int height) {
        BlurRegion union(BlurRegion other) {
            int left = Math.min(x, other.x), bottom = Math.min(y, other.y);
            int right = Math.max(x + width, other.x + other.width), top = Math.max(y + height, other.y + other.height);
            return new BlurRegion(left, bottom, right - left, top - bottom);
        }
        boolean contains(BlurRegion other) {
            return other.x >= x && other.y >= y
                    && other.x + other.width <= x + width && other.y + other.height <= y + height;
        }
        boolean intersects(BlurRegion other) {
            return x < other.x + other.width && other.x < x + width
                    && y < other.y + other.height && other.y < y + height;
        }
    }

    private record PreparedBlurState(Integer sourceTexture, int blurMode, float blurRadius) {}

    private final Vector4f scratchTint = new Vector4f();

    private Vector4f noTint() {
        return scratchTint.set(0.0F, 0.0F, 0.0F, 0.0F);
    }

}
