package vorga.phazeclient.mixins;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.HorseScreen;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.HorseScreenHandler;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.implement.features.modules.hud.HorseStatsHud;

@Mixin(HorseScreen.class)
public abstract class HorseStatsMixin extends HandledScreen<HorseScreenHandler> {
    @Shadow @Final private AbstractHorseEntity entity;
    @Shadow @Final private int slotColumnCount;

    protected HorseStatsMixin(HorseScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
    }

    @Inject(method = "drawBackground", at = @At("TAIL"))
    private void phaze$drawHorseStats(DrawContext context, float delta, int mouseX, int mouseY, CallbackInfo ci) {
        AbstractHorseEntity horse = entity;
        HorseStatsHud stats = HorseStatsHud.getInstance();
        if (stats.isEnabled()) {
            stats.draw(context, textRenderer, horse, slotColumnCount > 0, x, y, titleX + textRenderer.getWidth(title));
        }
    }
}
