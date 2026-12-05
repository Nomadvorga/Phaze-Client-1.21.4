package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.AbstractSkullBlock;
import net.minecraft.block.SkullBlock;
import net.minecraft.block.entity.SkullBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.SkullBlockEntityModel;
import net.minecraft.client.render.block.entity.SkullBlockEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vorga.phazeclient.implement.features.modules.other.SkinLayerPose;
import vorga.phazeclient.implement.features.modules.other.ThreeDSkins;
import vorga.phazeclient.implement.features.modules.other.ThreeDSkinsHelper;
import vorga.phazeclient.implement.features.modules.other.ThreeDSkinsMesh;

@Mixin(SkullBlockEntityRenderer.class)
public abstract class ThreeDSkinsHeadMixin {
    @WrapMethod(method = "render(Lnet/minecraft/block/entity/SkullBlockEntity;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;II)V")
    private void phaze$limitPlacedPlayerHeads(SkullBlockEntity skull, float tickDelta, MatrixStack matrices,
                                               VertexConsumerProvider consumers, int light, int overlay,
                                               Operation<Void> original) {
        boolean playerHead = skull.getCachedState().getBlock() instanceof AbstractSkullBlock block
                && block.getSkullType() == SkullBlock.Type.PLAYER;
        var client = MinecraftClient.getInstance();
        var player = client == null ? null : client.player;
        ThreeDSkins module = ThreeDSkins.getInstance();
        double maxDistance = module == null ? 14.0 : module.maxDistance.getValue();
        boolean withinDistance = !playerHead || player == null
                || skull.getPos().getSquaredDistance(player.getBlockPos()) < maxDistance * maxDistance;
        Boolean previous = ThreeDSkinsHelper.setSkullContext(playerHead && withinDistance);
        try {
            original.call(skull, tickDelta, matrices, consumers, light, overlay);
        } finally {
            ThreeDSkinsHelper.setSkullContext(previous);
        }
    }

    @WrapOperation(
            method = "renderSkull(Lnet/minecraft/util/math/Direction;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/block/entity/SkullBlockEntityModel;Lnet/minecraft/client/render/RenderLayer;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/block/entity/SkullBlockEntityModel;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;II)V")
    )
    private static void phaze$replacePlayerHeadHat(SkullBlockEntityModel model, MatrixStack matrices,
                                                    VertexConsumer consumer, int light, int overlay,
                                                    Operation<Void> original,
                                                    net.minecraft.util.math.Direction direction, float yaw,
                                                    float animationProgress, MatrixStack renderMatrices,
                                                    VertexConsumerProvider consumers, int renderLight,
                                                    SkullBlockEntityModel skullModel, RenderLayer layer) {
        if (!Boolean.TRUE.equals(ThreeDSkinsHelper.currentSkullContext())
                || !model.getRootPart().hasChild("head")) {
            original.call(model, matrices, consumer, light, overlay);
            return;
        }
        ModelPart head = model.getRootPart().getChild("head");
        if (!head.hasChild("hat")) {
            original.call(model, matrices, consumer, light, overlay);
            return;
        }
        ModelPart hat = head.getChild("hat");
        ThreeDSkinsMesh mesh = ThreeDSkinsHelper.headMesh(layer);
        boolean wasVisible = hat.visible;
        try {
            if (mesh != null) hat.visible = false;
            original.call(model, matrices, consumer, light, overlay);
            if (mesh != null) {
                matrices.push();
                try {
                    head.rotate(matrices);
                    SkinLayerPose.apply(matrices, SkinLayerPose.SKULL, false, false);
                    mesh.render(matrices.peek(), consumer, light, overlay, -1);
                } finally {
                    matrices.pop();
                }
            }
        } finally {
            hat.visible = wasVisible;
        }
    }
}
