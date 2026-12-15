package vorga.phazeclient.mixins;

import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import vorga.phazeclient.base.util.Lang;
import vorga.phazeclient.implement.features.modules.other.ChatHelper;

import java.io.File;
import java.util.function.Consumer;

@Mixin(ScreenshotRecorder.class)
public abstract class ScreenshotRecorderScreencopyMixin {

    @WrapOperation(
            method = "saveScreenshotInner",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/ScreenshotRecorder;takeScreenshot(Lnet/minecraft/client/gl/Framebuffer;)Lnet/minecraft/client/texture/NativeImage;")
    )
    private static NativeImage phaze$screencopyWrapToImage(net.minecraft.client.gl.Framebuffer framebuffer, Operation<NativeImage> original, File file, String fileName, net.minecraft.client.gl.Framebuffer fb2, Consumer<Text> messageReceiver) {
        NativeImage image = original.call(framebuffer);
        ChatHelper helper = ChatHelper.getInstance();
        if (image != null && helper != null && helper.shouldCopyScreenshot()) {
            try {
                helper.copyImageToClipboardAsync(image, messageReceiver);
            } catch (Throwable t) {
                if (messageReceiver != null) {
                    messageReceiver.accept(Text.literal((Lang.RU.equals(Lang.getActive())
                            ? "Screencopy: не удалось скопировать изображение: "
                            : "Screencopy failed: ") + t.getClass().getSimpleName()));
                }
            }
        }
        return image;
    }
}
