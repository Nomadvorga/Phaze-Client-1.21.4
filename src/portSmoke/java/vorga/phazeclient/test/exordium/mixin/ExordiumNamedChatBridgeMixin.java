package vorga.phazeclient.test.exordium.mixin;

import net.minecraft.client.gui.hud.ChatHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Test-only named-namespace adapter for the pinned mod's intermediary interface ABI. */
@Mixin(ChatHud.class)
public abstract class ExordiumNamedChatBridgeMixin {
    @Shadow public abstract int getVisibleLineCount();
    @Shadow private boolean isChatHidden() { throw new AssertionError(); }

    public int method_1813() { return getVisibleLineCount(); }
    public boolean method_23677() { return isChatHidden(); }
}
