package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.FishingRodItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.ShieldItem;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vorga.phazeclient.implement.features.modules.graphics.ChangeHand;
import vorga.phazeclient.implement.features.modules.graphics.NoRender;
import vorga.phazeclient.implement.features.modules.graphics.OldAnimations;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {

    @Inject(
            method = "renderFirstPersonItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/util/math/MatrixStack;push()V",
                    ordinal = 0,
                    shift = At.Shift.AFTER
            ),
            require = 1
    )
    private void phaze$applyHandOffset(
            AbstractClientPlayerEntity player,
            float tickDelta,
            float pitch,
            Hand hand,
            float swingProgress,
            ItemStack item,
            float equipProgress,
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            int light,
            CallbackInfo ci
    ) {
        ChangeHand mod = ChangeHand.getInstance();
        if (mod == null || !mod.isEnabled()) {
            return;
        }
        if (item.isEmpty() || item.contains(DataComponentTypes.MAP_ID)) {
            return;
        }
        mod.applyHandOffset(matrices, hand == Hand.MAIN_HAND, player.getMainArm());
    }

    @Inject(
            method = "renderFirstPersonItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V"
            )
    , require = 1)
    private void phaze$applyHandTweaks(
            AbstractClientPlayerEntity player,
            float tickDelta,
            float pitch,
            Hand hand,
            float swingProgress,
            ItemStack item,
            float equipProgress,
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            int light,
            CallbackInfo ci
    ) {
        float xSign = (player.getMainArm() == Arm.LEFT) ? -1.0f : 1.0f;
        boolean isMain = (hand == Hand.MAIN_HAND);

        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && !isMain && item.getItem() instanceof ShieldItem && noRender.lowerShield.isValue()) {
            matrices.translate(0.0F, -0.2F, 0.0F);
            matrices.scale(0.85F, 0.85F, 0.85F);
        }

        OldAnimations oldAnim = OldAnimations.getInstance();
        if (oldAnim != null && oldAnim.isEnabled()) {
            if (isMain && item.getItem() instanceof FishingRodItem && oldAnim.oldRod.isValue()) {
                matrices.translate(xSign * -0.05F, 0.05F, -0.05F);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(xSign * 8.0F));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(8.0F));
            }
            if (oldAnim.oldBow.isValue() && item.isOf(Items.BOW) && player.isUsingItem()) {
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(xSign * 25.0F));
                matrices.translate(xSign * 0.02F, 0.0F, 0.0F);
            }
        }

        ChangeHand mod = ChangeHand.getInstance();
        if (mod == null || !mod.isEnabled()) {
            return;
        }
        mod.applyHandScale(matrices, isMain);
    }

    @WrapOperation(
            method = "renderFirstPersonItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/AbstractClientPlayerEntity;isUsingItem()Z"
            )
    , require = 2)
    private boolean phaze$suppressShieldUsing(
            AbstractClientPlayerEntity player,
            Operation<Boolean> original,
            @Local(argsOnly = true) Hand hand,
            @Local(argsOnly = true) ItemStack item
    ) {
        if (hand == Hand.OFF_HAND && item.getItem() instanceof ShieldItem) {
            if (OldAnimations.isSwordBlockingActive(player)) {
                return false;
            }
        }
        return original.call(player);
    }

    @WrapWithCondition(
            method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;Lnet/minecraft/client/network/ClientPlayerEntity;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionf;)V"
            )
    , require = 1)
    private boolean phaze$skipHandSway(MatrixStack instance, Quaternionf rotation) {
        ChangeHand mod = ChangeHand.getInstance();
        if (mod == null || !mod.isEnabled() || !mod.noHandSway.isValue()) {
            return true;
        }
        return false;
    }

    // Native 1.21.4 groups the default equip and swing transforms in swingArm.
    // Wrap only its default-item call: crossbow and item-use poses retain vanilla behavior.
    @WrapOperation(method = "renderFirstPersonItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;swingArm(FFLnet/minecraft/client/util/math/MatrixStack;ILnet/minecraft/util/Arm;)V",
            ordinal = 2), require = 1)
    private void phaze$oldDefaultPose(HeldItemRenderer instance, float swingProgress, float equipProgress,
                                     MatrixStack matrices, int armSign, Arm arm, Operation<Void> original,
                                     @Local(argsOnly = true) AbstractClientPlayerEntity player,
                                     @Local(argsOnly = true) Hand hand) {
        OldAnimations mod = OldAnimations.getInstance();
        boolean blocking = arm == player.getMainArm() && OldAnimations.isSwordBlockingActive(player);
        boolean swingingThisHand = mod != null && mod.isEnabled() && mod.oldSwing.isValue()
                && swingProgress > 0.0F && player.handSwinging && hand == player.preferredHand;
        if (blocking) {
            OldAnimations.renderSwordBlock(matrices, arm, armSign, equipProgress, swingProgress);
        } else if (swingingThisHand) {
            OldAnimations.renderOldSwing(matrices, arm, armSign, swingProgress, equipProgress);
        } else {
            original.call(instance, swingProgress, equipProgress, matrices, armSign, arm);
        }
    }

    @Inject(method = "shouldSkipHandAnimationOnSwap", at = @At("HEAD"), cancellable = true, require = 1)
    private void phaze$noReEquipOnSwap(ItemStack from, ItemStack to, CallbackInfoReturnable<Boolean> cir) {
        OldAnimations mod = OldAnimations.getInstance();
        if (mod != null && mod.isEnabled() && mod.noReEquip.isValue()) {
            if (from.isOf(to.getItem())) {
                cir.setReturnValue(true);
            }
        }
    }

    @Redirect(
            method = "updateHeldItems",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;getAttackCooldownProgress(F)F"
            )
    , require = 1)
    private float phaze$noReEquipOnAttackCooldown(ClientPlayerEntity player, float baseTime) {
        OldAnimations mod = OldAnimations.getInstance();
        if (mod != null && mod.isEnabled() && mod.noReEquip.isValue()) {
            return 1.0F;
        }
        return player.getAttackCooldownProgress(baseTime);
    }
}
