package vorga.phazeclient.implement.features.modules.other;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.screen.world.WorldCreator;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Difficulty;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/** Real key input and inventory invariants in an isolated singleplayer world. */
public final class HotbarSelectionClientTest implements FabricClientGameTest {
    private static int checks;

    @Override public void runTest(ClientGameTestContext context) {
        context.waitFor(client -> client.getOverlay() == null);
        try (var world = context.worldBuilder().adjustSettings(creator -> {
            creator.setWorldName("Phaze Hotbar Selection Test");
            creator.setGameMode(WorldCreator.Mode.CREATIVE);
            creator.setDifficulty(Difficulty.PEACEFUL);
        }).create()) {
            context.waitFor(client -> client.player != null && client.world != null);
            context.runOnClient(HotbarSelectionClientTest::checkInWorld);
        }
        System.out.println("Hotbar selection client checks passed: " + checks);
    }

    private static void checkInWorld(MinecraftClient client) {
        AutoSwap swap = AutoSwap.getInstance();
        ElytraUtility elytra = ElytraUtility.getInstance();
        PickaxeNotifier notifier = PickaxeNotifier.getInstance();
        boolean swapEnabled = swap.isState(), elytraEnabled = elytra.isState(), notifierEnabled = notifier.isState();
        boolean sound = notifier.playSound.isValue();
        int swapKey = swap.keybind.getKey(), elytraKey = elytra.keybind.getKey();
        String pair = swap.swapType.getSelected();
        var inventory = client.player.getInventory();
        List<ItemStack> previous = snapshot(client);
        int previousSlot = inventory.selectedSlot;
        try {
            swap.setStateSilent(true);
            elytra.setStateSilent(true);
            swap.keybind.setKey(GLFW.GLFW_KEY_KP_7);
            elytra.keybind.setKey(GLFW.GLFW_KEY_KP_8);
            swap.swapType.setSelected("Sphere -> Totem");
            client.setScreen(null);
            check(swap.isEnabled() && swap.isServerAllowed(), "Auto Swap is testable in singleplayer");
            check(elytra.isEnabled() && elytra.isServerAllowed(), "Elytra selection is testable in singleplayer");

            inventory.clear();
            inventory.setStack(0, named(Items.PLAYER_HEAD.getDefaultStack(), "Сфера теста"));
            inventory.setStack(4, new ItemStack(Items.TOTEM_OF_UNDYING));
            inventory.setStack(20, new ItemStack(Items.TOTEM_OF_UNDYING));
            inventory.setStack(40, new ItemStack(Items.SHIELD));
            inventory.selectedSlot = 0;
            List<ItemStack> contents = snapshot(client);
            key(client, GLFW.GLFW_KEY_KP_7, GLFW.GLFW_PRESS);
            check(inventory.selectedSlot == 4, "Manual Auto Swap key selects the existing hotbar totem");
            unchanged(client, contents);
            check(client.currentScreen == null && !client.player.isUsingItem(), "No screen or item use starts");
            key(client, GLFW.GLFW_KEY_KP_7, GLFW.GLFW_REPEAT);
            key(client, GLFW.GLFW_KEY_KP_7, GLFW.GLFW_RELEASE);
            check(inventory.selectedSlot == 4, "Held/released Auto Swap keys cannot cycle slots");
            key(client, GLFW.GLFW_KEY_KP_7, GLFW.GLFW_PRESS);
            check(inventory.selectedSlot == 0, "The reverse selection uses the held item, not the offhand");
            inventory.setStack(4, ItemStack.EMPTY);
            contents = snapshot(client);
            key(client, GLFW.GLFW_KEY_KP_7, GLFW.GLFW_PRESS);
            check(inventory.selectedSlot == 0, "An inventory-only totem is ignored");
            unchanged(client, contents);
            inventory.setStack(4, new ItemStack(Items.TOTEM_OF_UNDYING));
            client.setScreen(new InventoryScreen(client.player));
            key(client, GLFW.GLFW_KEY_KP_7, GLFW.GLFW_PRESS);
            check(inventory.selectedSlot == 0, "Auto Swap cannot select while a GUI is open");
            client.setScreen(null);
            swap.setStateSilent(false);
            key(client, GLFW.GLFW_KEY_KP_7, GLFW.GLFW_PRESS);
            check(inventory.selectedSlot == 0, "Disabled Auto Swap does nothing");
            swap.setStateSilent(true);
            swap.swapType.setSelected("Sphere -> Sphere");
            inventory.setStack(8, named(Items.PLAYER_HEAD.getDefaultStack(), "Сфера другая"));
            key(client, GLFW.GLFW_KEY_KP_7, GLFW.GLFW_PRESS);
            check(inventory.selectedSlot == 8, "Same-kind pairs select another hotbar slot");
            key(client, GLFW.GLFW_KEY_KP_7, GLFW.GLFW_PRESS);
            check(inventory.selectedSlot == 0, "Hotbar selection wraps without touching inventory slots");

            inventory.clear();
            inventory.setStack(0, new ItemStack(Items.ELYTRA));
            inventory.setStack(8, new ItemStack(Items.DIAMOND_CHESTPLATE));
            inventory.setStack(20, new ItemStack(Items.NETHERITE_CHESTPLATE));
            inventory.setStack(38, new ItemStack(Items.IRON_CHESTPLATE));
            inventory.setStack(40, new ItemStack(Items.TOTEM_OF_UNDYING));
            inventory.selectedSlot = 0;
            contents = snapshot(client);
            key(client, GLFW.GLFW_KEY_KP_8, GLFW.GLFW_PRESS);
            check(inventory.selectedSlot == 8, "Elytra key selects a hotbar chestplate without equipping it");
            unchanged(client, contents);
            key(client, GLFW.GLFW_KEY_KP_8, GLFW.GLFW_REPEAT);
            key(client, GLFW.GLFW_KEY_KP_8, GLFW.GLFW_RELEASE);
            check(inventory.selectedSlot == 8, "Held/released elytra keys cannot cycle slots");
            key(client, GLFW.GLFW_KEY_KP_8, GLFW.GLFW_PRESS);
            check(inventory.selectedSlot == 0, "Elytra selection returns to the existing hotbar elytra");
            inventory.setStack(8, ItemStack.EMPTY);
            contents = snapshot(client);
            key(client, GLFW.GLFW_KEY_KP_8, GLFW.GLFW_PRESS);
            check(inventory.selectedSlot == 0, "Inventory and equipped chestplates are ignored");
            unchanged(client, contents);
            inventory.setStack(8, new ItemStack(Items.DIAMOND_CHESTPLATE));
            client.setScreen(new InventoryScreen(client.player));
            key(client, GLFW.GLFW_KEY_KP_8, GLFW.GLFW_PRESS);
            check(inventory.selectedSlot == 0, "Elytra selection cannot run while a GUI is open");
            client.setScreen(null);

            notifier.setStateSilent(true);
            notifier.playSound.setValue(false);
            check(notifier.settings().stream().noneMatch(setting -> setting.getName().equals("Auto Switch")
                    || setting.getName().equals("Swap Slot")), "Removed ToolSave settings cannot be re-enabled");
            ItemStack pickaxe = new ItemStack(Items.WOODEN_PICKAXE);
            pickaxe.setDamage(pickaxe.getMaxDamage() - 1);
            inventory.setStack(0, pickaxe);
            inventory.setStack(1, new ItemStack(Items.DIAMOND_PICKAXE));
            inventory.selectedSlot = 0;
            contents = snapshot(client);
            notifier.onAttackBlock();
            notifier.onAttackBlock();
            check(inventory.selectedSlot == 0 && inventory.getStack(0).getDamage() == pickaxe.getMaxDamage() - 1,
                    "Low durability only warns without switching, repairing or moving the tool");
            unchanged(client, contents);
            var position = client.player.getBlockPos().add(0, 0, 2);
            var oldBlock = client.world.getBlockState(position);
            try {
                client.world.setBlockState(position, Blocks.STONE.getDefaultState());
                check(client.interactionManager.attackBlock(position, Direction.UP), "A low-durability pickaxe does not block mining");
                check(client.world.getBlockState(position).isAir(), "The normal creative mining action completes");
                check(inventory.selectedSlot == 0, "The mining hook does not switch to the spare tool");
            } finally {
                client.world.setBlockState(position, oldBlock);
            }
        } finally {
            client.setScreen(null);
            for (int slot = 0; slot < previous.size(); slot++) inventory.setStack(slot, previous.get(slot));
            inventory.selectedSlot = previousSlot;
            swap.swapType.setSelected(pair);
            swap.keybind.setKey(swapKey);
            elytra.keybind.setKey(elytraKey);
            swap.setStateSilent(swapEnabled);
            elytra.setStateSilent(elytraEnabled);
            notifier.playSound.setValue(sound);
            notifier.setStateSilent(notifierEnabled);
        }
    }

