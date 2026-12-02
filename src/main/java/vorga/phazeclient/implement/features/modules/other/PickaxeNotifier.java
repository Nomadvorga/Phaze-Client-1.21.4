package vorga.phazeclient.implement.features.modules.other;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PickaxeItem;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import vorga.phazeclient.api.feature.module.Module;
import vorga.phazeclient.api.feature.module.ModuleCategory;
import vorga.phazeclient.api.feature.module.setting.implement.BooleanSetting;
import vorga.phazeclient.api.feature.module.setting.implement.SectionSetting;
import vorga.phazeclient.api.feature.module.setting.implement.ValueSetting;
import vorga.phazeclient.base.util.Lang;

/**
 * Warns the player when their currently held pickaxe drops below a
 * configurable durability threshold. Only chat and sound are produced;
 * mining, item use and the selected slot are never changed.
 *
 * <h3>How it triggers</h3>
 * On every {@code attackBlock} (forwarded from
 * {@link vorga.phazeclient.mixins.ClientPlayerInteractionManagerMixin})
 * we inspect the held stack:
 * <ol>
 *   <li>Stack must be a {@link PickaxeItem} (any tier - wooden up
 *       to netherite). Non-pickaxes silently reset the warning
 *       cooldown so the next pickaxe pickup gets a fresh warning.</li>
 *   <li>Remaining durability ({@code maxDamage - damage}) must be
 *       below the user's threshold.</li>
 * </ol>
 * When both pass we fire one chat warning per "stack identity" so
 * the user isn't spammed every left-click; the
 * {@link #warnedSignature} latch keys off both the selected slot
 * and the stack's identity hash so swapping back and forth correctly
 * re-warns when the stack actually changes.
 *
 * <h3>Logic credits</h3>
 * Adapted from
 * {@code winvi.moscow.soupbetter.modules.PickaxeNotificationsModule};
 * the Phaze port replaces the upstream config plumbing with module
 * settings and routes the chat output through the local chat hud
 * instead of the upstream's {@code QuickLogger}.
 */
public final class PickaxeNotifier extends Module {
    private static final PickaxeNotifier INSTANCE = new PickaxeNotifier();

    public final SectionSetting generalSection = new SectionSetting("General");

    public final ValueSetting durabilityThreshold = new ValueSetting(
            "Durability Threshold",
            "Warn when remaining durability drops below this many uses"
    ).range(1, 2031).step(1).setValue(50);

    public final BooleanSetting playSound = new BooleanSetting(
            "Play Sound",
            "Play a warning sound together with the low durability message"
    ).setValue(true);

    private String warnedSignature;

    private PickaxeNotifier() {
        super("pickaxe_notifier", "Pickaxe Notifier", ModuleCategory.UTILITIES);
        durabilityThreshold.setFullWidth(true);
        playSound.setFullWidth(true);
        setup(generalSection, durabilityThreshold, playSound);
    }

    public static PickaxeNotifier getInstance() {
        return INSTANCE;
    }

    @Override
    public String getDescription() {
        return "Warns about low pickaxe durability without changing slots or interrupting mining";
    }

    @Override
    public String getIcon() {
        return "pickaxe_notifier.png";
    }

    @Override
    public float getIconSize() {
        return 21.0F;
    }

    /**
     * Hook from {@code ClientPlayerInteractionManagerMixin}'s
     * attack-block path. Decides whether to warn and emits
     * the chat line at most once per matching pickaxe stack.
     */
    public void onAttackBlock() {
        if (!isEnabled()) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null || mc.interactionManager == null) {
            return;
        }
        ItemStack stack = mc.player.getMainHandStack();
        if (!isTrackedPickaxe(stack)) {
            warnedSignature = null;
            return;
        }
        int remaining = stack.getMaxDamage() - stack.getDamage();
        if (remaining >= durabilityThreshold.getInt()) {
            warnedSignature = null;
            return;
        }

        String currentSignature = mc.player.getInventory().selectedSlot + ":" + System.identityHashCode(stack);
        if (currentSignature.equals(warnedSignature)) {
            return;
        }
        warnedSignature = currentSignature;

        sendLowDurabilityMessage(mc, stack, remaining);
    }

    private boolean isTrackedPickaxe(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.isDamageable() && stack.getItem() instanceof PickaxeItem;
    }

    private void sendLowDurabilityMessage(MinecraftClient mc, ItemStack stack, int remaining) {
        if (mc.inGameHud == null || mc.inGameHud.getChatHud() == null) {
            return;
        }
        boolean russian = Lang.RU.equals(Lang.getActive());
        MutableText line = Text.empty()
                .append(Text.literal("[Phaze] ").formatted(Formatting.GOLD))
                .append(Lang.itemName(stack))
                .append(Text.literal(russian ? ": низкая прочность " : ": low durability ").formatted(Formatting.RED))
                .append(Text.literal(russian ? "(осталось " + remaining + ")" : "(" + remaining + " left)")
                        .formatted(Formatting.GOLD));
        mc.inGameHud.getChatHud().addMessage(line);
        if (playSound.isValue() && mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(
                    SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.25F, 1.0F
            ));
        }
    }

    @Override
    public void deactivate() {
        super.deactivate();
        warnedSignature = null;
    }
}
