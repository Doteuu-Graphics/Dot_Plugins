package com.doteuu.dotchat.mc.client;

import com.doteuu.dotchat.logic.Motion;
import com.doteuu.dotchat.logic.Placement;
import com.doteuu.dotchat.logic.Tab;
import com.doteuu.dotchat.mixin.client.MouseHandlerAccess;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.Util;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/** The chat as a window: where it is, the bar under it, dragging it around, and the faces inside. */
public final class ChatWindow {
    /** Minecraft keeps this much free under the chat. */
    private static final int VANILLA_BOTTOM = 40;
    private static final int INPUT_HEIGHT = 15;
    private static final int BAR_HEIGHT = 11;
    private static final int BAR_GAP = 1;
    private static final int DRAG_START = 3;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFA8A8A8;
    private static final int ACCENT = 0xFF6FB7FF;
    private static final int BADGE = 0xFFE5484D;
    private static final int NOTICE = 0xFFFFD257;
    private static final int WHISPER = 0xFFD9A7FF;

    private record Button(int left, int right, Runnable action, Component tip) {
    }

    private static List<Button> buttons = List.of();
    private static int barRight;

    private static boolean pressed;
    private static boolean dragging;
    private static int pressX;
    private static int pressY;
    private static int grabX;
    private static int grabY;

    private ChatWindow() {
    }

    // ---- where it is ----

    private static Placement.Space space() {
        Minecraft mc = Minecraft.getInstance();
        ChatComponent chat = DotChatClient.chat();
        double scale = chat.getScale();
        return new Placement.Space(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(),
            Mth.ceil(chat.getWidth() + 12 * scale), height(), INPUT_HEIGHT + BAR_HEIGHT + BAR_GAP);
    }

    /** How much of the window is filled, always at least one row. */
    private static int height() {
        int row = (int) (9.0 * (Minecraft.getInstance().options.chatLineSpacing().get() + 1.0));
        return Mth.ceil(Math.max(1, DotChatClient.shownRows()) * row * DotChatClient.chat().getScale());
    }

    private static int left(Placement.Space space) {
        Placement placement = DotChatClient.config().placement();
        return placement == null ? 0 : placement.left(space);
    }

    private static int bottom(Placement.Space space) {
        Placement placement = DotChatClient.config().placement();
        return placement == null ? space.screenHeight() - VANILLA_BOTTOM : placement.bottom(space);
    }

    /** How far the window is from where Minecraft would draw it. */
    public static int shiftX() {
        return left(space());
    }

    public static int shiftY() {
        Placement.Space space = space();
        return bottom(space) - (space.screenHeight() - VANILLA_BOTTOM);
    }

    public static int bottom() {
        return bottom(space());
    }

    public static void reset() {
        DotChatClient.config().place(null);
        DotChatClient.config().save();
    }

    // ---- the bar ----

    /** Drawn right after the messages, while the chat is open. */
    public static void renderBar(GuiGraphics g, int mouseX, int mouseY, ChatScreen screen) {
        drag(mouseX, mouseY);
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        Placement.Space space = space();
        int left = left(space);
        int bottom = bottom(space);
        int top = bottom + BAR_GAP;
        int background = mc.options.getBackgroundColor(0.5F);

        if (DotChatClient.shownRows() == 0) {
            Component empty = Component.translatable("dot_chat.empty");
            g.fill(left, bottom - 9, left + space.width(), bottom, background);
            g.drawString(font, empty, left + 4, bottom - 8, GREY);
        }
        if (dragging) {
            g.renderOutline(left, bottom - space.height(), space.width(), space.height() + BAR_GAP + BAR_HEIGHT, ACCENT);
        }

        List<Button> made = new ArrayList<>();
        int x = left;
        x = icon(g, made, Icons.MOVE, x, top, mouseX, mouseY, dragging, null, "dot_chat.move");
        if (DotChatClient.config().tabs) {
            for (Tab tab : Tab.values()) {
                x = tab(g, font, made, tab, x, top, mouseX, mouseY);
            }
        }
        x = icon(g, made, Icons.SETTINGS, x, top, mouseX, mouseY, false,
            () -> mc.setScreen(new SettingsScreen(screen)), "dot_chat.settings");
        if (DotChatClient.config().placement() != null) {
            x = icon(g, made, Icons.RESET, x, top, mouseX, mouseY, false, ChatWindow::reset, "dot_chat.reset");
        }
        buttons = made;
        barRight = x;

        Button hovered = dragging ? null : buttonAt(mouseX, mouseY);
        if (hovered != null && hovered.tip != null) {
            screen.setTooltipForNextRenderPass(hovered.tip);
        }
    }

