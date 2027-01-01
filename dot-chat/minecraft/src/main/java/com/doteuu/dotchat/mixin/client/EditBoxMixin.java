package com.doteuu.dotchat.mixin.client;

import com.doteuu.dotchat.mc.client.HangulInput;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EditBox.class)
abstract class EditBoxMixin {
    @Shadow
    @Final
    private Font font;
    @Shadow
    private String value;
    @Shadow
    private int displayPos;
    @Shadow
    private int cursorPos;
    @Shadow
    private int highlightPos;
    @Shadow
    private int textColor;

    @Shadow
    private void scrollTo(int position) {
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void dotchat$charTyped(char key, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        if (HangulInput.charTyped((EditBox) (Object) this, key)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void dotchat$keyPressed(int key, int scancode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        if (HangulInput.keyPressed((EditBox) (Object) this, key, scancode)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "onClick", at = @At("HEAD"))
    private void dotchat$clicked(double x, double y, CallbackInfo ci) {
        HangulInput.finish((EditBox) (Object) this);
    }

    @Inject(method = "setFocused", at = @At("HEAD"))
    private void dotchat$focus(boolean focused, CallbackInfo ci) {
        if (!focused) {
            HangulInput.finish((EditBox) (Object) this);
        }
    }

    @Inject(method = "setValue", at = @At("HEAD"))
    private void dotchat$replaced(String text, CallbackInfo ci) {
        HangulInput.replaced((EditBox) (Object) this);
    }

    /** Draws the field as if the unfinished letter were in it already, underlined, and puts everything back. */
    @WrapMethod(method = "renderWidget")
    private void dotchat$render(GuiGraphics g, int mouseX, int mouseY, float partial, Operation<Void> original) {
        EditBox self = (EditBox) (Object) this;
        String open = self.isVisible() ? HangulInput.composing(self) : "";
        if (open.isEmpty()) {
            original.call(g, mouseX, mouseY, partial);
            return;
        }
        String oldValue = value;
        int oldDisplay = displayPos;
        int oldCursor = cursorPos;
        int oldHighlight = highlightPos;
        int from = Math.min(cursorPos, highlightPos);
        int to = Math.max(cursorPos, highlightPos);
        try {
            value = oldValue.substring(0, from) + open + oldValue.substring(to);
            cursorPos = highlightPos = from + open.length();
            scrollTo(cursorPos);
            original.call(g, mouseX, mouseY, partial);

            int x = self.getX() + (self.isBordered() ? 4 : 0);
            int y = self.isBordered() ? self.getY() + (self.getHeight() - 8) / 2 : self.getY();
            int start = x + (from <= displayPos ? 0 : font.width(value.substring(displayPos, from)));
            int end = x + font.width(value.substring(displayPos, cursorPos));
            g.fill(start, y + 9, end, y + 10, 0xFF000000 | textColor);
            HangulInput.place(start, y + 11);
        } finally {
            value = oldValue;
            displayPos = oldDisplay;
            cursorPos = oldCursor;
            highlightPos = oldHighlight;
        }
    }
}
