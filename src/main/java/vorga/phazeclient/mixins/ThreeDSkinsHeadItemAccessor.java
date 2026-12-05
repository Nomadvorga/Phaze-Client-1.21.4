package vorga.phazeclient.mixins;

import net.minecraft.block.SkullBlock;
import net.minecraft.client.render.item.model.special.HeadModelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(HeadModelRenderer.class)
public interface ThreeDSkinsHeadItemAccessor {
    @Accessor("kind")
    SkullBlock.SkullType phaze$getKind();
}
