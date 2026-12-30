package vorga.phazeclient.implement.features.modules.input;
import vorga.phazeclient.implement.features.modules.camera.FreeLook;
import vorga.phazeclient.implement.features.modules.inventory.FastExp;
import vorga.phazeclient.implement.features.modules.inventory.LockSlot;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.world.WorldCreator;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Direction;
import org.lwjgl.glfw.GLFW;

public final class InputHooksClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        context.waitFor(client -> client.getOverlay() == null);
        try (var world = context.worldBuilder().adjustSettings(creator -> {
            creator.setWorldName("Phaze input hooks");
            creator.setGameMode(WorldCreator.Mode.CREATIVE);
        }).create()) {
            context.waitFor(mc -> mc.player != null && mc.world != null && mc.currentScreen == null);
            context.runOnClient(mc -> {
                try {
                    movement(mc);
                    freeLook(mc);
                    heldUse(mc);
                    creativeDrops(mc);
                } catch (ReflectiveOperationException error) {
                    throw new AssertionError(error);
                }
            });
        }
    }

    private static void movement(MinecraftClient mc) throws ReflectiveOperationException {
        var sprint = AutoSprint.getInstance();
        var tap = ShiftTap.getInstance();
        var input = new KeyboardInput(mc.options);
        var shiftKey = mc.options.sneakKey;
        var sprintKey = mc.options.sprintKey;
        boolean shiftHeld = shiftKey.isPressed(), sprintHeld = sprintKey.isPressed();
        boolean auto = sprint.isState(), enabled = tap.isState();
        float duration = tap.sneakDuration.getValue();
        var tick = AutoSprint.class.getDeclaredMethod("tick", MinecraftClient.class);
        tick.setAccessible(true);
        try {
            for (boolean manual : new boolean[]{true, false}) {
                sprintKey.setPressed(manual);
                for (boolean active : new boolean[]{false, true, false}) {
                    sprint.setStateSilent(active);
                    input.tick();
                    tick.invoke(sprint, mc);
                    check(sprintKey.isPressed() == manual && input.playerInput.sprint() == (manual || active),
                            "Sprint binding changed during toggle");
                }
            }
            var stand = new ArmorStandEntity(mc.world, 0, 0, 0);
            stand.setId(Integer.MAX_VALUE);
            tap.setStateSilent(true);
            shiftKey.setPressed(false);
            for (int ms : new int[]{10, 50, 60, 200}) {
                tap.sneakDuration.setValue(ms);
                mc.interactionManager.attackEntity(mc.player, stand);
                for (int sample = 0; sample < 5; sample++) {
                    input.tick();
                    check(input.playerInput.sneak() == (sample * 50 < ms) && !shiftKey.isPressed(),
                            "Shift Tap ms=" + ms + " sample=" + sample);
                }
            }
            shiftKey.setPressed(true);
            mc.interactionManager.attackEntity(mc.player, stand);
            tap.deactivate();
            input.tick();
            check(shiftKey.isPressed() && input.playerInput.sneak(), "Manual Shift lost");
            shiftKey.setPressed(false);
            input.tick();
            check(!input.playerInput.sneak(), "Pending Shift survived deactivation");
        } finally {
            tap.deactivate();
            tap.sneakDuration.setValue(duration);
            tap.setStateSilent(enabled);
            sprint.setStateSilent(auto);
            shiftKey.setPressed(shiftHeld);
            sprintKey.setPressed(sprintHeld);
        }
    }

    private static void freeLook(MinecraftClient mc) {
        var look = FreeLook.getInstance();
        var original = mc.options.getPerspective();
        boolean enabled = look.isState(), hold = look.hold.isValue();
        int key = look.keybind.getKey();
        try {
            look.setStateSilent(true);
            look.keybind.setKey(GLFW.GLFW_KEY_F4);
            for (var perspective : Perspective.values()) {
                mc.options.setPerspective(perspective);
                look.hold.setValue(false);
                look.onBindStateChanged(GLFW.GLFW_KEY_F4, GLFW.GLFW_PRESS);
                look.onBindStateChanged(GLFW.GLFW_KEY_F4, GLFW.GLFW_RELEASE);
                check(look.onMouseLook(100, 50), "Free Look toggle did not latch");
                look.hold.setValue(true);
                check(!look.isActive() && mc.options.getPerspective() == perspective && !look.onMouseLook(1, 1),
                        "Free Look stuck after enabling Hold from " + perspective);
                look.onBindStateChanged(GLFW.GLFW_KEY_F4, GLFW.GLFW_PRESS);
                check(look.isActive(), "Hold press ignored");
                look.onBindStateChanged(GLFW.GLFW_KEY_F4, GLFW.GLFW_RELEASE);
                check(!look.isActive() && mc.options.getPerspective() == perspective, "Hold release failed");
            }
        } finally {
            look.deactivate();
            look.keybind.setKey(key);
            look.hold.setValue(hold);
            look.setStateSilent(enabled);
            mc.options.setPerspective(original);
        }
    }

    private static void heldUse(MinecraftClient mc) throws ReflectiveOperationException {
        var module = FastExp.getInstance();
        var main = mc.player.getMainHandStack();
        var off = mc.player.getOffHandStack();
        var hit = mc.crosshairTarget;
        boolean enabled = module.isState(), held = mc.options.useKey.isPressed();
        float delay = module.delay.getValue();
        var cooldown = MinecraftClient.class.getDeclaredField("itemUseCooldown");
        var handle = MinecraftClient.class.getDeclaredMethod("handleInputEvents");
        cooldown.setAccessible(true);
        handle.setAccessible(true);
        int saved = cooldown.getInt(mc);
        try {
            mc.crosshairTarget = BlockHitResult.createMissed(mc.player.getPos(), Direction.UP, mc.player.getBlockPos());
            mc.options.useKey.setPressed(true);
            for (int ms : new int[]{50, 60, 100, 150, 200, 0, -1}) {
                module.setStateSilent(ms != 0);
                module.delay.setValue(Math.max(50, ms));
                mc.player.setStackInHand(Hand.MAIN_HAND, ms == -1 ? new ItemStack(Items.SNOWBALL)
                        : ms == 100 ? ItemStack.EMPTY : new ItemStack(Items.EXPERIENCE_BOTTLE));
                mc.player.setStackInHand(Hand.OFF_HAND, ms == 100 || ms == -1
                        ? new ItemStack(Items.EXPERIENCE_BOTTLE) : ItemStack.EMPTY);
                int interval = switch (ms) { case 50 -> 1; case 60, 100 -> 2; case 150 -> 3; default -> 4; };
                cooldown.setInt(mc, 0);
                for (int tick = 0; tick < 12; tick++) {
                    cooldown.setInt(mc, Math.max(0, cooldown.getInt(mc) - 1));
                    handle.invoke(mc);
                    check(cooldown.getInt(mc) == interval - tick % interval, "Fast Exp ms=" + ms + " tick=" + tick);
                }
            }
        } finally {
            cooldown.setInt(mc, saved);
            mc.options.useKey.setPressed(held);
            mc.crosshairTarget = hit;
            mc.player.setStackInHand(Hand.MAIN_HAND, main);
            mc.player.setStackInHand(Hand.OFF_HAND, off);
            module.delay.setValue(delay);
            module.setStateSilent(enabled);
        }
    }

    private static void creativeDrops(MinecraftClient mc) throws ReflectiveOperationException {
        var lock = LockSlot.getInstance();
        boolean enabled = lock.isState();
        var saved = lock.lockedSlots.getSelected().toArray(String[]::new);
        var tab = CreativeInventoryScreen.class.getDeclaredMethod("setSelectedTab", ItemGroup.class);
        var click = CreativeInventoryScreen.class.getDeclaredMethod("onMouseClick", Slot.class, int.class, int.class, SlotActionType.class);
        tab.setAccessible(true);
        click.setAccessible(true);
        var screen = new CreativeInventoryScreen(mc.player, mc.world.getEnabledFeatures(), false);
        mc.setScreen(screen);
        try {
            lock.setStateSilent(true);
            lock.lockedSlots.selected("Slot 1", "Slot 9", "Offhand");
            var inventory = ItemGroups.getGroups().stream().filter(group -> group.getType() == ItemGroup.Type.INVENTORY).findFirst().orElseThrow();
            for (var group : new ItemGroup[]{ItemGroups.getDefaultTab(), inventory}) {
                tab.invoke(screen, group);
                for (int index : new int[]{0, 1, 8, 40}) {
                    if (index == 40 && group != inventory) continue;
                    int id = group != inventory ? 45 + index : index == 40 ? 45 : 36 + index;
                    Slot slot = screen.getScreenHandler().getSlot(id);
                    for (int button = 0; button <= 1; button++) {
                        mc.player.getInventory().setStack(index, new ItemStack(Items.STONE, 5));
                        click.invoke(screen, slot, slot.id, button, SlotActionType.THROW);
                        int expected = index != 1 ? 5 : button == 0 ? 4 : 0;
                        check(slot.getStack().getCount() == expected, "Creative drop slot=" + id + " button=" + button);
                    }
                }
            }
        } finally {
            lock.lockedSlots.selected(saved);
            lock.setStateSilent(enabled);
            tab.invoke(screen, ItemGroups.getDefaultTab());
            mc.setScreen(null);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
