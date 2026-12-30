package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vorga.phazeclient.implement.features.modules.hud.NametagHud;
import vorga.phazeclient.implement.features.modules.hud.ReachHud;
import vorga.phazeclient.implement.features.modules.overlay.HitColor;
import vorga.phazeclient.implement.features.modules.overlay.HitRange;
import vorga.phazeclient.implement.hitcolor.OverlayRendered;
import vorga.phazeclient.implement.hitcolor.OverlayReloadListener;
import vorga.phazeclient.implement.features.modules.appearance.ThreeDSkinsHelper;
import vorga.phazeclient.implement.hitrange.HitRangeCircleRenderer;
import vorga.phazeclient.implement.cosmetics.CosmeticsRenderer;
import vorga.phazeclient.implement.cosmetics.PreviewMarker;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<
        T extends LivingEntity,
        S extends LivingEntityRenderState,
        M extends EntityModel<? super S>
        > {

    @Shadow
    protected M model;

    @Shadow
    protected abstract float getAnimationCounter(S state);

    @ModifyExpressionValue(method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/LivingEntityRenderer;getMixColor(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;)I"),
            require = 1)
    private int phaze$reachTint(int color, S state) {
        if (!(state instanceof PlayerEntityRenderState player) || player.invisibleToPlayer
                || CosmeticsRenderer.isRenderingPreview()
                || (player instanceof PreviewMarker marker && marker.phaze$previewSelection() != null)) return color;
        return ReachHud.getInstance().playerTint(MinecraftClient.getInstance(), player.id, color);
    }

    @WrapOperation(
            method = {"render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V"},
            at = {@At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/entity/feature/FeatureRenderer;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/entity/state/EntityRenderState;FF)V"
            )},
            require = 1
    )
    private void phaze$renderFeatureWithHitColorOverlay(
            FeatureRenderer<?, ?> featureRenderer,
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            int light,
            EntityRenderState entityRenderState,
            float limbAngle,
            float limbDistance,
            Operation<Void> original
    ) {
        if (HitColor.getInstance().isEnabled() && featureRenderer instanceof OverlayRendered rendered) {
            @SuppressWarnings("unchecked")
            S livingEntityRenderState = (S) entityRenderState;
            int overlay = LivingEntityRenderer.getOverlay(livingEntityRenderState, this.getAnimationCounter(livingEntityRenderState));
            rendered.setOverlay(overlay);
            OverlayReloadListener.event();
            if (vorga.phazeclient.api.system.logging.FullLog.isEnabled()) {
                vorga.phazeclient.api.system.logging.FullLog.event("FEATURE_APPLIED",
                        "HitColor LivingEntityRendererMixin#phaze$renderFeatureWithHitColorOverlay RETURN_OK overlay="
                                + overlay + " renderer=" + featureRenderer.getClass().getName());
            }
        }

        original.call(featureRenderer, matrices, vertexConsumers, light, entityRenderState, limbAngle, limbDistance);
    }

    @Inject(
            method = "hasLabel(Lnet/minecraft/entity/LivingEntity;D)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private void phaze$forceOwnNametagVisibility(LivingEntity entity, double squaredDistanceToCamera, CallbackInfoReturnable<Boolean> cir) {
        NametagHud module = NametagHud.getInstance();
        if (!module.isEnabled()) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.options == null) {
            return;
        }

        boolean isSelf = entity == client.player || entity == client.getCameraEntity();
        if (!isSelf) {
            return;
        }

        if (module.hideInF1.isValue() && client.options.hudHidden) {
            cir.setReturnValue(false);
            return;
        }

        if (!module.thirdPersonNametag.isValue() && !client.options.getPerspective().isFirstPerson()) {
            cir.setReturnValue(false);
            return;
        }

        cir.setReturnValue(true);
    }

    @Inject(
            method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At("TAIL")
    , require = 1)
    private void phaze$drawHitRange(
            S state,
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            int light,
            CallbackInfo ci
    ) {
        HitRange config = HitRange.getInstance();
        if (!config.isEnabled()) {
            return;
        }

        if (!(state instanceof PlayerEntityRenderState playerState)) {
            return;
        }

        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null) {
            return;
        }

        if (player.getId() == playerState.id) {
            return;
        }

        if (!HitRangeCircleRenderer.isInRange(state.x, state.y, state.z,
                player.getX(), player.getY(), player.getZ(), config.maxDistance.getInt())) {
            return;
        }

        if (config.nearestOnly.isValue()) {
            if (config.getNearest() == null || config.getNearest().getId() != playerState.id) {
                return;
            }
        }

        if (playerState.deathTime > 0.0f || playerState.invisibleToPlayer || playerState.sleepingDirection != null) {
            return;
        }

        vorga.phazeclient.api.system.render.WorldOverlayRenderer.queuePlayerCircle(playerState);
    }

    @Inject(
            method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/util/math/MatrixStack;pop()V",
                    shift = At.Shift.BEFORE
            )
    )
    private void phaze$renderCosmeticInBodySpace(
            S state,
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            int light,
            CallbackInfo ci
    ) {
        if (state instanceof PlayerEntityRenderState playerState) {
            if (this.model instanceof PlayerEntityModel playerModel) {
                MatrixStack.Entry stableLightingEntry = matrices.peek();
                matrices.push();
                playerModel.body.rotate(matrices);
                CosmeticsRenderer.renderLocalPlayer(
                        matrices, vertexConsumers, playerState, light,
                        stableLightingEntry
                );
                matrices.pop();

                matrices.push();
                playerModel.head.rotate(matrices);
                CosmeticsRenderer.renderHeadCosmetic(
                        matrices, vertexConsumers, playerState, light,
                        stableLightingEntry
                );
                matrices.pop();

                CosmeticsRenderer.renderLimbCosmetics(matrices, vertexConsumers, playerState, playerModel, light);
            } else {
                CosmeticsRenderer.renderLocalPlayer(
                        matrices, vertexConsumers, playerState, light,
                        matrices.peek()
                );
            }
        }
    }

    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/model/EntityModel;setAngles(Lnet/minecraft/client/render/entity/state/EntityRenderState;)V", shift = At.Shift.AFTER), require = 1)
    private void phaze$applyThreeDSkins(
            S state,
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            int light,
            CallbackInfo ci
    ) {
        if (state instanceof PlayerEntityRenderState playerState && this.model instanceof PlayerEntityModel playerModel) {
            vorga.phazeclient.implement.features.modules.appearance.ThreeDSkinsHelper.preRender(playerModel, playerState);
        }
    }

    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;pop()V", shift = At.Shift.BEFORE), require = 1)
    private void phaze$restoreThreeDSkins(
            S state,
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            int light,
            CallbackInfo ci
    ) {
        if (this.model instanceof PlayerEntityModel playerModel) {
            if (state instanceof PlayerEntityRenderState playerState) {
                vorga.phazeclient.implement.features.modules.appearance.ThreeDSkinsHelper.postRender(
                        playerModel, playerState, matrices, vertexConsumers, light,
                        LivingEntityRenderer.getOverlay(playerState, this.getAnimationCounter((S) playerState)));
            }
        }
    }
}
