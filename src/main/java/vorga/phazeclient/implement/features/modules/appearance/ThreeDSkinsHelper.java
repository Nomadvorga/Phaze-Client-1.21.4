package vorga.phazeclient.implement.features.modules.appearance;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import vorga.phazeclient.mixins.ThreeDSkinsRenderLayerAccessor;
import vorga.phazeclient.mixins.ThreeDSkinsRenderLayerParametersAccessor;
import vorga.phazeclient.mixins.ThreeDSkinsTextureAccessor;

import java.util.IdentityHashMap;

public final class ThreeDSkinsHelper {
    private static final IdentityHashMap<ModelPart, Boolean> HIDDEN_PARTS = new IdentityHashMap<>();
    private static boolean active;
    private static boolean slim;
    private static boolean drawHat, drawJacket, drawLeftSleeve, drawRightSleeve, drawLeftPants, drawRightPants;
    private static PlayerEntityRenderState currentState;
    private static ThreeDSkinsVoxelizer.BakedSkinLayers currentBaked;
    private static Boolean skullContext;

    private ThreeDSkinsHelper() {}

    public static void preRender(PlayerEntityModel model, PlayerEntityRenderState state) {
        restoreVisibility();
        clearPlayerState();
        if (model == null || state == null || (state.invisible && state.invisibleToPlayer && !state.hasOutline)) return;

        ThreeDSkins module = ThreeDSkins.getInstance();
        if (module == null || !module.isEnabled()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        var localPlayer = client.player;
        boolean local = localPlayer != null && state.id == localPlayer.getId();
        if (!local && !module.showOthers.isValue()) return;

        double maxDistance = module.maxDistance.getValue();
        if (state.squaredDistanceToCamera > maxDistance * maxDistance) return;
        SkinTextures textures = state.skinTextures;
        Identifier skin = textures == null ? null : textures.texture();
        if (skin == null) return;
        ThreeDSkinsVoxelizer.BakedSkinLayers baked = ThreeDSkinsVoxelizer.get(skin);
        if (baked == null || !baked.hasAny()) return;

        currentState = state;
        currentBaked = baked;
        slim = textures.model() == SkinTextures.Model.SLIM;
        drawHat = state.hatVisible && module.hat3D.isValue() && model.hat.visible && !baked.hat.isEmpty();
        drawJacket = !state.spectator && state.jacketVisible && module.jacket3D.isValue()
                && model.jacket.visible && !baked.jacket.isEmpty();
        drawLeftSleeve = !state.spectator && state.leftSleeveVisible && module.sleeves3D.isValue()
                && model.leftSleeve.visible && sleeve(baked, false) != null && !sleeve(baked, false).isEmpty();
        drawRightSleeve = !state.spectator && state.rightSleeveVisible && module.sleeves3D.isValue()
                && model.rightSleeve.visible && sleeve(baked, true) != null && !sleeve(baked, true).isEmpty();
        drawLeftPants = !state.spectator && state.leftPantsLegVisible && module.pants3D.isValue()
                && model.leftPants.visible && !baked.leftPants.isEmpty();
        drawRightPants = !state.spectator && state.rightPantsLegVisible && module.pants3D.isValue()
                && model.rightPants.visible && !baked.rightPants.isEmpty();

        if (drawHat) hide(model.hat);
        if (drawJacket) hide(model.jacket);
        if (drawLeftSleeve) hide(model.leftSleeve);
        if (drawRightSleeve) hide(model.rightSleeve);
        if (drawLeftPants) hide(model.leftPants);
        if (drawRightPants) hide(model.rightPants);
        active = drawHat || drawJacket || drawLeftSleeve || drawRightSleeve || drawLeftPants || drawRightPants;
    }

    public static void postRender(PlayerEntityModel model, PlayerEntityRenderState state, MatrixStack matrices,
                                  VertexConsumerProvider consumers, int light, int overlay) {
        try {
            if (!active || currentState != state || currentBaked == null || model == null || matrices == null || consumers == null) return;
            SkinTextures textures = state.skinTextures;
            Identifier skin = textures == null ? null : textures.texture();
            if (skin == null) return;

            boolean ghost = state.invisible && !state.invisibleToPlayer;
            RenderLayer layer = ghost ? RenderLayer.getItemEntityTranslucentCull(skin)
                    : state.invisible ? (state.hasOutline ? RenderLayer.getOutline(skin) : null)
                    : RenderLayer.getEntityTranslucent(skin);
            if (layer == null) return;
            int color = ghost ? 0x26FFFFFF : 0xFFFFFFFF;
            VertexConsumer consumer = consumers.getBuffer(layer);

            renderPlayerParts(model, matrices, consumer, light, overlay, color);
        } finally {
            restoreVisibility();
            clearPlayerState();
        }
    }

    public static ThreeDSkinsMesh firstPersonMesh(Identifier skin, PlayerEntityModel model, ModelPart arm) {
        ThreeDSkins module = ThreeDSkins.getInstance();
        if (module == null || !module.isEnabled() || !module.sleeves3D.isValue() || skin == null) return null;
        ThreeDSkinsVoxelizer.BakedSkinLayers baked = ThreeDSkinsVoxelizer.get(skin);
        if (baked == null) return null;
        boolean thin = ((vorga.phazeclient.mixins.PlayerEntityModelArmsAccessor) (Object) model).phaze$hasThinArms();
        boolean right = arm == model.rightArm;
        ThreeDSkinsMesh mesh = right ? (thin ? baked.rightSleeveSlim : baked.rightSleeveWide)
                : (thin ? baked.leftSleeveSlim : baked.leftSleeveWide);
        return mesh == null || mesh.isEmpty() ? null : mesh;
    }

    public static void renderFirstPerson(MatrixStack matrices, VertexConsumerProvider consumers, int light,
                                         Identifier skin, PlayerEntityModel model, ModelPart arm, ThreeDSkinsMesh mesh) {
        boolean thin = ((vorga.phazeclient.mixins.PlayerEntityModelArmsAccessor) (Object) model).phaze$hasThinArms();
        matrices.push();
        try {
            arm.rotate(matrices);
            SkinLayerPose.apply(matrices, arm == model.rightArm ? SkinLayerPose.ARM_RIGHT : SkinLayerPose.ARM_LEFT,
                    thin, true);
            mesh.render(matrices.peek(), consumers.getBuffer(RenderLayer.getEntityTranslucent(skin)), light,
                    net.minecraft.client.render.OverlayTexture.DEFAULT_UV, -1);
        } finally {
            matrices.pop();
        }
    }

    public static Boolean setSkullContext(Boolean allowed) {
        Boolean previous = skullContext;
        skullContext = allowed;
        return previous;
    }

    public static Boolean currentSkullContext() {
        return skullContext;
    }

    public static ThreeDSkinsMesh headMesh(RenderLayer layer) {
        if (!Boolean.TRUE.equals(skullContext)) return null;
        ThreeDSkins module = ThreeDSkins.getInstance();
        if (module == null || !module.isEnabled() || !module.hat3D.isValue()) return null;
        Identifier texture = skullTexture(layer);
        if (texture == null) return null;
        ThreeDSkinsVoxelizer.BakedSkinLayers baked = ThreeDSkinsVoxelizer.get(texture);
        return baked == null || baked.hat.isEmpty() ? null : baked.hat;
    }

    private static Identifier skullTexture(RenderLayer layer) {
        try {
            Object phases = ((ThreeDSkinsRenderLayerAccessor) (Object) layer).phaze$getPhases();
            Object texturePhase = ((ThreeDSkinsRenderLayerParametersAccessor) phases).phaze$getTexture();
            if (!(texturePhase instanceof vorga.phazeclient.mixins.ThreeDSkinsTextureAccessor texture)) return null;
            return texture.phaze$getId().orElse(null);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static ThreeDSkinsMesh sleeve(ThreeDSkinsVoxelizer.BakedSkinLayers baked, boolean right) {
        return right ? (slim ? baked.rightSleeveSlim : baked.rightSleeveWide)
                : (slim ? baked.leftSleeveSlim : baked.leftSleeveWide);
    }

    private static void renderPart(MatrixStack matrices, ModelPart part, ThreeDSkinsMesh mesh, int kind,
                                   VertexConsumer consumer, int light, int overlay, int color, boolean thin) {
        if (mesh == null || mesh.isEmpty()) return;
        matrices.push();
        try {
            part.rotate(matrices);
            SkinLayerPose.apply(matrices, kind, thin, false);
            mesh.render(matrices.peek(), consumer, light, overlay, color);
        } finally {
            matrices.pop();
        }
    }

    private static void renderPlayerParts(PlayerEntityModel model, MatrixStack matrices, VertexConsumer consumer,
                                          int light, int overlay, int color) {
        if (drawHat) renderPart(matrices, model.head, currentBaked.hat, SkinLayerPose.HEAD,
                consumer, light, overlay, color, false);
        if (drawJacket) renderPart(matrices, model.body, currentBaked.jacket, SkinLayerPose.BODY,
                consumer, light, overlay, color, false);
        if (drawRightSleeve) renderPart(matrices, model.rightArm, sleeve(currentBaked, true), SkinLayerPose.ARM_RIGHT,
                consumer, light, overlay, color, slim);
        if (drawLeftSleeve) renderPart(matrices, model.leftArm, sleeve(currentBaked, false), SkinLayerPose.ARM_LEFT,
                consumer, light, overlay, color, slim);
        if (drawRightPants) renderPart(matrices, model.rightLeg, currentBaked.rightPants, SkinLayerPose.LEG,
                consumer, light, overlay, color, false);
        if (drawLeftPants) renderPart(matrices, model.leftLeg, currentBaked.leftPants, SkinLayerPose.LEG,
                consumer, light, overlay, color, false);
    }

    private static void hide(ModelPart part) {
        HIDDEN_PARTS.putIfAbsent(part, part.visible);
        part.visible = false;
    }

    private static void restoreVisibility() {
        HIDDEN_PARTS.forEach((part, visible) -> part.visible = visible);
        HIDDEN_PARTS.clear();
    }

    private static void clearPlayerState() {
        active = false;
        slim = false;
        currentState = null;
        currentBaked = null;
        drawHat = drawJacket = drawLeftSleeve = drawRightSleeve = drawLeftPants = drawRightPants = false;
    }
    /** Render the voxel skull overlay without exposing internal layer transforms to mixins. */
    public static void renderSkullLayer(MatrixStack matrices, ModelPart head, VertexConsumer consumer,
                                        int light, int overlay, ThreeDSkinsMesh mesh) {
        matrices.push();
        try {
            head.rotate(matrices);
            SkinLayerPose.apply(matrices, SkinLayerPose.SKULL, false, false);
            mesh.render(matrices.peek(), consumer, light, overlay, -1);
        } finally { matrices.pop(); }
    }

}
