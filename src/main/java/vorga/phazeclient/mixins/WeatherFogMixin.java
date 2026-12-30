package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.render.BackgroundRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vorga.phazeclient.implement.features.modules.world.WeatherChanger;

// AtmosphericFogModifier was split out after 1.21.4; both weather reads live here.
@Mixin(BackgroundRenderer.class)
public abstract class WeatherFogMixin {
    @ModifyExpressionValue(method = "getFogColor", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientWorld;getRainGradient(F)F"))
    private static float phaze$visualRain(float original) { return WeatherChanger.visualRain(original); }

    @ModifyExpressionValue(method = "getFogColor", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientWorld;getThunderGradient(F)F"))
    private static float phaze$visualThunder(float original) { return WeatherChanger.visualThunder(original); }
}
