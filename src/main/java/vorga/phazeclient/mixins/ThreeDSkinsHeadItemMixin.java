package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.block.SkullBlock;
import net.minecraft.client.render.item.model.special.HeadModelRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.item.ModelTransformationMode;
import org.spongepowered.asm.mixin.Mixin;
import vorga.phazeclient.implement.features.modules.appearance.ThreeDSkinsHelper;

@Mixin(HeadModelRenderer.class)
public abstract class ThreeDSkinsHeadItemMixin {
    @WrapMethod(method = "render(Lnet/minecraft/component/type/ProfileComponent;Lnet/minecraft/item/ModelTransformationMode;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;IIZ)V", require = 1)
    private void phaze$setPlayerHeadContext(ProfileComponent profile, ModelTransformationMode mode,
                                            MatrixStack matrices, VertexConsumerProvider consumers,
                                            int light, int overlay, boolean glint, Operation<Void> original) {
        SkullBlock.SkullType kind = ((ThreeDSkinsHeadItemAccessor) this).phaze$getKind();
        Boolean previous = ThreeDSkinsHelper.setSkullContext(kind == SkullBlock.Type.PLAYER);
        try {
            original.call(profile, mode, matrices, consumers, light, overlay, glint);
        } finally {
            ThreeDSkinsHelper.setSkullContext(previous);
        }
    }
}
