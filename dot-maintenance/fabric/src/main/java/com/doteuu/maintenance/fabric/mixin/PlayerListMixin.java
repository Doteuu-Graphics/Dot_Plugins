package com.doteuu.maintenance.fabric.mixin;

import com.doteuu.maintenance.fabric.DotMaintenance;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerList.class)
abstract class PlayerListMixin {
    /** The door: asked when somebody logs in and again right before they enter. Bans and the whitelist speak first. */
    @ModifyReturnValue(method = "canPlayerLogin", at = @At("RETURN"))
    private Component dotmaintenance$door(Component refusal, @Local(argsOnly = true) GameProfile profile) {
        return refusal != null ? refusal : DotMaintenance.refusal(((PlayerList) (Object) this).getServer(), profile);
    }
}
