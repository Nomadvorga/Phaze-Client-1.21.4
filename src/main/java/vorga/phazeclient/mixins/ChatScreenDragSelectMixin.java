package vorga.phazeclient.mixins;

import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vorga.phazeclient.implement.features.modules.other.Animations;

@Mixin(ChatScreen.class)
public abstract class ChatScreenDragSelectMixin {

    @Shadow protected TextFieldWidget chatField;

    @Inject(method = "mouseClicked", at = @At("RETURN"))
    private void phaze$armChatDrag(double mouseX, double mouseY, int button,
                                   CallbackInfoReturnable<Boolean> cir) {
        if (button != 0) return;
        if (!Animations.getInstance().isComfortableTextSelectionEnabled()) return;
        if (chatField == null) return;

        int x = chatField.getX();
        int y = chatField.getY();
        int w = chatField.getWidth();
        int h = chatField.getHeight();
        if (mouseX < x || mouseX >= x + w || mouseY < y || mouseY >= y + h) {
            return;
        }

        net.minecraft.client.gui.AbstractParentElement self =
                (net.minecraft.client.gui.AbstractParentElement) (Object) this;
        self.setFocused(chatField);
        self.setDragging(true);
    }
}
