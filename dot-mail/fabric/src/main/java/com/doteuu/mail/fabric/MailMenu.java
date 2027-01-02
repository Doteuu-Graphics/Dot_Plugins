package com.doteuu.mail.fabric;

import com.doteuu.mail.api.MailApi;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/**
 * The mailbox as a chest every game can show. Its slots are only pictures: no click moves an item here, the server
 * answers each one by drawing anew.
 */
final class MailMenu extends AbstractContainerMenu {
    private static final int SIZE = 54;
    private static final int PAGE = 45;
    private static final int FIRST_ITEM = 18;
    private static final int LORE_LINES = 14;
    private static final int LORE_WIDTH = 44;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("M월 d일 HH:mm", Locale.ROOT).withZone(ZoneId.systemDefault());

    /** Nothing goes in or out, whoever asks: sorting mods do not always click. */
    private static final class Locked extends Slot {
        Locked(Container container, int index) {
            super(container, index, 0, 0);
        }

        @Override
        public boolean mayPickup(Player who) {
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }

    private final SimpleContainer pictures = new SimpleContainer(SIZE);
    private final ServerPlayer player;
    private int page;
    /** The open letter, or null for the list. */
    private String open;
    private List<MailApi.Letter> shown = List.of();

    private MailMenu(int id, Inventory bag, ServerPlayer player, String letter) {
        super(MenuType.GENERIC_9x6, id);
        this.player = player;
        this.open = letter;
        for (int i = 0; i < SIZE; i++) {
            addSlot(new Locked(pictures, i));
        }
        for (int i = 9; i < 36; i++) {
            addSlot(new Locked(bag, i));
        }
        for (int i = 0; i < 9; i++) {
            addSlot(new Locked(bag, i));
        }
        draw();
    }

    /** @param letter the id of a letter to show at once, or null */
    static void open(ServerPlayer player, String letter) {
        player.openMenu(new SimpleMenuProvider((id, bag, p) -> new MailMenu(id, bag, player, letter), Component.literal("메일함")));
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player who) {
        // the game's own handling is left out on purpose; what the player's game guessed is put right after this call
        if (slot >= 0 && slot < SIZE && (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE)) {
            if (press(slot)) {
                player.playNotifySound(SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.MASTER, 0.25f, 1);
            }
            draw();
        } else if (type == ClickType.SWAP) {
            player.inventoryMenu.sendAllDataToRemote(); // the other hand is not part of this screen
        }
    }

    @Override
    public ItemStack quickMoveStack(Player who, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player who) {
        return true;
    }

    private boolean press(int slot) {
        if (open != null) {
            switch (slot) {
                case 45 -> open = null;
                case 4 -> letter().ifPresent(l -> Notes.whole(player, l));
                case 49 -> {
                    if (letter().filter(MailApi.Letter::waiting).isEmpty()) {
                        return false;
                    }
                    Notes.taken(player, DotMail.API.claim(player, open));
                }
                default -> {
                    return false;
                }
            }
            return true;
        }
        if (slot < PAGE && page * PAGE + slot < shown.size()) {
            open = shown.get(page * PAGE + slot).id();
        } else if (slot == 45 && page > 0) {
            page--;
        } else if (slot == 53 && (page + 1) * PAGE < shown.size()) {
            page++;
        } else if (slot == 49 && shown.stream().anyMatch(MailApi.Letter::waiting)) {
            Notes.taken(player, DotMail.API.claimAll(player));
        } else {
            return false;
        }
        return true;
    }

    private java.util.Optional<MailApi.Letter> letter() {
        return shown.stream().filter(l -> l.id().equals(open)).findAny();
    }

    private void draw() {
        if (open != null && !DotMail.API.read(player, open)) {
            open = null; // taken back or out of time meanwhile
        }
        shown = DotMail.API.letters(player);
        pictures.clearContent();
        if (open != null) {
            drawLetter(letter().orElseThrow());
        } else {
            drawList();
        }
    }

    private void drawList() {
        page = Math.min(page, Math.max(0, (shown.size() - 1) / PAGE));
        for (int i = 0; i < PAGE && page * PAGE + i < shown.size(); i++) {
            MailApi.Letter l = shown.get(page * PAGE + i);
            List<Component> lore = new ArrayList<>(about(l));
            if (l.waiting()) {
                lore.add(line("받을 아이템이 있습니다", ChatFormatting.GREEN));
            }
            ItemStack picture = picture(l.waiting() ? Items.CHEST : Items.PAPER, line(l.title(), l.read() ? ChatFormatting.GRAY : ChatFormatting.WHITE), lore);
            picture.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, !l.read());
            pictures.setItem(i, picture);
        }
        if (shown.isEmpty()) {
            pictures.setItem(22, picture(Items.PAPER, line("받은 메일이 없습니다", ChatFormatting.GRAY), List.of()));
        }
        if (page > 0) {
            pictures.setItem(45, picture(Items.ARROW, line("더 새로운 메일", ChatFormatting.WHITE), List.of()));
        }
        if ((page + 1) * PAGE < shown.size()) {
            pictures.setItem(53, picture(Items.ARROW, line("더 오래된 메일", ChatFormatting.WHITE), List.of()));
        }
        if (shown.stream().anyMatch(MailApi.Letter::waiting)) {
            pictures.setItem(49, picture(Items.HOPPER, line("모두 받기", ChatFormatting.GREEN), List.of(line("모든 메일의 아이템을 가방에 넣습니다", ChatFormatting.GRAY))));
        }
    }

