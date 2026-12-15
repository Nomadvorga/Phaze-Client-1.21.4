package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vorga.phazeclient.implement.features.modules.other.SkyCustomizer;

@Mixin(value = ClientWorld.class, priority = 1300)
public abstract class ClientWorldSkyCustomizerMixin {

    @ModifyReturnValue(method = "getSkyColor", at = @At("RETURN"))
    private int phaze$tintSkyColor(int original, Vec3d cameraPos, float tickDelta) {
        SkyCustomizer module = SkyCustomizer.getInstance();
        if (module == null || !module.isEnabled()) {
            return original;
        }
        ClientWorld self = (ClientWorld) (Object) this;
        return module.applyToSky(original, self.getSkyBrightness(tickDelta));
    }
}
