package com.doteuu.dotchat.mc.client;

import java.util.Locale;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Opened with the gear under the chat. */
public final class SettingsScreen extends Screen {
    private final Screen parent;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);

    public SettingsScreen(Screen parent) {
        super(Component.translatable("dot_chat.settings.title"));
        this.parent = parent;
    }

    private interface Change {
        void to(boolean on);
    }

    @Override
    protected void init() {
        ChatConfig config = DotChatClient.config();
        layout.addTitleHeader(title, font);
        GridLayout grid = new GridLayout().spacing(4);
        GridLayout.RowHelper rows = grid.createRowHelper(2);
        rows.addChild(toggle("heads", config.heads, DotChatClient.otherHeads(), on -> config.heads = on));
        rows.addChild(toggle("animations", config.animations, DotChatClient.otherAnimation(), on -> config.animations = on));
        rows.addChild(toggle("tabs", config.tabs, false, on -> config.tabs = on));
        rows.addChild(toggle("public_only", config.publicOnly, false, on -> config.publicOnly = on));
        CycleButton<ChatConfig.Hangul> hangul = CycleButton.<ChatConfig.Hangul>builder(
                v -> Component.translatable("dot_chat.settings.hangul." + v.name().toLowerCase(Locale.ROOT)))
            .withValues(ChatConfig.Hangul.values())
            .withInitialValue(DotChatClient.hangul())
            .withTooltip(v -> tip("hangul", DotChatClient.otherHangul()))
            .create(0, 0, 150, 20, Component.translatable("dot_chat.settings.hangul"), (button, value) -> config.hangul = value);
        hangul.active = !DotChatClient.otherHangul();
        rows.addChild(hangul);
        rows.addChild(Button.builder(Component.translatable("dot_chat.settings.reset"), b -> {
            ChatWindow.reset();
            b.active = false;
        }).width(150).build()).active = config.placement() != null;
        rows.addChild(new StringWidget(304, 20, Component.translatable(
            DotChatClient.serverAnswered() ? "dot_chat.settings.server.yes" : "dot_chat.settings.server.no"), font), 2);
        layout.addToContents(grid);
        layout.addToFooter(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).width(200).build());
        layout.visitWidgets(this::addRenderableWidget);
        repositionElements();
    }

    private CycleButton<Boolean> toggle(String name, boolean value, boolean otherMod, Change change) {
        CycleButton<Boolean> button = CycleButton.onOffBuilder(value && !otherMod)
            .withTooltip(v -> tip(name, otherMod))
            .create(0, 0, 150, 20, Component.translatable("dot_chat.settings." + name), (b, on) -> change.to(on));
        button.active = !otherMod;
        return button;
    }

    private static Tooltip tip(String name, boolean otherMod) {
        return Tooltip.create(Component.translatable(otherMod ? "dot_chat.settings.other_mod" : "dot_chat.settings." + name + ".tip"));
    }

    @Override
    protected void repositionElements() {
        layout.arrangeElements();
    }

    @Override
    public void onClose() {
        DotChatClient.config().save();
        minecraft.setScreen(parent);
        DotChatClient.refresh();
    }
}
