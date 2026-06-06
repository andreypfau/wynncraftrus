package com.wynncraft.translator.mixin.accessor;

import java.util.List;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData.DataValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientboundSetEntityDataPacket.class)
public interface EntityTrackerUpdateS2CPacketAccessor {
   @Accessor("packedItems")
   List<DataValue<?>> getTrackedValues();

   @Mutable
   @Accessor("packedItems")
   void setTrackedValues(List<DataValue<?>> list);
}