    private static ItemStack named(ItemStack stack, String name) {
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(name));
        return stack;
    }

    private static List<ItemStack> snapshot(MinecraftClient client) {
        List<ItemStack> result = new ArrayList<>();
        for (int slot = 0; slot < client.player.getInventory().size(); slot++)
            result.add(client.player.getInventory().getStack(slot).copy());
        return result;
    }

    private static void unchanged(MinecraftClient client, List<ItemStack> expected) {
        var inventory = client.player.getInventory();
        check(inventory.size() == expected.size(), "Inventory size stays unchanged");
        for (int slot = 0; slot < expected.size(); slot++) {
            ItemStack actual = inventory.getStack(slot), before = expected.get(slot);
            check(actual.getCount() == before.getCount() && ItemStack.areItemsAndComponentsEqual(actual, before),
                    "Stack " + slot + " stays unchanged, including armor and offhand");
        }
    }

    private static void key(MinecraftClient client, int key, int action) {
        try {
            Method method = client.keyboard.getClass().getDeclaredMethod("onKey", long.class, int.class, int.class, int.class, int.class);
            method.setAccessible(true);
            method.invoke(client.keyboard, client.getWindow().getHandle(), key, 0, action, 0);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Cannot exercise the real keyboard handler", exception);
        }
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