    private static int tab(GuiGraphics g, Font font, List<Button> made, Tab tab, int x, int top, int mouseX, int mouseY) {
        boolean selected = DotChatClient.tabs().current() == tab;
        int unread = DotChatClient.tabs().unread(tab);
        Component name = Component.translatable("dot_chat.tab." + tab.name().toLowerCase(Locale.ROOT));
        String count = unread > 99 ? "99+" : String.valueOf(unread);
        int textWidth = font.width(name);
        int width = textWidth + 8 + (unread > 0 ? font.width(count) + 5 : 0);
        boolean hover = inside(mouseX, mouseY, x, top, x + width, top + BAR_HEIGHT);

        box(g, x, top, width, selected || hover);
        if (selected) {
            g.fill(x, top + BAR_HEIGHT - 1, x + width, top + BAR_HEIGHT, ACCENT);
        }
        g.drawString(font, name, x + 4, top + 1, selected ? WHITE : GREY);
        if (unread > 0) {
            int badge = x + 4 + textWidth + 3;
            g.fill(badge, top + 1, badge + font.width(count) + 3, top + BAR_HEIGHT - 1, BADGE);
            g.drawString(font, count, badge + 2, top + 1, WHITE, false);
        }
        made.add(new Button(x, x + width, () -> DotChatClient.select(tab), null));
        return x + width + 1;
    }

    private static int icon(GuiGraphics g, List<Button> made, Icons icon, int x, int top, int mouseX, int mouseY,
                            boolean on, Runnable action, String tip) {
        int width = 11;
        boolean hover = on || inside(mouseX, mouseY, x, top, x + width, top + BAR_HEIGHT);
        box(g, x, top, width, hover);
        icon.draw(g, x + 2, top + 2, hover ? WHITE : GREY);
        made.add(new Button(x, x + width, action, Component.translatable(tip)));
        return x + width + 1;
    }

    private static void box(GuiGraphics g, int x, int top, int width, boolean bright) {
        g.fill(x, top, x + width, top + BAR_HEIGHT, bright ? 0xB0303030 : 0x90000000);
    }

    private static Button buttonAt(double mouseX, double mouseY) {
        int top = bottom() + BAR_GAP;
        for (Button b : buttons) {
            if (inside(mouseX, mouseY, b.left, top, b.right, top + BAR_HEIGHT)) {
                return b;
            }
        }
        return null;
    }

    private static boolean inside(double x, double y, int left, int top, int right, int bottom) {
        return x >= left && x < right && y >= top && y < bottom;
    }

    // ---- the mouse ----

    /** A left click that the command suggestions did not take. True when it was on the bar. */
    public static boolean clickBar(double mouseX, double mouseY) {
        int top = bottom() + BAR_GAP;
        if (!inside(mouseX, mouseY, shiftX(), top, barRight, top + BAR_HEIGHT)) {
            return false;
        }
        Button button = buttonAt(mouseX, mouseY);
        if (button != null && button.action != null) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            button.action.run();
        } else {
            press(mouseX, mouseY);
        }
        return true;
    }

    /** A left click nothing else wanted. True when it was on the messages, which can be dragged as well. */
    public static boolean clickMessages(double mouseX, double mouseY) {
        Placement.Space space = space();
        int left = left(space);
        int bottom = bottom(space);
        if (!inside(mouseX, mouseY, left, bottom - space.height(), left + space.width(), bottom)) {
            return false;
        }
        press(mouseX, mouseY);
        return true;
    }

    private static void press(double mouseX, double mouseY) {
        Placement.Space space = space();
        pressed = true;
        dragging = false;
        pressX = (int) mouseX;
        pressY = (int) mouseY;
        grabX = pressX - left(space);
        grabY = pressY - bottom(space);
    }

    private static void drag(int mouseX, int mouseY) {
        if (!pressed) {
            return;
        }
        if (((MouseHandlerAccess) Minecraft.getInstance().mouseHandler).dotchat$heldButton() != 0) {
            letGo();
            return;
        }
        if (!dragging && Math.max(Math.abs(mouseX - pressX), Math.abs(mouseY - pressY)) >= DRAG_START) {
            dragging = true;
        }
        if (dragging) {
            DotChatClient.config().place(Placement.at(mouseX - grabX, mouseY - grabY, space()));
        }
    }

    /** The button went up, or the chat was closed in the middle of it. */
    public static void letGo() {
        if (dragging) {
            DotChatClient.config().save();
        }
        pressed = dragging = false;
    }

    // ---- inside ----

    /** How visible a row is while it appears, 0 to 1. */
    public static float appear(GuiMessage.Line line) {
        return DotChatClient.animations()
            ? (float) Motion.ease(Util.getMillis() - Lines.of(line).arrived(), Motion.FADE_MS) : 1;
    }

    /** @param y top of the text, in chat pixels */
    public static void renderFace(GuiGraphics g, GuiMessage.Line line, int y, int alpha) {
        if (!Lines.isFirst(line)) {
            return;
        }
        Lines.Info info = Lines.of(line);
        if (info.skin() != null) {
            g.setColor(1, 1, 1, alpha / 255F);
            RenderSystem.enableBlend();
            PlayerFaceRenderer.draw(g, info.skin().get(), 0, y, 8);
            g.setColor(1, 1, 1, 1);
            return;
        }
        switch (info.kind()) {
            case NOTICE -> Icons.NOTICE.draw(g, 0, y, NOTICE & 0xFFFFFF | alpha << 24);
            case WHISPER -> Icons.WHISPER.draw(g, 0, y, WHISPER & 0xFFFFFF | alpha << 24);
            default -> { }
        }
    }
}
