package vorga.phazeclient.mixins;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.implement.cosmetics.CosmeticsRenderer;
import vorga.phazeclient.implement.cosmetics.CosmeticsState;
import vorga.phazeclient.implement.features.modules.appearance.WaveCapes;
import vorga.phazeclient.implement.features.modules.appearance.WavyCapeRenderer;

@Mixin(CapeFeatureRenderer.class)
public abstract class CapeFeatureRendererMixin
        extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    @Shadow
    @Final
    private BipedEntityModel<PlayerEntityRenderState> model;

    private CapeFeatureRendererMixin(
            FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context
    ) {
        super(context);
    }

    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/entity/state/PlayerEntityRenderState;FF)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void phaze$renderCape(
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            int light,
            PlayerEntityRenderState state,
            float limbAngle,
            float limbDistance,
            CallbackInfo ci
    ) {
        if (state.invisible || !state.capeVisible) return;

        WaveCapes waveCapes = WaveCapes.getInstance();
        boolean wavy = waveCapes != null && waveCapes.isEnabled();

        String selection = CosmeticsRenderer.capeSelectionFor(state);
        if (CosmeticsState.isCape(selection)) {
            ci.cancel();
            Identifier texture = CosmeticsRenderer.capeTexture(selection);
            if (texture == null) return;

            if (wavy) {
                matrices.push();
                getContextModel().body.rotate(matrices);
                WavyCapeRenderer.renderWavyCape(matrices, vertexConsumers, texture, light, state);
                matrices.pop();
            } else {
                matrices.push();
                VertexConsumer vertices = vertexConsumers.getBuffer(RenderLayer.getEntitySolid(texture));
                getContextModel().copyTransforms(model);
                model.setAngles(state);
                model.render(matrices, vertices, light, OverlayTexture.DEFAULT_UV);
                matrices.pop();
            }
            return;
        }

        if (wavy) {
            SkinTextures skinTextures = state.skinTextures;
            if (skinTextures != null && skinTextures.capeTexture() != null) {
                ci.cancel();
                matrices.push();
                getContextModel().body.rotate(matrices);
                WavyCapeRenderer.renderWavyCape(matrices, vertexConsumers, skinTextures.capeTexture(), light, state);
                matrices.pop();
            }
        }
    }
}
