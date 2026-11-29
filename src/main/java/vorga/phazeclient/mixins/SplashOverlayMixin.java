package vorga.phazeclient.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.resource.ResourceReload;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.implement.menu.loading.BootstrapLoadingRenderer;
import vorga.phazeclient.implement.menu.loading.StartupPreloader;
import vorga.phazeclient.implement.menu.MenuUiSettings;

/** Keeps vanilla reload ownership, but draws exclusively with our bootstrap shaders. */
@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {
    @Shadow @Final private MinecraftClient client;
    @Shadow @Final private ResourceReload reload;
    @Shadow private float progress;
    @Shadow private long reloadCompleteTime;
    @Shadow private long reloadStartTime;
    @Unique private boolean phaze$completingVanilla;

    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;IIF)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void phaze$renderLoadingScreen(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        boolean custom = MenuUiSettings.isCustomLoadingScreenEnabled();
        if (!custom) {
            // Preserve vanilla rendering/ownership when disabled, preparing before its completion callback.
            if (reloadCompleteTime == -1L && reload.isComplete()) {
                try { reload.throwException(); }
                catch (Throwable failure) { return; }
                while (!StartupPreloader.advance(client, context)) { }
            }
            return;
        }
        phaze$completingVanilla = false;
        long now = Util.getMeasuringTimeMs();
        if (reloadCompleteTime == -1L && reload.isComplete()) {
            boolean failed = false;
            try {
                reload.throwException();
            } catch (Throwable throwable) {
                failed = true;
            }
            if (!failed && !StartupPreloader.advance(client, context)) {
                ci.cancel();
                progress = Math.max(progress, 0.8F + 0.2F * StartupPreloader.progress());
                context.draw();
                BootstrapLoadingRenderer.render(client.getWindow().getFramebufferWidth(),
                        client.getWindow().getFramebufferHeight(), progress, 1.0F, StartupPreloader.status());
                return;
            }
            // Run vanilla's completion path so other mods' completion injections also execute.
            // In particular DashLoader saves its metadata at this point, after the callback.
            reloadStartTime = now - 1001L;
            phaze$completingVanilla = true;
            return;
        }

        ci.cancel();

        float alpha = 1.0F;
        if (reloadCompleteTime != -1L) {
            float elapsed = (now - reloadCompleteTime) / 1000.0F;
            if (client.currentScreen != null) {
                client.currentScreen.render(context, 0, 0, delta);
            }
            // A short full-opacity hold shows the completed bar before fading.
            alpha = 1.0F - MathHelper.clamp((elapsed - 0.2F) / 0.4F, 0.0F, 1.0F);
            if (elapsed >= 0.6F) {
                if (client.getOverlay() == (Object) this) client.setOverlay(null);
                return;
            }
            progress = 1.0F;
        } else {
            float target = 0.8F * MathHelper.clamp(reload.getProgress(), 0.0F, 1.0F);
            progress = Math.max(progress, MathHelper.lerp(0.15F, progress, target));
        }

        // No ResourceManager / Minecraft ShaderLoader / vanilla text or fills.
        // Bundled atlases and our own programs are available even at progress 0.
        context.draw();
        BootstrapLoadingRenderer.render(client.getWindow().getFramebufferWidth(),
                client.getWindow().getFramebufferHeight(), progress, alpha,
                reloadCompleteTime != -1L ? "Ready" : progress < 0.01F ? "Starting Phaze Client" : "Resource Loading");
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("TAIL"), require = 1)
    private void phaze$paintAfterCompletion(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!phaze$completingVanilla || !MenuUiSettings.isCustomLoadingScreenEnabled()) return;
        phaze$completingVanilla = false;
        // A reload failure may have installed its own recovery overlay.
        if (client.getOverlay() != (Object) this) return;
        context.draw();
        BootstrapLoadingRenderer.render(client.getWindow().getFramebufferWidth(),
                client.getWindow().getFramebufferHeight(), 1.0F, 1.0F, "Ready");
    }
}
