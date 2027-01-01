package com.doteuu.dotchat.mixin.client;

import com.doteuu.dotchat.logic.Motion;
import com.doteuu.dotchat.mc.client.ChatWindow;
import com.doteuu.dotchat.mc.client.DotChatClient;
import com.doteuu.dotchat.mc.client.HangulInput;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.sugar.Local;

@Mixin(ChatScreen.class)
abstract class ChatScreenMixin extends Screen {
    @Shadow
    protected EditBox input;
    @Shadow
    private String initial;

    @Unique
    private long dotchat$openedAt;

    private ChatScreenMixin(Component title) {
        super(title);
    }

    /** The input line slides up from the edge when the chat opens. */
    @WrapMethod(method = "render")
    private void dotchat$render(GuiGraphics g, int mouseX, int mouseY, float partial, Operation<Void> original) {
        if (dotchat$openedAt == 0) {
            dotchat$openedAt = Util.getMillis();
        }
        g.pose().pushPose();
        try {
            g.pose().translate(0, dotchat$below(), 0);
            original.call(g, mouseX, mouseY, partial);
            String mode = HangulInput.mode();
            if (mode != null) {
                int left = width - 5 - font.width(mode);
                g.fill(left - 2, height - 13, width - 3, height - 3, 0x80000000);
                g.drawString(font, mode, left, height - 12, 0xFFA8A8A8);
            }
        } finally {
            g.pose().popPose();
        }
    }

    @Unique
    private float dotchat$below() {
        return DotChatClient.animations()
            ? (float) (16 * (1 - Motion.ease(Util.getMillis() - dotchat$openedAt, Motion.OPEN_MS))) : 0;
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/components/ChatComponent;render(Lnet/minecraft/client/gui/GuiGraphics;IIIZ)V"))
    private void dotchat$window(ChatComponent chat, GuiGraphics g, int tick, int mouseX, int mouseY, boolean open,
                                Operation<Void> original) {
        g.pose().pushPose();
        try {
            g.pose().translate(0, -dotchat$below(), 0);
            original.call(chat, g, tick, mouseX, mouseY, open);
            ChatWindow.renderBar(g, mouseX, mouseY, (ChatScreen) (Object) this);
        } finally {
            g.pose().popPose();
        }
    }

    /** The suggestions lie over the bar, so they are asked first. */
    @WrapOperation(method = "mouseClicked", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/components/CommandSuggestions;mouseClicked(DDI)Z"))
    private boolean dotchat$clickBar(CommandSuggestions suggestions, double x, double y, int button,
                                     Operation<Boolean> original) {
        if (original.call(suggestions, x, y, button)) {
            return true;
        }
        if (button != 0 || !ChatWindow.clickBar(x, y)) {
            return false;
        }
        if (minecraft.screen != this) {
            initial = input.getValue(); // still there after the settings
        }
        return true;
    }

    @ModifyReturnValue(method = "mouseClicked", at = @At("RETURN"))
    private boolean dotchat$clickMessages(boolean taken, @Local(argsOnly = true, ordinal = 0) double x,
                                          @Local(argsOnly = true, ordinal = 1) double y,
                                          @Local(argsOnly = true) int button) {
        return taken || button == 0 && ChatWindow.clickMessages(x, y);
    }
}
