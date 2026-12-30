package vorga.phazeclient.mixins.test;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vorga.phazeclient.testsupport.SkinLayersFixtureSkin;

/** Native1.21.4 list-entry skin supplier replaces the later PlayerSkinCache entry path. */
@Mixin(PlayerListEntry.class)
public abstract class SkinLayersFixtureCacheMixin {
    @Shadow public abstract GameProfile getProfile();
    @Inject(method = "getSkinTextures", at = @At("HEAD"), cancellable = true, require = 1)
    private void phazeTest$profileSkin(CallbackInfoReturnable<SkinTextures> cir) {
        if (SkinLayersFixtureSkin.current != null && getProfile().getId().equals(SkinLayersFixtureSkin.profileId)) {
            cir.setReturnValue(SkinLayersFixtureSkin.current);
        }
    }
}
