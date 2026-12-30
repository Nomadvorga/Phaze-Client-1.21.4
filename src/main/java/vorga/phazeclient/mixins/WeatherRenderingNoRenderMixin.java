package vorga.phazeclient.mixins;

import net.minecraft.client.render.WeatherRendering;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.implement.features.modules.graphics.NoRender;

@Mixin(WeatherRendering.class)
public class WeatherRenderingNoRenderMixin {
    // 1.21.4 builds precipitation pieces during the public draw call, before the private renderer.
    @Inject(method = "renderPrecipitation(Lnet/minecraft/world/World;Lnet/minecraft/client/render/VertexConsumerProvider;IFLnet/minecraft/util/math/Vec3d;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void phaze$cancelRain(World world, VertexConsumerProvider consumers, int ticks,
                                  float tickDelta, Vec3d cameraPos, CallbackInfo ci) {
        NoRender mod = NoRender.getInstance();
        if (mod != null && mod.isEnabled() && (mod.particles.isValue() || mod.rain.isValue())) ci.cancel();
    }
}
