package vorga.phazeclient.mixins;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.implement.features.modules.other.HitColor;
import vorga.phazeclient.implement.hitcolor.OverlayReloadListener;

import java.lang.reflect.Method;

@Mixin(OverlayTexture.class)
public class OverlayTextureMixin implements OverlayReloadListener {
    @Shadow
    @Final
    private NativeImageBackedTexture texture;

    @Unique
    private static final int phaze$VANILLA_HURT_ARGB = -1291911168;

    @Unique
    private static Method phaze$setColorMethod;
    @Unique
    private static Method phaze$uploadMethod;
    @Unique
    private static boolean phaze$reflectionResolved;
    @Unique
    private static boolean phaze$reflectionFailed;

    @Unique
    private int phaze$appliedArgb = Integer.MIN_VALUE;

    @Inject(
        method = {"<init>"},
        at = {@At("TAIL")}
    )
    private void onInit(CallbackInfo ci) {
        this.setColor();
        OverlayReloadListener.registerOverlay(this);
    }

    @Unique
    private static int getColorInt(int red, int green, int blue, int alpha) {
        alpha = 255 - alpha;
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    @Unique
    private static void phaze$resolveReflection() {
        if (phaze$reflectionResolved) {
            return;
        }
        phaze$reflectionResolved = true;
        try {
            phaze$setColorMethod = NativeImage.class.getDeclaredMethod(
                    "method_61941", int.class, int.class, int.class);
            phaze$setColorMethod.setAccessible(true);
            phaze$uploadMethod = NativeImage.class.getDeclaredMethod(
                    "method_22619", int.class, int.class, int.class, int.class,
                    int.class, int.class, int.class, boolean.class);
            phaze$uploadMethod.setAccessible(true);
        } catch (Throwable t) {
            phaze$reflectionFailed = true;
            phaze$setColorMethod = null;
            phaze$uploadMethod = null;
            System.err.println("[Phaze] HitColor overlay unavailable, using vanilla hurt color: " + t);
        }
    }

    public void setColor() {
        phaze$resolveReflection();
        if (phaze$reflectionFailed) {
            return;
        }

        NativeImage nativeImage = this.texture.getImage();
        if (nativeImage == null) {
            return;
        }

        HitColor module = HitColor.getInstance();
        int argb;
        if (module.isEnabled() && module.customHitcolor.isValue()) {
            int hitColor = module.getHitColor();
            int red = (hitColor >> 16) & 0xFF;
            int green = (hitColor >> 8) & 0xFF;
            int blue = hitColor & 0xFF;
            int alpha = (hitColor >> 24) & 0xFF;
            argb = getColorInt(red, green, blue, alpha);
        } else {
            argb = phaze$VANILLA_HURT_ARGB;
        }

        if (argb == this.phaze$appliedArgb) {
            return;
        }

        try {
            for (int i = 0; i < 8; ++i) {
                for (int j = 0; j < 16; ++j) {
                    phaze$setColorMethod.invoke(nativeImage, j, i, argb);
                }
            }

            RenderSystem.activeTexture(33985);
            this.texture.bindTexture();
            phaze$uploadMethod.invoke(nativeImage, 0, 0, 0, 0, 0,
                    nativeImage.getWidth(), nativeImage.getHeight(), false);
            RenderSystem.activeTexture(33984);
        } catch (Throwable t) {
            phaze$reflectionFailed = true;
            System.err.println("[Phaze] HitColor overlay disabled after upload failure: " + t);
            return;
        }

        this.phaze$appliedArgb = argb;
    }
}