    private void drawLetter(MailApi.Letter l) {
        List<Component> lore = new ArrayList<>(about(l));
        List<String> body = wrap(l.body());
        if (!body.isEmpty()) {
            lore.add(Component.empty());
            body.stream().limit(LORE_LINES).forEach(s -> lore.add(line(s, ChatFormatting.WHITE)));
            lore.add(Component.empty());
            lore.add(line(body.size() > LORE_LINES ? "누르면 나머지까지 채팅으로 보입니다" : "누르면 채팅으로 보입니다", ChatFormatting.DARK_GRAY));
        }
        pictures.setItem(4, picture(Items.WRITABLE_BOOK, line(l.title(), ChatFormatting.YELLOW), lore));
        for (int i = 0; i < l.items().size() && i < 27; i++) {
            MailApi.Attached a = l.items().get(i);
            Item item = Mailbox.item(a.id());
            List<Component> about = List.of(a.left() == 0 ? line(a.count() + "개를 모두 받았습니다", ChatFormatting.GRAY)
                : line(a.left() == a.count() ? a.count() + "개" : a.count() + "개 가운데 " + a.left() + "개 남음", ChatFormatting.GREEN));
            ItemStack picture = item == Items.AIR ? picture(Items.BARRIER, line(a.id(), ChatFormatting.RED), about)
                : picture(a.left() == 0 ? Items.LIGHT_GRAY_STAINED_GLASS_PANE : item, plain(new ItemStack(item).getHoverName()), about);
            if (a.left() > 1) {
                picture.set(DataComponents.MAX_STACK_SIZE, Item.ABSOLUTE_MAX_STACK_SIZE);
                picture.remove(DataComponents.MAX_DAMAGE); // both together are not allowed
                picture.setCount(Math.min(a.left(), Item.ABSOLUTE_MAX_STACK_SIZE));
            }
            pictures.setItem(FIRST_ITEM + i, picture);
        }
        pictures.setItem(45, picture(Items.ARROW, line("목록으로", ChatFormatting.WHITE), List.of()));
        if (l.waiting()) {
            pictures.setItem(49, picture(Items.HOPPER, line("받기", ChatFormatting.GREEN), List.of(line("아이템을 가방에 넣습니다", ChatFormatting.GRAY))));
        }
    }

    private static List<Component> about(MailApi.Letter l) {
        List<Component> lines = new ArrayList<>();
        lines.add(line((l.from().isEmpty() ? "" : l.from() + " · ") + DAY.format(l.sentAt()), ChatFormatting.GRAY));
        if (l.expiresAt() != null) {
            lines.add(line(until(l.expiresAt()), ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    static String until(Instant end) {
        return DAY.format(end) + "까지 받을 수 있습니다";
    }

    private static ItemStack picture(Item item, Component name, List<Component> lore) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, name);
        stack.set(DataComponents.LORE, new ItemLore(lore));
        return stack;
    }

    /** Given names and notes are slanted unless told otherwise. */
    private static MutableComponent line(String text, ChatFormatting color) {
        return Component.literal(text).withStyle(s -> s.withItalic(false).withColor(color));
    }

    private static MutableComponent plain(Component name) {
        return Component.empty().append(name).withStyle(s -> s.withItalic(false));
    }

    /** Korean letters are about twice as wide as Latin ones. */
    static List<String> wrap(String text) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.isEmpty() ? new String[0] : text.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            int width = 0;
            for (int c : paragraph.codePoints().toArray()) {
                int w = c < 0x1100 ? 1 : 2;
                if (width + w > LORE_WIDTH) {
                    int space = line.lastIndexOf(" ");
                    String rest = space > line.length() / 2 ? line.substring(space + 1) : "";
                    lines.add(rest.isEmpty() ? line.toString() : line.substring(0, space));
                    line = new StringBuilder(rest);
                    width = rest.codePoints().map(r -> r < 0x1100 ? 1 : 2).sum();
                }
                line.appendCodePoint(c);
                width += w;
            }
            lines.add(line.toString());
        }
        return lines;
    }
}
