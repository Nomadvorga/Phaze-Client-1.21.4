package vorga.phazeclient.mixins;

import net.minecraft.client.texture.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(NativeImage.class)
public interface NativeImageSetColorInvoker {

    @Invoker("setColor")
    void phaze$invokeSetColor(int x, int y, int color);
}
