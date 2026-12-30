package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import vorga.phazeclient.implement.features.modules.appearance.ThreeDSkinsHelper;

@Mixin(PlayerEntityRenderer.class)
public abstract class ThreeDSkinsFirstPersonMixin {
    @WrapMethod(method = "renderArm", require = 1)
    private void phaze$renderThreeDSleeve(MatrixStack matrices, VertexConsumerProvider consumers, int light,
                                          Identifier skin, ModelPart arm, boolean sleeve, Operation<Void> original) {
        PlayerEntityRenderer renderer = (PlayerEntityRenderer) (Object) this;
        var model = renderer.getModel();
        var mesh = sleeve ? ThreeDSkinsHelper.firstPersonMesh(skin, model, arm) : null;
        original.call(matrices, consumers, light, skin, arm, sleeve && mesh == null);
        if (mesh != null) ThreeDSkinsHelper.renderFirstPerson(matrices, consumers, light, skin, model, arm, mesh);
    }
}
