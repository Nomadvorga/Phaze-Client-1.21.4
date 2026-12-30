package vorga.phazeclient.implement.menu.components.implement.other;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import vorga.phazeclient.api.system.animation.FrameRepaint;
import vorga.phazeclient.api.system.font.msdf.MsdfFonts;
import vorga.phazeclient.api.system.font.msdf.MsdfRenderer;
import vorga.phazeclient.api.system.shape.batched.BatchedRectangle;
import vorga.phazeclient.base.util.Lang;
import vorga.phazeclient.base.util.render.GuiMatrix;
import vorga.phazeclient.core.Main;
import vorga.phazeclient.implement.cosmetics.CosmeticPlayerPreviewInputs;
import vorga.phazeclient.implement.cosmetics.CosmeticPlayerPreviewRenderer;
import vorga.phazeclient.implement.cosmetics.CosmeticPreviewFrame;
import vorga.phazeclient.implement.cosmetics.CosmeticsRenderer;
import vorga.phazeclient.implement.cosmetics.CosmeticsState;
import vorga.phazeclient.implement.menu.MenuFrameCache;
import vorga.phazeclient.implement.menu.MenuStyle;
import vorga.phazeclient.implement.menu.MenuScreen;
import vorga.phazeclient.implement.menu.MenuUiSettings;
import vorga.phazeclient.implement.menu.components.implement.other.CosmeticLayout.Layout;
import vorga.phazeclient.implement.menu.components.implement.other.CosmeticLayout.Rect;

import static vorga.phazeclient.implement.menu.components.implement.other.CosmeticLayout.GAP;

/** Retains the native entity state and preview frame only for the current open page. */
final class CosmeticPlayerPreview {
    private record PreviewKey(CosmeticPlayerPreviewInputs.Content player, float pitch, boolean hidden, ItemStack heldItem) {}
    private final CosmeticPlayerPreviewInputs previewInputs = new CosmeticPlayerPreviewInputs();
    private CosmeticPreviewFrame previewFrame;
    private net.minecraft.client.render.entity.state.PlayerEntityRenderState cachedPreviewRenderState;

    void releasePlayerPreview() {
        previewInputs.clear();
        var frame = previewFrame;
        previewFrame = null;
        cachedPreviewRenderState = null;
        if (frame != null) {
            try {
                CosmeticPlayerPreviewRenderer.release(frame);
            } finally {
                frame.close();
            }
        }
    }

    void renderPreview(DrawContext context, Layout layout, CosmeticViewState ui, float alpha) {
        MenuFrameCache.island(context, live -> {
            if (!ui.open) return;
            if (CosmeticsRenderer.uploadPrewarmed(2) > 0) FrameRepaint.now();
            renderPlayerPreview(live, layout, ui, alpha);
        });
    }

    private void renderPlayerPreview(DrawContext context, Layout layout, CosmeticViewState ui, float alpha) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        Rect viewport = layout.playerViewport();
        if (player == null || (!CosmeticsState.NONE.equals(ui.previewSelection)
                && !CosmeticsState.getInstance().isAvailable(ui.previewSelection))) {
            String unavailable = CosmeticPainter.fitText(MsdfFonts.medium(), Lang.t(player == null
                    ? "cosmetics.enter_world" : "cosmetics.model_missing"), 4.8F, viewport.width() - GAP * 2.0F);
            MsdfRenderer.renderText(
                    MsdfFonts.medium(), unavailable, 4.8F, MenuStyle.withAlpha(MenuStyle.TEXT_MUTED, alpha),
                    GuiMatrix.mat4(context.getMatrices()),
                    MenuStyle.centerMsdfTextX(MsdfFonts.medium(), unavailable, 4.8F,
                            viewport.x(), viewport.width()),
                    MenuStyle.centerMsdfTextY(4.8F, viewport.y(), viewport.height()), 0.0F
            );
            return;
        }

