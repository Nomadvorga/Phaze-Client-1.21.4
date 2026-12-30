package vorga.phazeclient.mixins.test;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.implement.cosmetics.CosmeticsPreviewCacheClientTest;
import vorga.phazeclient.implement.cosmetics.PreviewMarker;
import vorga.phazeclient.implement.menu.MenuFrameCache;

@Mixin(MinecraftClient.class)
public abstract class CosmeticsPreviewTestMixin {
    @Inject(method = "render(Z)V", at = @At("HEAD"))
    private void phaze$cosmeticsFrame(boolean tick, CallbackInfo ci) {
        var sampler = CosmeticsPreviewCacheClientTest.sampler;
        if (sampler != null) sampler.frameStart(System.nanoTime());
    }
}

@Mixin(net.minecraft.client.gui.screen.ingame.InventoryScreen.class)
abstract class CosmeticsPreviewGuiTestMixin {
    // Count the real native generic GUI entry, not the owned FBO raster that must
    // change on rotation. The positive client probe exercises this hook first.
    @Inject(method = "drawEntity(Lnet/minecraft/client/gui/DrawContext;FFFLorg/joml/Vector3f;Lorg/joml/Quaternionf;Lorg/joml/Quaternionf;Lnet/minecraft/entity/LivingEntity;)V",
            at = @At("HEAD"), require = 1)
    private static void phaze$countPreviewPreparations(CallbackInfo ci) {
        if (vorga.phazeclient.implement.cosmetics.CosmeticsRenderer.previewBodyYaw() != null)
            CosmeticsPreviewCacheClientTest.specialPreparations++;
    }
}

/** Only the test client has this clock. Game ticks, animations and GPU work still use the real paths. */
@Mixin(value = MenuFrameCache.class, remap = false)
abstract class CosmeticsMenuClockTestMixin {
    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Ljava/lang/System;nanoTime()J"),
            require = 1, allow = 1)
    private long phaze$menuTime() {
        return CosmeticsPreviewCacheClientTest.menuTime();
    }
}
