package vorga.phazeclient.implement.features.modules.feedback;
import vorga.phazeclient.implement.features.modules.inventory.PickaxeNotifier;
import vorga.phazeclient.implement.features.modules.chat.ItemPickupLogger;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.screen.world.WorldCreator;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.WrittenBookContentComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.resource.ResourceType;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.RawFilteredPair;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;
import net.minecraft.util.Language;
import net.minecraft.util.Rarity;
import net.minecraft.world.Difficulty;
import vorga.phazeclient.base.util.Lang;
import vorga.phazeclient.implement.features.modules.client.Theme;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class NotificationLocalizationClientTest implements FabricClientGameTest {
    private static final String HELMET_KEY = "item.minecraft.golden_helmet";
    private static final String EN_HELMET = "Golden Helmet";
    private static final String RU_HELMET = "Золотой шлем";
    private static int checks;

    @Override public void runTest(ClientGameTestContext context) {
        context.waitFor(client -> client.getOverlay() == null);
        LocaleState previous = context.computeOnClient(client -> {
            Path run = client.runDirectory.toPath().toAbsolutePath().normalize();
            check(System.getProperty("fabric.client.gametest") != null
                            && run.getParent() != null && run.getParent().getFileName().equals(Path.of("build")),
                    "notification tests run in an isolated build directory");
            return new LocaleState(Theme.getInstance().language.getSelected(), Lang.getActive(),
                    client.getLanguageManager().getLanguage(), client.options.language,
                    List.copyOf(client.getResourcePackManager().getEnabledIds()));
        });
        Path[] fixture = {null};
        try {
            try (var world = context.worldBuilder().adjustSettings(creator -> {
                creator.setWorldName("Phaze Notification Localization Test");
                creator.setGameMode(WorldCreator.Mode.CREATIVE);
                creator.setDifficulty(Difficulty.PEACEFUL);
            }).create()) {
                context.waitFor(client -> client.player != null && client.world != null);
                context.runOnClient(client -> client.setScreen(null));
                context.waitFor(client -> !client.isPaused());
                for (String minecraftLocale : new String[]{"en_us", "ru_ru"}) {
                    setMinecraftLanguage(context, minecraftLocale);
                    context.runOnClient(client -> {
                        String phazeLocale = minecraftLocale.equals("en_us") ? Lang.RU : Lang.EN;
                        selectPhazeLanguage(phazeLocale);
                        String expected = phazeLocale.equals(Lang.RU) ? RU_HELMET : EN_HELMET;
                        helperNames(client, expected);
                        emittedMessages(client, expected);
                        selectPhazeLanguage(phazeLocale.equals(Lang.RU) ? Lang.EN : Lang.RU);
                        equal(Lang.itemName(new ItemStack(Items.GOLDEN_HELMET)).getString(),
                                phazeLocale.equals(Lang.RU) ? EN_HELMET : RU_HELMET,
                                "Phaze language switches immediately without changing Minecraft");
                        selectPhazeLanguage(phazeLocale);
                        equal(Lang.itemName(new ItemStack(Items.GOLDEN_HELMET)).getString(), expected,
                                "switching back does not leave the other Phaze locale cached");
                    });
                }
            }
            fixture[0] = context.computeOnClient(client -> createPack(client.getResourcePackDir()));
            warmedResourceReload(context, fixture[0], previous.enabledPacks());
        } finally {
            try {
                context.runOnClient(client -> {
                    client.getResourcePackManager().setEnabledProfiles(previous.enabledPacks());
                    client.getLanguageManager().setLanguage(previous.minecraftLocale());
                    client.options.language = previous.optionLocale();
                    Theme.getInstance().language.setSelected(previous.phazeLocale());
                    Theme.getInstance().syncLanguage();
                });
                reloadResources(context);
                context.runOnClient(client -> Lang.setActive(previous.activeLocale()));
            } finally {
                if (fixture[0] != null) {
                    deletePack(fixture[0]);
                    context.runOnClient(client -> client.getResourcePackManager().scanPacks());
                }
            }
        }
        System.out.println("Notification localization client checks passed: " + checks);
    }

    private static void helperNames(MinecraftClient client, String expectedHelmet) {
        Language minecraftLanguage = Language.getInstance();
        String nativeHelmet = new ItemStack(Items.GOLDEN_HELMET).getName().getString();
        String minecraftLocale = client.getLanguageManager().getLanguage();
        equal(nativeHelmet, minecraftLocale.equals("en_us") ? EN_HELMET : RU_HELMET,
                "the real Minecraft translation is loaded for " + minecraftLocale);
        check(!nativeHelmet.equals(expectedHelmet), "the helper is tested against an opposite Minecraft locale");

        ItemStack helmet = new ItemStack(Items.GOLDEN_HELMET);
        ItemStack before = helmet.copy();
        Text name = Lang.itemName(helmet);
        equal(name.getString(), expectedHelmet, "vanilla golden helmet follows Phaze");
        colors(name, expectedHelmet, helmet.getRarity().getFormatting(), "ordinary name retains its native color");
        plainStyle(name, expectedHelmet, "ordinary name has no chat-prefix bold or custom-name italics");
        unchanged(helmet, before, "translating an ordinary name leaves the item unchanged");

        ItemStack rareHelmet = helmet.copy();
        rareHelmet.set(DataComponentTypes.RARITY, Rarity.EPIC);
        Text rareName = Lang.itemName(rareHelmet);
        equal(rareName.getString(), expectedHelmet, "rarity does not change localization");
        colors(rareName, expectedHelmet, Rarity.EPIC.getFormatting(), "rarity color survives localization");

        Text custom = customName();
        ItemStack renamed = helmet.copy();
        renamed.set(DataComponentTypes.CUSTOM_NAME, custom);
        before = renamed.copy();
        Text customBefore = snapshotText(custom), nativeBefore = snapshotText(renamed.getFormattedName());
        Text result = Lang.itemName(renamed);
        customText(result, customBefore, nativeBefore, "custom item helper");
        unchanged(renamed, before, "custom Text and all item components remain unchanged");
        for (String literal : new String[]{EN_HELMET, RU_HELMET, "Phaze Client", "[Phaze]"}) {
            renamed.set(DataComponentTypes.CUSTOM_NAME, Text.literal(literal));
            equal(Lang.itemName(renamed).getString(), literal, "literal custom name is never translated: " + literal);
        }
        Text itemComponentName = Text.literal("Серверный шлем / Server Helmet")
                .setStyle(Style.EMPTY.withColor(0x35D7A1).withItalic(false))
                .append(Text.literal(" ★").formatted(Formatting.GOLD));
        ItemStack serverNamed = helmet.copy();
        serverNamed.set(DataComponentTypes.ITEM_NAME, itemComponentName);
        customBefore = snapshotText(itemComponentName);
        nativeBefore = snapshotText(serverNamed.getFormattedName());
        customText(Lang.itemName(serverNamed), customBefore, nativeBefore,
                "server-provided ITEM_NAME");

        Text translatableCustom = Text.translatable(HELMET_KEY)
                .setStyle(Style.EMPTY.withColor(0x4499EE).withItalic(false))
                .append(Text.literal(" / custom").formatted(Formatting.GREEN));
        renamed.set(DataComponentTypes.CUSTOM_NAME, translatableCustom);
        customBefore = snapshotText(translatableCustom);
        nativeBefore = snapshotText(renamed.getFormattedName());
        customText(Lang.itemName(renamed), customBefore, nativeBefore,
                "translatable CUSTOM_NAME stays in Minecraft's native language");
        equal(Lang.itemName(renamed).getString(), nativeHelmet + " / custom",
                "a translatable custom name bypasses the Phaze vanilla-name translation");
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        String title = "Phaze Client / Север";
        book.set(DataComponentTypes.WRITTEN_BOOK_CONTENT,
                new WrittenBookContentComponent(RawFilteredPair.of(title), "Notification Test", 0, List.of(), true));
        ItemStack bookBefore = book.copy();
        Text bookName = Lang.itemName(book);
        equal(bookName.getString(), title, "a written-book title is not replaced by the vanilla book label");
        equal(glyphs(bookName), glyphs(book.getFormattedName()), "a written-book title retains native rarity and styling");
        unchanged(book, bookBefore, "resolving a written-book title preserves its content");

        equal(Lang.t("Phaze Client"), "Phaze Client", "the full brand stays unchanged");
        equal(Lang.t("[Phaze]"), "[Phaze]", "the chat brand stays unchanged");
        check(Language.getInstance() == minecraftLanguage, "item lookup does not replace Minecraft's global Language");
        equal(new ItemStack(Items.GOLDEN_HELMET).getName().getString(), nativeHelmet,
                "item lookup leaves vanilla Text localization unchanged");
        equal(I18n.translate(HELMET_KEY), nativeHelmet, "item lookup leaves Minecraft I18n unchanged");
        equal(client.getLanguageManager().getLanguage(), minecraftLocale, "item lookup does not change Minecraft's selection");
        equal(client.options.language, minecraftLocale, "item lookup does not change Minecraft's saved option");
    }

    private static void emittedMessages(MinecraftClient client, String expectedHelmet) {
        ArmorNotifier armor = ArmorNotifier.getInstance();
        PickaxeNotifier pickaxe = PickaxeNotifier.getInstance();
        boolean armorEnabled = armor.isState(), pickaxeEnabled = pickaxe.isState();
        boolean chatNotify = armor.chatNotify.isValue(), repeat = armor.repeat.isValue();
        boolean sound = pickaxe.playSound.isValue(), pauseOnLostFocus = client.options.pauseOnLostFocus;
        float threshold = armor.threshold.getValue(), repetitions = armor.repetitions.getValue();
        float delay = armor.repeatDelay.getValue(), pickaxeThreshold = pickaxe.durabilityThreshold.getValue();
        long lastAlert = ((Number) field(ArmorNotifier.class, "lastAlertMs", armor)).longValue();
        var inventory = client.player.getInventory();
        int selectedSlot = inventory.selectedSlot;
        List<ItemStack> contents = new ArrayList<>();
        for (int slot = 0; slot < inventory.size(); slot++) contents.add(inventory.getStack(slot).copy());
        var previousScreen = client.currentScreen;
        ChatHud chat = client.inGameHud.getChatHud();
        ChatHud.ChatState chatState = chat.toChatState();
        try {
            client.setScreen(null);
            client.options.pauseOnLostFocus = false;
            check(!client.isPaused(), "the live notification fixture is not paused");
            armor.setStateSilent(true);
            armor.chatNotify.setValue(true);
            armor.repeat.setValue(true);
            armor.threshold.setValue(5);
            armor.repetitions.setValue(2);
            armor.repeatDelay.setValue(3);
            check(armor.isEnabled(), "Armor Notifier is enabled in the isolated world");

            ItemStack helmet = new ItemStack(Items.GOLDEN_HELMET);
            armorSequence(client, armor, helmet, expectedHelmet, null, true);
            helmet = new ItemStack(Items.GOLDEN_HELMET);
            Text custom = customName();
            helmet.set(DataComponentTypes.CUSTOM_NAME, custom);
            armorSequence(client, armor, helmet, custom.getString(), custom, true);
            helmet = new ItemStack(Items.GOLDEN_HELMET);
            helmet.set(DataComponentTypes.RARITY, Rarity.EPIC);
            armorSequence(client, armor, helmet, expectedHelmet, null, false);

            armor.setStateSilent(false);
            armor.deactivate();
            inventory.clear();
            pickaxe.setStateSilent(true);
            pickaxe.deactivate();
            pickaxe.playSound.setValue(false);
            pickaxe.durabilityThreshold.setValue(50);
            check(pickaxe.isEnabled(), "Pickaxe Notifier is enabled in the isolated world");
            for (boolean named : new boolean[]{false, true}) {
                ItemStack tool = new ItemStack(Items.WOODEN_PICKAXE);
                tool.setDamage(tool.getMaxDamage() - 7);
                if (named) tool.set(DataComponentTypes.CUSTOM_NAME, customName());
                ItemStack toolBefore = tool.copy();
                Text customBefore = named ? snapshotText(tool.getName()) : null;
                Text nativeBefore = snapshotText(tool.getFormattedName());
                inventory.setStack(0, tool);
                inventory.setStack(1, new ItemStack(Items.DIAMOND_PICKAXE));
                inventory.selectedSlot = 0;
                pickaxe.deactivate();
                chat.clear(false);
                pickaxe.onAttackBlock();
                check(messages(chat).size() == 1, "one low-durability chat message is emitted");
                Text line = messages(chat).getFirst().content();
                String body = brandedBody(line);
                boolean russian = Lang.RU.equals(Lang.getActive());
                String toolName = named ? tool.getName().getString() : russian ? "Деревянная кирка" : "Wooden Pickaxe";
                check(body.startsWith(toolName), "the pickaxe's complete native/custom name is included");
                String warning = body.substring(toolName.length());
                check(warning.contains("7"), "the remaining-use count survives localization");
                check(hasCyrillic(warning) == russian, "pickaxe warning follows Phaze, not Minecraft: " + warning);
                if (russian) {
                    check(!warning.contains("durability") && !warning.contains(" left"), "the complete pickaxe warning is Russian");
                } else {
                    check(warning.contains("durability") && warning.contains("left"), "the complete pickaxe warning is English");
                }
                colors(line, russian ? "низкая прочность" : "durability is low", Formatting.RED, "pickaxe warning keeps its red color");
                colors(line, russian ? "(осталось использований: 7)" : "(7 uses left)", Formatting.GOLD, "remaining uses keep their gold color");
                plainStyle(line, warning, "pickaxe suffix never inherits a custom item's font emphasis");
                if (named) customText(line, customBefore, nativeBefore, "pickaxe custom name");
                else {
                    colors(line, toolName, tool.getRarity().getFormatting(), "pickaxe name does not inherit the gold prefix");
                    plainStyle(line, toolName, "pickaxe name does not inherit prefix emphasis");
                }
                pickaxe.onAttackBlock();
                check(messages(chat).size() == 1, "localization preserves the same-stack warning latch");
                check(inventory.selectedSlot == 0 && inventory.getStack(0) == tool
                                && inventory.getStack(1).isOf(Items.DIAMOND_PICKAXE),
                        "warning does not switch slots or replace either pickaxe");
                unchanged(tool, toolBefore, "warning does not repair or alter the pickaxe");
            }
            pickupMessages(client, expectedHelmet);
        } finally {
            armor.setStateSilent(false);
            armor.deactivate();
            pickaxe.setStateSilent(false);
            pickaxe.deactivate();
            for (int slot = 0; slot < contents.size(); slot++) inventory.setStack(slot, contents.get(slot));
            inventory.selectedSlot = selectedSlot;
            armor.chatNotify.setValue(chatNotify);
            armor.repeat.setValue(repeat);
            armor.threshold.setValue(threshold);
            armor.repetitions.setValue(repetitions);
            armor.repeatDelay.setValue(delay);
            setField(ArmorNotifier.class, "lastAlertMs", armor, lastAlert);
            pickaxe.playSound.setValue(sound);
            pickaxe.durabilityThreshold.setValue(pickaxeThreshold);
            armor.setStateSilent(armorEnabled);
            pickaxe.setStateSilent(pickaxeEnabled);
            client.options.pauseOnLostFocus = pauseOnLostFocus;
            chat.restoreChatState(chatState);
            client.setScreen(previousScreen);
        }
    }

    private static void armorSequence(MinecraftClient client, ArmorNotifier armor, ItemStack helmet,
                                      String expectedName, Text custom, boolean switchBeforeBreak) {
        String originalLocale = Lang.getActive();
        armor.deactivate();
        setField(ArmorNotifier.class, "lastAlertMs", armor, 0L);
        client.player.getInventory().clear();
        helmet.setDamage(helmet.getMaxDamage() - 1);
        client.player.equipStack(EquipmentSlot.HEAD, helmet);
        Text nativeName = snapshotText(helmet.getFormattedName());
        custom = custom == null ? null : snapshotText(custom);
        ItemStack before = helmet.copy();
        ChatHud chat = client.inGameHud.getChatHud();
        chat.clear(false);
        armorTick(armor, client);
        check(messages(chat).size() == 1, "armor threshold emits exactly one warning");
        Text first = messages(chat).getFirst().content();
        armorMessage(first, expectedName, helmet, custom, nativeName, false);
        unchanged(helmet, before, "threshold warning leaves the helmet unchanged");

        setField(ArmorNotifier.class, "nextRepeatMs", armor, 0L);
        armorTick(armor, client);
        check(messages(chat).size() == 2, "the scheduled armor reminder still fires");
        Text reminder = messages(chat).getFirst().content();
        armorMessage(reminder, expectedName, helmet, custom, nativeName, false);
        equal(reminder.getString(), first.getString(), "repeat retains the complete localized warning");

        if (switchBeforeBreak) selectPhazeLanguage(originalLocale.equals(Lang.RU) ? Lang.EN : Lang.RU);
        client.player.equipStack(EquipmentSlot.HEAD, ItemStack.EMPTY);
        setField(ArmorNotifier.class, "nextRepeatMs", armor, 0L);
        armorTick(armor, client);
        check(messages(chat).size() == 3, "break emits once without an extra pending reminder");
        String breakName = custom == null ? Lang.RU.equals(Lang.getActive()) ? RU_HELMET : EN_HELMET : expectedName;
        armorMessage(messages(chat).getFirst().content(), breakName, helmet, custom, nativeName, true);
        setField(ArmorNotifier.class, "nextRepeatMs", armor, 0L);
        armorTick(armor, client);
        check(messages(chat).size() == 3, "an already-broken item is not announced or reminded again");
        unchanged(helmet, before, "notification composition never mutates the removed item");
        armor.deactivate();
        selectPhazeLanguage(originalLocale);
    }

    private static void armorMessage(Text line, String name, ItemStack stack, Text custom, Text nativeName, boolean broken) {
        String body = brandedBody(line);
        check(body.startsWith(name), "armor warning retains the exact item name: " + body);
        String suffix = body.substring(name.length()).strip();
        if (Lang.RU.equals(Lang.getActive())) {
            equal(suffix, broken ? "сломался!" : "почти сломался!", "the helmet warning/break verb follows Russian Phaze");
        } else {
            equal(suffix, broken ? "broke!" : "is about to break!", "the armor verb follows English Phaze");
        }
        colors(line, suffix, broken ? Formatting.RED : Formatting.WHITE, "the existing warning/break color is retained");
        plainStyle(line, suffix, "the armor suffix does not inherit prefix/custom bold, italics or underline");
        if (custom == null) {
            colors(line, name, stack.getRarity().getFormatting(), "native item color survives the chat prefix and break suffix");
            plainStyle(line, name, "the vanilla armor name does not inherit the aqua prefix's bold style");
        } else {
            customText(line, custom, nativeName, broken ? "cached break name" : "live/repeated armor name");
        }
    }

    private static void pickupMessages(MinecraftClient client, String expectedHelmet) {
        ItemPickupLogger pickup = ItemPickupLogger.getInstance();
        boolean enabled = pickup.isState(), onlyRare = pickup.onlyRare.isValue();
        ChatHud chat = client.inGameHud.getChatHud();
        try {
            pickup.setStateSilent(true);
            pickup.onlyRare.setValue(false);
            check(pickup.isEnabled(), "Item Pickup Logger is enabled in the isolated world");
            for (boolean named : new boolean[]{false, true}) {
                ItemStack helmet = new ItemStack(Items.GOLDEN_HELMET);
                if (named) helmet.set(DataComponentTypes.CUSTOM_NAME, customName());
                ItemStack before = helmet.copy();
                Text customBefore = named ? snapshotText(helmet.getName()) : null;
                Text nativeBefore = snapshotText(helmet.getFormattedName());
                chat.clear(false);
                pickup.onPickup(helmet, 11);
                check(messages(chat).size() == 1, "the actual pickup callback emits one chat line");
                Text line = messages(chat).getFirst().content();
                String prefix = Lang.RU.equals(Lang.getActive()) ? "Подобрано · " : "Pickup · ";
                String name = named ? helmet.getName().getString() : expectedHelmet;
                equal(brandedBody(line), prefix + name + " x11", "pickup phrase, item name and count follow their respective sources");
                colors(line, prefix, Formatting.GRAY, "pickup phrase keeps its gray color");
                colors(line, " x11", Formatting.GRAY, "pickup count keeps its gray color");
                plainStyle(line, " x11", "pickup count does not inherit custom name emphasis");
                if (named) customText(line, customBefore, nativeBefore, "pickup custom name");
                else {
                    colors(line, name, helmet.getRarity().getFormatting(), "pickup item name does not inherit the gray pickup phrase");
                    plainStyle(line, name, "pickup vanilla name keeps its native emphasis");
                }
                unchanged(helmet, before, "pickup logging leaves the stack and all custom components unchanged");
            }
            pickup.onlyRare.setValue(true);
            chat.clear(false);
            pickup.onPickup(new ItemStack(Items.GOLDEN_HELMET), 11);
            check(messages(chat).isEmpty(), "localization preserves the common-item rarity filter");
            ItemStack rare = new ItemStack(Items.GOLDEN_HELMET);
            rare.set(DataComponentTypes.RARITY, Rarity.EPIC);
            pickup.onPickup(rare, 11);
            check(messages(chat).size() == 1, "the rarity filter still allows epic items");
            colors(messages(chat).getFirst().content(), expectedHelmet, Rarity.EPIC.getFormatting(), "pickup retains native epic item color");
        } finally {
            pickup.onlyRare.setValue(onlyRare);
            pickup.setStateSilent(enabled);
        }
    }

    private static Text customName() {
        return Text.literal("Phaze Client ").setStyle(Style.EMPTY.withColor(0x35D7A1)
                        .withBold(false).withItalic(false).withUnderline(false).withStrikethrough(false)
                        .withObfuscated(false).withFont(Style.DEFAULT_FONT_ID).withShadowColor(0xFF102030)
                        .withInsertion("native-item-name"))
                .append(Text.literal("Север").setStyle(Style.EMPTY.withColor(0xEFA532).withBold(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/native-name"))))
                .append(Text.empty().append(Text.literal(" / ").formatted(Formatting.GRAY))
                        .append(Text.translatable(HELMET_KEY).formatted(Formatting.LIGHT_PURPLE, Formatting.UNDERLINE))
                        .append(Text.literal(" ✦").formatted(Formatting.BLUE, Formatting.ITALIC)));
    }

    private static Text snapshotText(Text text) {
        var copy = text.copyContentOnly().setStyle(text.getStyle());
        for (Text sibling : text.getSiblings()) copy.append(snapshotText(sibling));
        return copy;
    }

    private static void customText(Text actual, Text custom, Text nativeName, String message) {
        check(containsNativeTree(actual, custom), message + ": original content, sibling tree, and direct styles are preserved");
        List<Glyph> actualGlyphs = glyphs(actual), expectedGlyphs = glyphs(nativeName);
        String plain = actual.getString(), name = nativeName.getString();
        int offset = plain.indexOf(name);
        check(offset >= 0, message + ": literal and native translatable custom parts remain intact");
        int start = plain.codePointCount(0, offset);
        equal(actualGlyphs.subList(start, start + expectedGlyphs.size()), expectedGlyphs,
                message + ": rendered colors, inherited styles, font, insertion and click event remain native");
    }

    private static boolean containsNativeTree(Text actual, Text expected) {
        if (actual.getContent().equals(expected.getContent()) && actual.getStyle().equals(expected.getStyle())
                && actual.getSiblings().size() >= expected.getSiblings().size()) {
            boolean same = true;
            for (int index = 0; index < expected.getSiblings().size(); index++) {
                same &= actual.getSiblings().get(index).equals(expected.getSiblings().get(index));
            }
            if (same) return true;
        }
        return actual.getSiblings().stream().anyMatch(sibling -> containsNativeTree(sibling, expected));
    }

    private static String brandedBody(Text line) {
        String plain = line.getString();
        String prefix = "Phaze Client · ";
        check(plain.startsWith(prefix), "notification keeps the literal Phaze Client brand and separator: " + plain);
        int[] gradient = {0x6EF7A5, 0x65EF9F, 0x5CE899, 0x54E194, 0x4BDA8E, 0x42D389, 0x3ACC83, 0x31C57E, 0x28BE78, 0x20B773, 0x17B06D, 0x0FA968};
        List<Glyph> brand = glyphs(line).subList(0, gradient.length);
        for (int index = 0; index < gradient.length; index++) {
            Style style = brand.get(index).style();
            check(style.getColor() != null && style.getColor().getRgb() == gradient[index],
                    "the brand retains its exact emerald gradient at glyph " + index);
            check(style.isBold(), "every brand glyph keeps its bold styling");
            check(!style.isItalic() && !style.isUnderlined() && !style.isStrikethrough() && !style.isObfuscated()
                            && style.getFont().equals(Style.DEFAULT_FONT_ID)
                            && style.getClickEvent() == null && style.getInsertion() == null,
                    "the brand has no inherited item emphasis or interaction");
        }
        colors(line, " · ", Formatting.DARK_GRAY, "the brand separator keeps its dark gray color");
        plainStyle(line, " · ", "the separator does not inherit bold or custom item styling");
        return plain.substring(prefix.length());
    }

    private static void colors(Text text, String fragment, Formatting color, String message) {
        String plain = text.getString();
        int offset = plain.indexOf(fragment);
        check(offset >= 0 && !fragment.isEmpty(), message + ": expected text exists");
        int start = plain.codePointCount(0, offset), length = fragment.codePointCount(0, fragment.length());
        List<Glyph> glyphs = glyphs(text);
        TextColor expected = TextColor.fromFormatting(color);
        check(glyphs.subList(start, start + length).stream().allMatch(glyph -> Objects.equals(glyph.style().getColor(), expected)),
                message + ": expected " + color + " for " + fragment);
    }

    private static void plainStyle(Text text, String fragment, String message) {
        String plain = text.getString();
        int offset = plain.indexOf(fragment);
        check(offset >= 0 && !fragment.isEmpty(), message + ": expected text exists");
        int start = plain.codePointCount(0, offset), length = fragment.codePointCount(0, fragment.length());
        check(glyphs(text).subList(start, start + length).stream().allMatch(glyph ->
                        !glyph.style().isBold() && !glyph.style().isItalic() && !glyph.style().isUnderlined()
                                && !glyph.style().isStrikethrough() && !glyph.style().isObfuscated()
                                && glyph.style().getFont().equals(Style.DEFAULT_FONT_ID)
                                && glyph.style().getClickEvent() == null && glyph.style().getInsertion() == null), message);
    }

    private static List<Glyph> glyphs(Text text) {
        List<Glyph> result = new ArrayList<>();
        text.visit((style, fragment) -> {
            fragment.codePoints().forEach(codePoint -> result.add(new Glyph(codePoint, style)));
            return Optional.empty();
        }, Style.EMPTY);
        return result;
    }

    private static void setMinecraftLanguage(ClientGameTestContext context, String locale) {
        context.runOnClient(client -> {
            client.getLanguageManager().setLanguage(locale);
            client.options.language = locale;
            client.getLanguageManager().reload(client.getResourceManager());
            equal(I18n.translate(HELMET_KEY), locale.equals("en_us") ? EN_HELMET : RU_HELMET,
                    "Minecraft's real language resources switch to " + locale);
        });
    }

    private static void selectPhazeLanguage(String locale) {
        Theme.getInstance().language.setSelected(locale);
        equal(Lang.getActive(), locale, "changing the actual Phaze setting applies without a menu render or manual sync");
    }

    private static void warmedResourceReload(ClientGameTestContext context, Path pack, List<String> previousPacks) {
        context.runOnClient(client -> {
            client.getResourcePackManager().scanPacks();
            List<String> enabled = new ArrayList<>(previousPacks);
            String id = "file/" + pack.getFileName();
            check(client.getResourcePackManager().hasProfile(id), "the temporary language pack is discovered");
            enabled.add(id);
            client.getResourcePackManager().setEnabledProfiles(enabled);
        });
        for (String revision : new String[]{"A", "B"}) {
            writePackLanguages(pack, revision);
            reloadResources(context);
            context.runOnClient(client -> {
                for (String locale : new String[]{Lang.EN, Lang.RU, Lang.EN}) {
                    selectPhazeLanguage(locale);
                    String expected = locale.equals(Lang.RU) ? "Тестовый шлем " + revision : "Reload Helmet " + revision;
                    equal(Lang.itemName(new ItemStack(Items.GOLDEN_HELMET)).getString(), expected,
                            "warmed item-name tables reflect resource-pack revision " + revision + " in " + locale);
                    ItemStack custom = new ItemStack(Items.GOLDEN_HELMET);
                    custom.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Phaze Client [Phaze]"));
                    equal(Lang.itemName(custom).getString(), "Phaze Client [Phaze]", "resource reload cannot replace a custom name or brand");
                }
            });
        }
    }

    private static void reloadResources(ClientGameTestContext context) {
        var reload = context.computeOnClient(MinecraftClient::reloadResources);
        context.waitFor(client -> reload.isDone() && client.getOverlay() == null);
        reload.join();
    }

    private static Path createPack(Path directory) {
        try {
            Files.createDirectories(directory);
            Path pack = Files.createTempDirectory(directory, "phaze-notification-localization-");
            int format = SharedConstants.getGameVersion().getResourceVersion(ResourceType.CLIENT_RESOURCES);
            Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"pack_format\":" + format
                    + ",\"description\":\"Temporary notification localization regression fixture\"}}", StandardCharsets.UTF_8);
            writePackLanguages(pack, "A");
            return pack;
        } catch (IOException exception) {
            throw new AssertionError("Cannot create the isolated language-pack fixture", exception);
        }
    }

    private static void writePackLanguages(Path pack, String revision) {
        try {
            Path language = pack.resolve("assets/minecraft/lang");
            Files.createDirectories(language);
            Files.writeString(language.resolve("en_us.json"), "{\"" + HELMET_KEY + "\":\"Reload Helmet " + revision + "\"}", StandardCharsets.UTF_8);
            Files.writeString(language.resolve("ru_ru.json"), "{\"" + HELMET_KEY + "\":\"Тестовый шлем " + revision + "\"}", StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new AssertionError("Cannot update the isolated language-pack fixture", exception);
        }
    }

    private static void deletePack(Path pack) {
        try {
            for (String child : new String[]{"assets/minecraft/lang/en_us.json", "assets/minecraft/lang/ru_ru.json",
                    "assets/minecraft/lang", "assets/minecraft", "assets", "pack.mcmeta"}) {
                Files.deleteIfExists(pack.resolve(child));
            }
            Files.deleteIfExists(pack);
        } catch (IOException exception) {
            throw new AssertionError("Cannot remove the owned notification language-pack fixture", exception);
        }
    }

    @SuppressWarnings("unchecked")
    private static List<ChatHudLine> messages(ChatHud chat) {
        return List.copyOf((List<ChatHudLine>) field(ChatHud.class, "messages", chat));
    }

    private static Object field(Class<?> owner, String name, Object target) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Cannot inspect the real " + owner.getSimpleName() + "." + name, exception);
        }
    }

    private static void setField(Class<?> owner, String name, Object target, Object value) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Cannot advance the real " + owner.getSimpleName() + "." + name, exception);
        }
    }

    private static void armorTick(ArmorNotifier armor, MinecraftClient client) {
        try {
            var tick = ArmorNotifier.class.getDeclaredMethod("tick", MinecraftClient.class);
            tick.setAccessible(true);
            tick.invoke(armor, client);
        } catch (InvocationTargetException exception) {
            throw new AssertionError("The real armor notification tick failed", exception.getCause());
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Cannot invoke the real armor notification tick", exception);
        }
    }

    private static boolean hasCyrillic(String text) {
        return text.codePoints().anyMatch(codePoint -> Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.CYRILLIC);
    }

    private static void unchanged(ItemStack actual, ItemStack expected, String message) {
        check(ItemStack.areEqual(actual, expected), message);
    }

    private static void equal(Object actual, Object expected, String message) {
        check(Objects.equals(actual, expected), message + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private record Glyph(int codePoint, Style style) {}
    private record LocaleState(String phazeLocale, String activeLocale, String minecraftLocale,
                               String optionLocale, List<String> enabledPacks) {}
}
