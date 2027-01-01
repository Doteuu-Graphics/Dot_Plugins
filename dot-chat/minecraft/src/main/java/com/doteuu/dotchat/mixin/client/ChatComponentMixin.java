package com.doteuu.dotchat.mixin.client;

import com.doteuu.dotchat.mc.client.ChatWindow;
import com.doteuu.dotchat.mc.client.DotChatClient;
import com.doteuu.dotchat.mc.client.Lines;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.Util;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
    /** Three tabs share one list, so it has to be longer than Minecraft's 100. */
    @Unique
    private static final int DOTCHAT$KEPT = 500;

    @Shadow
    private int chatScrollbarPos;

    @Unique
    private int dotchat$rowsOfMessage;

    @Shadow
    public abstract double getScale();

    @Shadow
    private int getLineHeight() {
        return 0;
    }

    // ---- keeping messages ----

    @ModifyExpressionValue(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
        at = @At(value = "NEW", target = "net/minecraft/client/GuiMessage"))
    private GuiMessage dotchat$look(GuiMessage message) {
        Lines.Info info = DotChatClient.look(message.content());
        Lines.put(message, info);
        DotChatClient.arrived(info.kind());
        return message;
    }

    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
        at = @At("HEAD"))
    private void dotchat$before(Component text, MessageSignature signature, GuiMessageTag tag, CallbackInfo ci) {
        dotchat$rowsOfMessage = 0;
    }

    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
        at = @At("TAIL"))
    private void dotchat$after(Component text, MessageSignature signature, GuiMessageTag tag, CallbackInfo ci) {
        if (DotChatClient.animations() && chatScrollbarPos == 0) {
            double row = getLineHeight() * getScale();
            DotChatClient.slide().push(dotchat$rowsOfMessage * row, 4 * row, Util.getMillis());
        }
    }

    @Inject(method = "addMessageToDisplayQueue", at = @At("HEAD"), cancellable = true)
    private void dotchat$filter(GuiMessage message, CallbackInfo ci) {
        dotchat$rowsOfMessage = 0;
        if (!DotChatClient.shows(Lines.of(message).kind())) {
            ci.cancel();
        }
    }

    @ModifyArg(method = "addMessageToDisplayQueue", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/components/ComponentRenderUtils;wrapComponents(Lnet/minecraft/network/chat/FormattedText;ILnet/minecraft/client/gui/Font;)Ljava/util/List;"))
    private int dotchat$roomForFace(int width) {
        return width - DotChatClient.faceRoom();
    }

    @ModifyExpressionValue(method = "addMessageToDisplayQueue",
        at = @At(value = "NEW", target = "net/minecraft/client/GuiMessage$Line"))
    private GuiMessage.Line dotchat$row(GuiMessage.Line line, @Local(argsOnly = true) GuiMessage message) {
        Lines.put(line, message, dotchat$rowsOfMessage++ == 0);
        return line;
    }

    @ModifyExpressionValue(method = {"addMessageToDisplayQueue", "addMessageToQueue"},
        at = @At(value = "CONSTANT", args = "intValue=100"))
    private int dotchat$keepMore(int limit) {
        return Math.max(limit, DOTCHAT$KEPT);
    }

    @ModifyReturnValue(method = "createDeletedMarker", at = @At("RETURN"))
    private GuiMessage dotchat$deleted(GuiMessage marker, @Local(argsOnly = true) GuiMessage deleted) {
        Lines.put(marker, Lines.of(deleted));
        return marker;
    }

    @Inject(method = "clearMessages", at = @At("HEAD"))
    private void dotchat$clear(boolean history, CallbackInfo ci) {
        DotChatClient.forgetMessages();
    }

    // ---- drawing ----

    @WrapMethod(method = "render")
    private void dotchat$moved(GuiGraphics g, int tick, int mouseX, int mouseY, boolean open, Operation<Void> original) {
        DotChatClient.refreshIfNeeded();
        double slide = DotChatClient.animations() ? DotChatClient.slide().offset(Util.getMillis()) : 0;
        g.pose().pushPose();
        if (slide > 0) {
            // new rows come out from under the lower edge
            g.flush();
            g.enableScissor(0, 0, g.guiWidth(), ChatWindow.bottom());
        }
        try {
            g.pose().translate(ChatWindow.shiftX(), ChatWindow.shiftY() + slide, 0);
            original.call(g, tick, mouseX, mouseY, open);
        } finally {
            if (slide > 0) {
                g.flush();
                g.disableScissor();
            }
            g.pose().popPose();
        }
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V", ordinal = 0))
    private void dotchat$rowBackground(GuiGraphics g, int x1, int y1, int x2, int y2, int color, Operation<Void> original,
                                       @Local GuiMessage.Line line) {
        original.call(g, x1, y1, x2, y2, dotchat$fade(color, ChatWindow.appear(line)));
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;III)I"))
    private int dotchat$rowText(GuiGraphics g, Font font, FormattedCharSequence text, int x, int y, int color,
                                Operation<Integer> original, @Local GuiMessage.Line line) {
        int faded = dotchat$fade(color, ChatWindow.appear(line));
        int alpha = faded >>> 24;
        if (alpha < 4) {
            return x; // the font would take it for fully visible
        }
        int room = DotChatClient.faceRoom();
        if (room > 0) {
            ChatWindow.renderFace(g, line, y, alpha);
        }
        return original.call(g, font, text, x + room, y, faded);
    }

    @Unique
    private static int dotchat$fade(int color, float visible) {
        return color & 0xFFFFFF | (int) ((color >>> 24) * visible) << 24;
    }

    // ---- the mouse ----

    @ModifyVariable(method = "screenToChatX", at = @At("HEAD"), argsOnly = true)
    private double dotchat$mouseX(double x) {
        return x - ChatWindow.shiftX();
    }

    @ModifyVariable(method = "screenToChatY", at = @At("HEAD"), argsOnly = true)
    private double dotchat$mouseY(double y) {
        return y - ChatWindow.shiftY();
    }

    @ModifyVariable(method = "handleChatQueueClicked", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private double dotchat$queueX(double x) {
        return x - ChatWindow.shiftX();
    }

    @ModifyVariable(method = "handleChatQueueClicked", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private double dotchat$queueY(double y) {
        return y - ChatWindow.shiftY();
    }

    @ModifyArg(method = "getClickedComponentStyleAt", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/StringSplitter;componentStyleAtWidth(Lnet/minecraft/util/FormattedCharSequence;I)Lnet/minecraft/network/chat/Style;"))
    private int dotchat$textX(int x) {
        return x - DotChatClient.faceRoom();
    }

    @ModifyReturnValue(method = "getTagIconLeft", at = @At("RETURN"))
    private int dotchat$tagIcon(int x) {
        return x + DotChatClient.faceRoom();
    }
}