        BatchedRectangle.flushIfBatching();
        Main.getInstance().getScissorManager().push(
                GuiMatrix.mat4(context.getMatrices()),
                viewport.x(), viewport.y(), viewport.width(), viewport.height()
        );
        try {
            renderPlayerPreviewEntity(context, player, viewport, viewport.centerX(), layout.previewBottom(),
                    layout.previewScale(), ui, alpha);
        } finally {
            BatchedRectangle.flushIfBatching();
            Main.getInstance().getScissorManager().pop();
        }
    }

    private void renderPlayerPreviewEntity(
            DrawContext context,
            ClientPlayerEntity player,
            Rect viewport,
            float centerX,
            float bottomY,
            float previewScale,
            CosmeticViewState ui,
            float alpha
    ) {
        if (previewFrame == null) previewFrame = new CosmeticPreviewFrame();
        long now = System.nanoTime();
        var playerKey = previewInputs.content(player, ui.previewSelection, ui.previewYaw, ui.hideEquippedCosmetics);
        var key = new PreviewKey(playerKey, ui.previewPitch, ui.hideEquippedCosmetics, ui.selectedPreviewItem);
        long phase = (long) (CosmeticsRenderer.previewAnimationSeconds() * 60.0);
        if (previewFrame.needsCapture(key, phase, now)) {
            cachedPreviewRenderState = captureEntityRenderState(player, cachedPreviewRenderState, ui);
            previewFrame.captured(key, phase, now);
        }
        ((vorga.phazeclient.implement.cosmetics.PreviewMarker) (Object) cachedPreviewRenderState).phaze$previewFrame(previewFrame);
        var placement = playerPreviewState(new org.joml.Matrix3x2f(), null, null, new Quaternionf(),
                viewport.x(), viewport.y(), viewport.width(), viewport.height(), centerX, bottomY, previewScale);
        if (placement == null) return;
        int x1 = placement.x1(), y1 = placement.y1(), x2 = placement.x2(), y2 = placement.y2();
        CosmeticPlayerPreviewRenderer.render(context, previewFrame, alpha, x1, y1, x2, y2,
                new RasterKey(previewScale, centerX, bottomY, MenuScreen.INSTANCE.getOverlayScaleFactor(),
                        MenuUiSettings.getInstance().getGuiScale()),
                () -> drawEntity(context, player, centerX, bottomY, previewScale, ui));
    }

    private record RasterKey(float scale, float centerX, float bottomY, double overlayScale, float guiScale) { }

    private void drawEntity(DrawContext context, ClientPlayerEntity player, float centerX, float bottomY,
                                   float previewScale, CosmeticViewState ui) {
        var dispatcher = MinecraftClient.getInstance().getEntityRenderDispatcher();
        var renderer = dispatcher.getRenderer(player);
        var rotation = new Quaternionf().rotateZ((float) Math.PI)
                .rotateX((float) Math.toRadians(ui.previewPitch)).rotateY((float) Math.toRadians(ui.previewYaw));
        var pivot = rotation.transform(new Vector3f(0, -.9F, 0));
        var matrices = context.getMatrices();
        var previousRotation = new Quaternionf(dispatcher.getRotation());
        boolean previousShadows = ((CosmeticPlayerPreviewRenderer.DispatcherState) dispatcher).phaze$previewRenderShadows();
        var captured = cachedPreviewRenderState;
        context.draw();
        matrices.push();
        try {
            // The native21 InventoryScreen transform, applied to our owned captured state.
            matrices.translate(centerX, bottomY - previewScale * .9F, 50.0F);
            matrices.scale(previewScale, previewScale, -previewScale);
            matrices.translate(pivot.x, pivot.y, pivot.z);
            matrices.multiply(rotation);
            net.minecraft.client.render.DiffuseLighting.method_34742();
            dispatcher.setRotation(new Quaternionf().rotateY((float) Math.PI));
            dispatcher.setRenderShadows(false);
            // Keep the full native dispatcher path (including fire/offset/debug effects),
            // but supply the page-owned state instead of its shared world capture.
            CosmeticPlayerPreviewRenderer.withEntityState(player, renderer, captured, () ->
                    CosmeticsRenderer.renderPreview(ui.previewSelection, 1, ui.previewYaw, ui.hideEquippedCosmetics, false,
                            ui.selectedPreviewItem, () -> context.draw(consumers -> dispatcher.render(player,
                                    0, 0, 0, 1, matrices, consumers,
                                    net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE))));
            context.draw();
        } finally {
            dispatcher.setRotation(previousRotation);
            dispatcher.setRenderShadows(previousShadows);
            matrices.pop();
            net.minecraft.client.render.DiffuseLighting.enableGuiDepthLighting();
        }
    }

    private static net.minecraft.client.render.entity.state.PlayerEntityRenderState captureEntityRenderState(
            ClientPlayerEntity player, net.minecraft.client.render.entity.state.PlayerEntityRenderState state,
            CosmeticViewState ui) {
        @SuppressWarnings("unchecked")
        var renderer = (net.minecraft.client.render.entity.EntityRenderer<? super ClientPlayerEntity,
                net.minecraft.client.render.entity.state.PlayerEntityRenderState>)
                MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(player);
        if (state == null) state = renderer.createRenderState();
        var captured = state;
        var previousPose = player.getPose();
        try {
            player.setPose(net.minecraft.entity.EntityPose.STANDING);
            CosmeticsRenderer.renderPreview(ui.previewSelection, 1, ui.previewYaw, ui.hideEquippedCosmetics, false,
                    ui.selectedPreviewItem, () -> renderer.updateRenderState(player, captured, 1.0F));
        } finally {
            player.setPose(previousPose);
        }
        var marker = (vorga.phazeclient.implement.cosmetics.PreviewMarker) (Object) captured;
        marker.phaze$previewSelection(ui.previewSelection);
        marker.phaze$hideEquipped(ui.hideEquippedCosmetics);
        marker.phaze$previewYaw(ui.previewYaw);
        marker.phaze$previewAlpha(1);
        return captured;
    }

    /** Immediate 1.21.4 view of the same screen-space model placement used by native PIP on newer clients. */
    record PreviewState(net.minecraft.client.render.entity.state.EntityRenderState renderState,
                        org.joml.Matrix3x2f pose, Vector3f translation, Quaternionf rotation,
                        int x1, int y1, int x2, int y2, float scale,
                        net.minecraft.client.gui.ScreenRect scissorArea) {
        net.minecraft.client.gui.ScreenRect bounds() { return scissorArea; }
    }

    static PreviewState playerPreviewState(org.joml.Matrix3x2fc matrix, net.minecraft.client.gui.ScreenRect parent,
            net.minecraft.client.render.entity.state.EntityRenderState state, Quaternionf rotation,
            float x, float y, float width, float height, float centerX, float bottomY, float previewScale) {
        var area = new net.minecraft.client.gui.ScreenRect(Math.round(x), Math.round(y), Math.round(width), Math.round(height))
                .transform(GuiMatrix.mat4(matrix));
        float scale = previewScale * (float) Math.hypot(matrix.m10(), matrix.m11());
        if (scale <= 0 || area.width() <= 0 || area.height() <= 0) return null;
        var clip = parent == null ? area : parent.intersection(area);
        if (clip == null) return null;
        var bottom = matrix.transformPosition(centerX, bottomY, new org.joml.Vector2f());
        var translation = new Vector3f((bottom.x() - area.getLeft() - area.width() * .5f) / scale,
                (bottom.y() - area.getTop() - area.height() * .5f) / scale, 0);
        return new PreviewState(state, new org.joml.Matrix3x2f(), translation, rotation,
                area.getLeft(), area.getTop(), area.getRight(), area.getBottom(), scale, clip);
    }
}
