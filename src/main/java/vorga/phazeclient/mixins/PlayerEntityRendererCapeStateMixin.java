package vorga.phazeclient.mixins;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.implement.cosmetics.CosmeticsRenderer;
import vorga.phazeclient.implement.cosmetics.CosmeticsState;
import vorga.phazeclient.implement.features.modules.graphics.OldAnimations;

@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererCapeStateMixin {
    @Inject(
            method = "renderArm(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/util/Identifier;Lnet/minecraft/client/model/ModelPart;Z)V",
            at = @At("TAIL")
    )
    private void phaze$renderArmCosmetics(net.minecraft.client.util.math.MatrixStack matrices,
                                          net.minecraft.client.render.VertexConsumerProvider consumers,
                                          int light, Identifier skin, net.minecraft.client.model.ModelPart arm,
                                          boolean sleeveVisible, CallbackInfo ci) {
        var model = ((PlayerEntityRenderer) (Object) this).getModel();
        CosmeticsRenderer.renderFirstPersonArm(matrices, consumers, light, arm, arm == model.rightArm);
    }

    @Inject(
            method = "updateRenderState(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
            at = @At("RETURN")
    )
    private void phaze$installCapeState(
            AbstractClientPlayerEntity player,
            PlayerEntityRenderState state,
            float tickDelta,
            CallbackInfo ci
    ) {
        String selection = CosmeticsRenderer.capeSelectionFor(player);
        if (!state.capeVisible
                || !CosmeticsState.isCape(selection)
                || state.skinTextures == null) return;
        Identifier texture = CosmeticsRenderer.capeTexture(selection);
        if (texture == null) return;

        SkinTextures original = state.skinTextures;
        state.skinTextures = new SkinTextures(
                original.texture(),
                original.textureUrl(),
                texture,
                original.elytraTexture(),
                original.model(),
                original.secure()
        );
    }

    @Inject(
            method = "updateRenderState(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
            at = @At("RETURN")
    , require = 1)
    private void phaze$applyOldAnimationsThirdPerson(
            AbstractClientPlayerEntity player,
            PlayerEntityRenderState state,
            float tickDelta,
            CallbackInfo ci
    ) {
        if (CosmeticsRenderer.applyPreviewRenderState(player, state)) return;
        if (vorga.phazeclient.implement.features.modules.graphics.OldAnimations.isSwordBlockingActive(player)) {
            if (state.mainArm == net.minecraft.util.Arm.RIGHT) {
                state.rightArmPose = net.minecraft.client.render.entity.model.BipedEntityModel.ArmPose.BLOCK;
                if (state.leftArmPose == net.minecraft.client.render.entity.model.BipedEntityModel.ArmPose.BLOCK) {
                    state.leftArmPose = net.minecraft.client.render.entity.model.BipedEntityModel.ArmPose.ITEM;
                }
            } else {
                state.leftArmPose = net.minecraft.client.render.entity.model.BipedEntityModel.ArmPose.BLOCK;
                if (state.rightArmPose == net.minecraft.client.render.entity.model.BipedEntityModel.ArmPose.BLOCK) {
                    state.rightArmPose = net.minecraft.client.render.entity.model.BipedEntityModel.ArmPose.ITEM;
                }
            }
        }
    }
}
