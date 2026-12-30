package vorga.phazeclient.implement.features.modules.hud;

import com.sun.management.ThreadMXBean;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.BuiltinRegistries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.Text;
import net.minecraft.world.World;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.joml.Vector3f;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class InventoryHudItemsChecks {
    private static int checks;
    private static RegistryWrapper.WrapperLookup registries;

    public static void main(String[] args) throws Exception {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        emptyAndHotbarOnly();
        identicalAndDistinctFullInventories();
        mutationsAndDisconnects();
        enchantmentsAndModelComponents();
        cooldownAndDurability();
        overlayGroupsFollowLeaderChanges();
        randomMutationsMatchUncachedValues();
        deferredStateOwnershipAndBoundaries();
        actualSubmissionBudgetsAndPendingStates();
        steadyAllocationBudgets();
        System.out.println("Inventory HUD item checks passed: " + checks);
    }

    private static void emptyAndHotbarOnly() {
        InventoryHudItems items = new InventoryHudItems();
        List<ItemStack> main = emptyMain();
        items.refresh(main);
        items.refreshOverlays(null);
        check(items.occupiedCount == 0 && items.uniqueCount == 0 && items.snapshotCopies == 0,
                "empty inventory allocates no value snapshots and has no item work");
        for (int i = 0; i < 9; i++) main.set(i, new ItemStack(Items.DIAMOND, 64));
        items.refresh(main);
        check(items.occupiedCount == 0 && items.revision == 0, "the HUD excludes all nine hotbar slots");
        main.set(9, new ItemStack(Items.STONE));
        main.set(35, new ItemStack(Items.DIAMOND));
        items.refresh(main);
        check(items.occupiedCount == 2 && items.occupiedSlots[0] == 0 && items.occupiedSlots[1] == 26,
                "storage slots 9 and 35 retain the top-left and bottom-right positions");
        check(items.stacks[0] == main.get(9) && items.stacks[26] == main.get(35),
                "overlay submission keeps the current live stack references");
    }

    private static void identicalAndDistinctFullInventories() {
        InventoryHudItems items = new InventoryHudItems();
        List<ItemStack> main = fullMain(new ItemStack(Items.STONE, 64));
        items.refresh(main);
        check(items.occupiedCount == 27 && items.uniqueCount == 1 && items.snapshotCopies == 1,
                "36 identical stacks require 27 HUD icons but only one immutable signature/model group");
        String count = items.counts[0];
        check("64".equals(count) && items.counts[26] == count, "identical badges share one prepared label");
        long revision = items.revision;
        for (int frame = 0; frame < 100; frame++) items.refresh(main);
        check(items.revision == revision && items.snapshotCopies == 1,
                "unchanged frames do not regroup or clone full inventories");
        for (int i = 9; i < 36; i++) main.set(i, main.get(i).copy());
        items.refresh(main);
        check(items.revision == revision && items.snapshotCopies == 1 && items.counts[26] == count,
                "equal replacement stacks update live references without invalidating value groups");
        for (int i = 9; i < 36; i++) main.get(i).set(DataComponentTypes.CUSTOM_NAME, Text.literal("slot-" + i));
        items.refresh(main);
        check(items.uniqueCount == 27 && items.snapshotCopies == 28,
                "different component sets never share a model even with identical item/count");
        for (int i = 0; i < 27; i++) check(items.modelSlots[i] == i, "all distinct slots keep independent groups");
    }

    private static void mutationsAndDisconnects() {
        InventoryHudItems items = new InventoryHudItems();
        List<ItemStack> main = fullMain(new ItemStack(Items.STONE, 64));
        items.refresh(main);
        long revision = items.revision;
        main.get(9).setCount(17);
        items.refresh(main);
        check(items.revision == revision + 1 && items.uniqueCount == 2 && items.stacks[0].getCount() == 17,
                "in-place count changes are visible without waiting for a game tick");
        check(items.modelSlots[0] == 0 && items.modelSlots[1] == 1 && items.modelSlots[26] == 1,
                "changing a group leader promotes a correct new leader for the unchanged siblings");
        main.set(9, ItemStack.EMPTY);
        main.set(10, new ItemStack(Items.DIAMOND));
        items.refresh(main);
        check(items.occupiedCount == 26 && items.stacks[0].isEmpty() && items.stacks[1].isOf(Items.DIAMOND),
                "same-tick removal and replacement cannot leave missing or stale icons");
        items.refresh(null);
        items.refreshOverlays(null);
        check(items.occupiedCount == 0 && items.uniqueCount == 0,
                "a disconnect clears the previous player's contents without a tick change");
        for (int i = 0; i < 27; i++) check(items.stacks[i].isEmpty() && !items.overlays[i]
                && items.modelSlots[i] == -1 && items.names[i] == null && items.counts[i] == null,
                "disconnect releases old stack/name/overlay state");
        List<ItemStack> otherPlayer = emptyMain();
        otherPlayer.set(35, new ItemStack(Items.APPLE, 2));
        items.refresh(otherPlayer);
        check(items.occupiedCount == 1 && items.occupiedSlots[0] == 26 && items.stacks[26].isOf(Items.APPLE),
                "another player/inventory is immediately observed even if the HUD tick is unchanged");
        items.refresh(List.of());
        check(items.occupiedCount == 0, "short synthetic inventories are safe and clear absent slots");
    }

    private static void enchantmentsAndModelComponents() {
        InventoryHudItems items = new InventoryHudItems();
        List<ItemStack> main = fullMain(new ItemStack(Items.DIAMOND_SWORD));
        registries = BuiltinRegistries.createWrapperLookup();
        var enchantments = registries.getOrThrow(RegistryKeys.ENCHANTMENT);
        for (int i = 9; i < 36; i++) main.get(i).addEnchantment(enchantments.getOrThrow(Enchantments.SHARPNESS), 3);
        items.refresh(main);
        check(main.get(9).hasEnchantments() && main.get(9).hasGlint() && items.uniqueCount == 1,
                "real enchanted stacks retain glint and form one exact-value group");
        main.get(9).remove(DataComponentTypes.ENCHANTMENTS);
        items.refresh(main);
        check(items.uniqueCount == 2 && !items.stacks[0].hasGlint() && items.stacks[1].hasGlint(),
                "removing enchantments from a live stack invalidates its group immediately");
        main.get(10).set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, false);
        items.refresh(main);
        check(items.uniqueCount == 3 && !items.stacks[1].hasGlint(), "glint overrides participate in group equality");
        main.get(11).set(DataComponentTypes.ITEM_MODEL, net.minecraft.util.Identifier.of("phaze", "cpu_fixture"));
        items.refresh(main);
        check(items.uniqueCount == 4 && items.modelSlots[2] == 2, "item-model components invalidate without resource-cache polling");
    }

    private static void cooldownAndDurability() {
        InventoryHudItems items = new InventoryHudItems();
        List<ItemStack> main = fullMain(new ItemStack(Items.DIAMOND_SWORD));
        ItemCooldownManager cooldowns = new ItemCooldownManager();
        items.refresh(main);
        items.refreshOverlays(cooldowns);
        check(!items.overlays[0] && !items.overlays[26], "an undamaged single item needs no overlay");
        cooldowns.set(main.get(9), 2);
        items.refreshOverlays(cooldowns);
        check(items.overlays[0] && items.overlays[26], "cooldown start is observed with unchanged inventory values");
        long revision = items.revision;
        cooldowns.update();
        cooldowns.update();
        items.refreshOverlays(cooldowns);
        check(!items.overlays[0] && !items.overlays[26] && items.revision == revision,
                "cooldown expiry updates overlays without regrouping/cloning stacks");
        main.get(9).setDamage(87);
        items.refresh(main);
        items.refreshOverlays(cooldowns);
        check(items.overlays[0] && !items.overlays[1] && items.stacks[0].getDamage() == 87,
                "same-object durability updates split the correct model and overlay group");
        main.get(9).setDamage(0);
        items.refresh(main);
        items.refreshOverlays(cooldowns);
        check(!items.overlays[0] && items.uniqueCount == 1, "repairing an item removes its bar and rejoins the equal group");
        main.get(9).setCount(2);
        items.refresh(main);
        items.refreshOverlays(cooldowns);
        check(items.overlays[0] && !items.overlays[1], "count badges update independently of durability and cooldown");
    }

    private static void overlayGroupsFollowLeaderChanges() {
        class CountingCooldowns extends ItemCooldownManager {
            int queries;
            @Override public boolean isCoolingDown(ItemStack stack) {
                queries++;
                return super.isCoolingDown(stack);
            }
        }
        CountingCooldowns cooldowns = new CountingCooldowns();
        InventoryHudItems items = new InventoryHudItems();
        List<ItemStack> main = fullMain(new ItemStack(Items.STONE, 64));
        items.refresh(main);
        items.refreshOverlays(cooldowns);
        check(cooldowns.queries == 0, "count badges require no preliminary cooldown scans");
        for (int slot : new int[]{10, 23, 35}) main.set(slot, new ItemStack(Items.APPLE));
        main.set(17, new ItemStack(Items.DIAMOND_SWORD));
        main.get(17).setDamage(10);
        cooldowns.set(main.get(10), 2);
        items.refresh(main);
        items.refreshOverlays(cooldowns);
        check(cooldowns.queries == 1 && items.overlays[1] && items.overlays[14] && items.overlays[26],
                "only the single apple group needs a live query and it reaches all noncontiguous members");
        main.set(9, new ItemStack(Items.APPLE));
        main.set(10, ItemStack.EMPTY);
        main.set(35, new ItemStack(Items.DIAMOND));
        items.refresh(main);
        items.refreshOverlays(cooldowns);
        check(cooldowns.queries == 3 && items.modelSlots[14] == 0 && items.overlays[0] && items.overlays[14]
                        && !items.overlays[1] && !items.overlays[26],
                "a replaced leader transfers cooldown coverage without leaking to old group members");
        items.refreshOverlays(null);
        check(!items.overlays[0] && !items.overlays[14] && items.overlays[2] && items.overlays[8],
                "removing cooldowns preserves static count and durability overlays");
    }

    private static void randomMutationsMatchUncachedValues() {
        InventoryHudItems items = new InventoryHudItems();
        List<ItemStack> main = emptyMain();
        ItemCooldownManager cooldowns = new ItemCooldownManager();
        Random random = new Random(474506L);
        for (int frame = 0; frame < 400; frame++) {
            int target = 9 + random.nextInt(27);
            switch (random.nextInt(6)) {
                case 0 -> main.set(target, ItemStack.EMPTY);
                case 1 -> main.set(target, new ItemStack(Items.STONE, 1 + random.nextInt(64)));
                case 2 -> main.set(target, new ItemStack(Items.DIAMOND_SWORD));
                case 3 -> { if (!main.get(target).isEmpty()) main.get(target).setCount(1 + random.nextInt(4)); }
                case 4 -> { if (main.get(target).isDamageable()) main.get(target).setDamage(random.nextInt(100)); }
                default -> { if (!main.get(target).isEmpty()) main.get(target).set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, random.nextBoolean()); }
            }
            if (frame % 13 == 0 && !main.get(target).isEmpty()) cooldowns.set(main.get(target), 3);
            cooldowns.update();
            items.refresh(main);
            items.refreshOverlays(cooldowns);
            int count = 0, groups = 0;
            for (int slot = 0; slot < 27; slot++) {
                ItemStack stack = main.get(slot + 9);
                check(items.stacks[slot] == stack || stack.isEmpty() && items.stacks[slot].isEmpty(),
                        "the cached grid agrees with uncached current stack references");
                if (stack.isEmpty()) continue;
                count++;
                int expectedLeader = slot;
                for (int previous = 0; previous < slot; previous++) {
                    if (ItemStack.areEqual(stack, main.get(previous + 9))) { expectedLeader = previous; break; }
                }
                check(items.modelSlots[slot] == expectedLeader, "group leaders match a fresh exact-value scan");
                if (expectedLeader == slot) check(items.modelIndices[slot] == groups++, "dense indices follow submission order");
                check(items.modelIndices[slot] == items.modelIndices[expectedLeader], "duplicates reuse the leader's dense index");
                check(stack.getCount() == 1 ? items.counts[slot] == null : Integer.toString(stack.getCount()).equals(items.counts[slot]),
                        "badge labels track the exact live count");
                check(items.overlays[slot] == (stack.getCount() != 1 || stack.isItemBarVisible()
                                || cooldowns.getCooldownProgress(stack, 0) > 0),
                        "overlay flags agree with the original uncached expression");
            }
            check(items.occupiedCount == count && items.uniqueCount == groups,
                    "occupied and model counts match all 27 current storage slots");
        }
    }

    private static void deferredStateOwnershipAndBoundaries() throws Exception {
        ClassNode module = read(InventoryHud.class);
        MethodNode render = method(module, "renderItems");
        check(calls(render, "update") == 1 && allocations(render, "net/minecraft/client/render/item/ItemRenderState") == 1,
                "each model group resolves into one fresh native immediate state");
        check(calls(render, "draw") == 1 && calls(render, "drawStackOverlay") == 1,
                "native model rendering precedes current count/durability/cooldown overlays");
        check(calls(render, "refreshSnapshotIfStale") == 1 && calls(method(module, "refreshSnapshotIfStale"), "getTicks") == 0,
                "each actual item pass observes current data without tick suppression");
        check(module.fields.stream().noneMatch(f -> f.desc.contains("ItemRenderState") || f.desc.contains("Matrix")
                        || f.desc.contains("Texture") || f.desc.contains("Framebuffer")),
                "no model, pose, texture or framebuffer is retained across invocations");
        ClassNode cache = read(InventoryHudItems.class);
        check(cache.fields.stream().noneMatch(f -> f.desc.contains("render/item") || f.desc.contains("Texture")),
                "persistent inventory snapshots contain only value/group/diagnostic data");
        check(calls(method(cache, "refresh"), "copy") == 1 && calls(method(cache, "refresh"), "areEqual") == 2,
                "component/count comparisons do not repeat before copying");
        check(calls(render, "toString") == 0 && calls(render, "getItemModelManager") == 1
                        && calls(method(cache, "refreshOverlays"), "isCoolingDown") == 1,
                "one model manager and prepared badge strings, with live cooldown queries");
        ClassNode nativeItems = read(NativeInventoryItems.class);
        MethodNode draw = method(nativeItems, "draw");
        check(calls(draw, "render") == 1 && calls(draw, "push") == 1 && calls(draw, "pop") == 2,
                "native model draw owns a balanced transform on normal and exceptional paths");
        check(calls(draw, "enableGuiDepthLighting") == 2, "native lighting is restored on both exit paths");
        boolean submitted = false, counted = false;
        for (AbstractInsnNode instruction : render.instructions) {
            if (instruction instanceof MethodInsnNode call && call.owner.endsWith("NativeInventoryItems") && call.name.equals("draw")) submitted = true;
            if (submitted && instruction instanceof FieldInsnNode field && field.getOpcode() == Opcodes.PUTSTATIC
                    && field.name.equals("submittedItems")) counted = true;
        }
        check(counted, "counters advance only after the real native rendering call");
    }

    private static void steadyAllocationBudgets() {
        if (!(ManagementFactory.getThreadMXBean() instanceof ThreadMXBean bean)
                || !bean.isThreadAllocatedMemorySupported()) return;
        bean.setThreadAllocatedMemoryEnabled(true);
        allocationBudget(bean, "empty", emptyMain());
        allocationBudget(bean, "full-identical", fullMain(new ItemStack(Items.STONE, 64)));
        List<ItemStack> distinct = fullMain(new ItemStack(Items.DIAMOND_SWORD));
        for (int i = 9; i < 36; i++) distinct.get(i).setDamage(i);
        allocationBudget(bean, "full-distinct-damaged", distinct);
    }

    private static void actualSubmissionBudgetsAndPendingStates() throws Exception {
        MinecraftClient client = allocate(MinecraftClient.class);
        ClientPlayerEntity player = allocate(ClientPlayerEntity.class);
        PlayerInventory inventory = new PlayerInventory(player);
        field(PlayerEntity.class, "inventory").set(player, inventory);
        field(PlayerEntity.class, "itemCooldownManager").set(player, new ItemCooldownManager());
        client.player = player;
        CountingModels models = new CountingModels();
        field(MinecraftClient.class, "itemModelManager").set(client, models);
        CountingContext context = new CountingContext(client);
        context.pose.translate(11.25F, 15.5F, 0); context.pose.scale(1.25F, 1.25F, 1);
        InventoryHud module = InventoryHud.getInstance();
        long passes = InventoryHud.getItemRenderPasses(), submitted = InventoryHud.getSubmittedItems(), resolved = InventoryHud.getResolvedItemModels();
        module.renderItems(context, client, 8, 18, true);
        check(models.draws.isEmpty() && models.states.isEmpty() && InventoryHud.getItemRenderPasses() == passes + 1,
                "empty pass resolves and renders zero icons");
        for (int i = 0; i < 36; i++) inventory.setStack(i, new ItemStack(Items.STONE, 64));
        Matrix4f original = new Matrix4f(context.pose.peek().getPositionMatrix());
        module.renderItems(context, client, 8, 18, true);
        check(models.draws.size() == 27 && models.states.size() == 1 && context.overlays.size() == 27,
                "FULL actual native rendering draws27 icons/overlays with one model resolution");
        check(InventoryHud.getLastSubmittedItems() == 27 && InventoryHud.getLastResolvedItemModels() == 1,
                "public counters match actual native calls");
        ItemRenderState first = models.states.getFirst();
        for (int i = 0; i < 27; i++) {
            var draw = models.draws.get(i);
            Matrix4f expected = new Matrix4f(original).translate(16 + i % 9 * 18, 16 + i / 9 * 18, 150)
                    .scale(16, -16, 16).translate(-.5F, -.5F, -.5F);
            check(draw.model == first && draw.pose.equals(expected, .00001F), "native9x3 layout and18px pitch preserve live transform");
        }
        check(original.equals(context.pose.peek().getPositionMatrix()) && context.pose.stack.size() == 1,
                "every immediate item restores its parent pose and stack depth");
        context.pose.peek().getPositionMatrix().identity(); context.overlays.clear();
        module.renderItems(context, client, 8, 18, false);
        check(models.draws.size() == 54 && models.states.size() == 2 && context.overlays.isEmpty(),
                "unchanged animated/resource-sensitive models re-resolve next pass and DrawCounts off is preserved");
        check(models.states.get(1) != first && models.draws.getFirst().pose.equals(new Matrix4f(original)
                        .translate(16,16,150).scale(16,-16,16).translate(-.5F,-.5F,-.5F)),
                "later native calls cannot mutate recorded earlier render states or transforms");
        for (int i = 9; i < 36; i++) inventory.getStack(i).setCount(i);
        module.renderItems(context, client, 8, 18, true);
        check(models.draws.size() == 81 && models.states.size() == 29 && InventoryHud.getLastResolvedItemModels() == 27,
                "27 exact distinct stacks resolve27 independent models");
        check(InventoryHud.getSubmittedItems() == submitted + 81 && InventoryHud.getResolvedItemModels() == resolved + 29,
                "cumulative counters account only for successful real operations");
        CountingModels reloaded = new CountingModels();
        field(MinecraftClient.class, "itemModelManager").set(client, reloaded);
        module.renderItems(context, client, 8, 18, true);
        check(reloaded.states.size() == 27 && reloaded.draws.size() == 27 && models.states.size() == 29,
                "replaced resource model manager is used immediately without mutating previous states");
        inventory.setStack(36, new ItemStack(Items.DIAMOND_BOOTS)); inventory.setStack(40, new ItemStack(Items.TOTEM_OF_UNDYING));
        InventoryHudTestWorkloads.fullMain(inventory, registries);
        module.renderItems(context, client, 8, 18, true);
        check(InventoryHud.getLastSubmittedItems() == InventoryHudTestWorkloads.HUD_ITEMS
                        && InventoryHud.getLastResolvedItemModels() == InventoryHudTestWorkloads.FULL_MODEL_GROUPS,
                "sharedFULL workload draws27 native icons and nine model groups");
        for (int i = 0; i < 36; i++) check(!inventory.getStack(i).isEmpty(), "FULL sets all36 main slots");
        check(inventory.getStack(13).hasEnchantments() && inventory.getStack(13).hasGlint()
                        && inventory.getStack(13).getDamage() == 87 && inventory.getStack(14).getDamage() == 240,
                "FULL preserves real enchantments/glint and precise mutable damage");
        InventoryHudTestWorkloads.emptyMain(inventory); module.renderItems(context, client, 8, 18, true);
        check(InventoryHud.getLastSubmittedItems() == 0 && InventoryHud.getLastResolvedItemModels() == 0,
                "FULL-to-EMPTY stops native rendering immediately within one tick");
        check(inventory.getStack(36).isOf(Items.DIAMOND_BOOTS) && inventory.getStack(40).isOf(Items.TOTEM_OF_UNDYING),
                "workload leaves armor/offhand untouched");
        field(MinecraftClient.class, "textRenderer").set(client, new TextRenderer(null, false) {
            @Override public int getWidth(String text) { return text.length() * 6; }
        });
        inventory.setStack(9, new ItemStack(Items.STONE,64));
        float oldScale = module.getHudScale(); int oldColor = module.textColor.getColor(); boolean oldShadow = module.textShadow.isValue();
        try {
            module.setHudScale(3); module.textColor.setColor(0xFFFF0000); module.textShadow.setValue(false); context.custom = true;
            reloaded.oversized = true;
            for (int gui : new int[]{1,3,2}) {
                float scale = module.getRenderHudScale()/gui;
                context.pose.peek().getPositionMatrix().identity().translate(36,12,0).scale(scale,scale,1);
                Matrix4f parent = new Matrix4f(context.pose.peek().getPositionMatrix());
                module.renderItems(context,client,8,18,true);
                check(parent.m00()*gui == 6 && parent.equals(context.textPose), "3x HUD labels/icons preserve live pose across GUI scales");
                check(InventoryHud.getItemOverflow() == 16, "native baked-quad overflow is measured in unscaled panel units");
            }
            check(context.customLabels == 3, "one styled count per pass without duplicate vanilla count");
            reloaded.oversized = false; module.renderItems(context,client,8,18,false);
            check(InventoryHud.getItemOverflow() == 0 && context.customLabels == 3, "next model reload clears overflow including DrawCounts off");
        } finally { module.setHudScale(oldScale); module.textColor.setColor(oldColor); module.textShadow.setValue(oldShadow); }
        client.player = null; InventoryHud.refreshSnapshotIfStale(client);
        check(java.util.Arrays.stream(InventoryHud.getSnapshotStacks()).allMatch(ItemStack::isEmpty), "disconnect clears legacy snapshots immediately");
    }

    private record NativeDraw(ItemRenderState model, Matrix4f pose) {}
    private static final class CountingModels extends ItemModelManager {
        final List<ItemRenderState> states = new ArrayList<>();
        final List<NativeDraw> draws = new ArrayList<>();
        boolean oversized;
        // Model resolution is supplied by this fixture; the superclass retains non-null method-reference receivers.
        CountingModels() throws Exception { super(allocate(net.minecraft.client.render.model.BakedModelManager.class)); }
        @Override public void update(ItemRenderState state, ItemStack stack, ModelTransformationMode display, boolean left,
                                     World world, net.minecraft.entity.LivingEntity user, int seed) {
            check(display == ModelTransformationMode.GUI && !left && world == null && user instanceof ClientPlayerEntity && seed == 0,
                    "native GUI model arguments retain world/user/display/seed");
            check(state.isEmpty(), "each resolution begins with an empty native model state");
            boolean large = oversized;
            var model = (net.minecraft.client.render.model.BakedModel) java.lang.reflect.Proxy.newProxyInstance(
                    getClass().getClassLoader(), new Class<?>[]{net.minecraft.client.render.model.BakedModel.class}, (proxy, method, args) -> switch(method.getName()) {
                        case "getTransformation" -> net.minecraft.client.render.model.json.ModelTransformation.NONE;
                        case "isSideLit", "hasDepth" -> true;
                        case "getQuads" -> {
                            if (!large || args[1] != null) yield List.of();
                            int[] data = new int[32];
                            for (int i=0;i<4;i++) { data[i*8] = Float.floatToIntBits(i<2?-1:2); data[i*8+1]=Float.floatToIntBits(i%2); }
                            yield List.of(new net.minecraft.client.render.model.BakedQuad(data,-1,net.minecraft.util.math.Direction.UP,null,false,0));
                        }
                        default -> method.getReturnType() == boolean.class ? false : null;
                    });
            state.newLayer().setSpecialModel(new net.minecraft.client.render.item.model.special.SpecialModelRenderer<Object>() {
                public Object getData(ItemStack value) { return null; }
                public void render(Object data, ModelTransformationMode mode, MatrixStack pose, net.minecraft.client.render.VertexConsumerProvider buffers,
                                   int light, int overlay, boolean glint) {
                    check(light == 15728880, "native icons remain fullbright");
                    draws.add(new NativeDraw(state,new Matrix4f(pose.peek().getPositionMatrix())));
                }
            },null,model);
            states.add(state);
        }
    }
    private static final class CountingContext extends DrawContext {
        final MatrixStack pose = new MatrixStack();
        final List<ItemStack> overlays = new ArrayList<>();
        boolean custom; int customLabels; Matrix4f textPose;
        CountingContext(MinecraftClient client) { super(client,null); }
        @Override public MatrixStack getMatrices() { return pose; }
        @Override public void draw() { }
        @Override public void drawStackOverlay(TextRenderer renderer,ItemStack stack,int x,int y,String count) {
            check(custom ? "".equals(count) : stack.getCount()==1 ? count==null : Integer.toString(stack.getCount()).equals(count),
                    "native overlays receive current badge and suppress singles"); overlays.add(stack);
        }
        @Override public int drawText(TextRenderer renderer,String text,int x,int y,int color,boolean shadow) {
            check(custom && text.equals("64") && x==13 && y==17 && color==0xFFFF0000 && !shadow,
                    "custom label style and local right-aligned baseline preserved");
            customLabels++; textPose = new Matrix4f(pose.peek().getPositionMatrix()); return 0;
        }
    }

    private static Field field(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static <T> T allocate(Class<T> type) throws Exception {
        Class<?> unsafeType = Class.forName("sun.misc.Unsafe");
        Object unsafe = field(unsafeType, "theUnsafe").get(null);
        return type.cast(unsafeType.getMethod("allocateInstance", Class.class).invoke(unsafe, type));
    }

    private static void allocationBudget(ThreadMXBean bean, String label, List<ItemStack> main) {
        InventoryHudItems items = new InventoryHudItems();
        ItemCooldownManager cooldowns = new ItemCooldownManager();
        for (int i = 0; i < 20_000; i++) { items.refresh(main); items.refreshOverlays(cooldowns); }
        long copies = items.snapshotCopies;
        long revision = items.revision;
        long thread = Thread.currentThread().threadId();
        int iterations = 40_000;
        long allocatedBefore = bean.getThreadAllocatedBytes(thread);
        long start = System.nanoTime();
        for (int i = 0; i < iterations; i++) { items.refresh(main); items.refreshOverlays(cooldowns); }
        long elapsed = System.nanoTime() - start;
        long allocated = bean.getThreadAllocatedBytes(thread) - allocatedBefore;
        check(items.snapshotCopies == copies && items.revision == revision,
                "steady " + label + " never clones or rebuilds signatures");
        check(allocated <= 4096, "steady " + label + " refresh/overlay checks have no per-frame allocation: " + allocated);
        System.out.println("Inventory HUD CPU budget " + label + ": " + allocated + " bytes / " + iterations
                + " refreshes; " + elapsed / iterations + " ns/refresh; copies=" + copies);
    }

    private static List<ItemStack> emptyMain() {
        return new ArrayList<>(Collections.nCopies(36, ItemStack.EMPTY));
    }

    private static List<ItemStack> fullMain(ItemStack template) {
        List<ItemStack> main = emptyMain();
        for (int i = 0; i < 36; i++) main.set(i, template.copy());
        return main;
    }

    private static ClassNode read(Class<?> type) throws Exception {
        try (InputStream input = type.getResourceAsStream("/" + type.getName().replace('.', '/') + ".class")) {
            if (input == null) throw new AssertionError("Missing class: " + type.getName());
            ClassNode node = new ClassNode();
            new ClassReader(input).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        }
    }

    private static MethodNode method(ClassNode type, String name) {
        return type.methods.stream().filter(value -> value.name.equals(name)).findFirst().orElseThrow();
    }

    private static long calls(MethodNode method, String name) {
        long count = 0;
        for (AbstractInsnNode instruction : method.instructions) if (instruction instanceof MethodInsnNode call && call.name.equals(name)) count++;
        return count;
    }

    private static long allocations(MethodNode method, String name) {
        long count = 0;
        for (AbstractInsnNode instruction : method.instructions) if (instruction instanceof TypeInsnNode type
                && type.getOpcode() == Opcodes.NEW && type.desc.equals(name)) count++;
        return count;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
