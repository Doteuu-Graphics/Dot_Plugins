package com.doteuu.maintenance.fabric.mixin;

import com.doteuu.maintenance.fabric.DotMaintenance;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.Codec;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.status.ClientboundStatusResponsePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientboundStatusResponsePacket.class)
abstract class StatusResponseMixin {
    /** The answer in the server list gets one more field; the game's own lists skip what they do not know. */
    @WrapOperation(method = "write", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/network/FriendlyByteBuf;writeJsonWithCodec(Lcom/mojang/serialization/Codec;Ljava/lang/Object;)V"))
    private <T> void dotmaintenance$describe(FriendlyByteBuf buf, Codec<T> codec, T status, Operation<Void> write) {
        String json = DotMaintenance.describe(codec, status);
        if (json == null) {
            write.call(buf, codec, status);
        } else {
            buf.writeUtf(json);
        }
    }
}
