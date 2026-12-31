package me.mrhakan.agalarhack.mixin;

import me.mrhakan.agalarhack.events.PacketHooks;
import me.mrhakan.agalarhack.module.combat.Velocity;
import me.mrhakan.agalarhack.module.movement.Flight;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The client's only source of server-sent block updates.
 *
 * <p>Both injections are at TAIL, so the world already holds the new state when listeners run and
 * vanilla's own handling is never altered or cancelled. Minecraft moves these handlers onto the
 * client thread before the body executes, so listeners observe the same thread as every other
 * client event.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    /** The player's motion from just before a packet that may push them, so Velocity can tell the two apart. */
    @Unique private Vec3 agalarhack$motionBefore;

    /**
     * These handlers run twice: once on the network thread, which only hands the packet over, and then
     * on the client thread. Only the second one is about the player.
     */
    @Inject(method = {"handleSetEntityMotion", "handleAddEntityMotion", "handleExplosion"}, at = @At("HEAD"))
    private void agalarhack$beforePush(CallbackInfo info) {
        Minecraft client = Minecraft.getInstance();
        if (client.isSameThread()) agalarhack$motionBefore = client.player == null ? null : client.player.getDeltaMovement();
    }

    @Inject(method = {"handleSetEntityMotion", "handleAddEntityMotion", "handleExplosion"}, at = @At("TAIL"))
    private void agalarhack$afterPush(CallbackInfo info) { Velocity.afterPush(agalarhack$motionBefore); }

    /** What the server lets the player do, with a new game mode above all. Flight gives that back, and not what it was before. */
    @Inject(method = "handlePlayerAbilities", at = @At("TAIL"))
    private void agalarhack$abilities(CallbackInfo info) { Flight.told(); }

    @Inject(method = "handleBlockUpdate", at = @At("TAIL"))
    private void agalarhack$onBlockUpdate(ClientboundBlockUpdatePacket packet, CallbackInfo info) {
        ClientPacketListener self = (ClientPacketListener) (Object) this;
        PacketHooks.blockUpdated(self.getLevel(), packet.getPos(), packet.getBlockState());
    }

    /**
     * Totem activations and equipment breaks arrive as entity events and have no Fabric hook either.
     * TAIL again, so vanilla's own handling has already run.
     */
    @Inject(method = "handleEntityEvent", at = @At("TAIL"))
    private void agalarhack$onEntityEvent(ClientboundEntityEventPacket packet, CallbackInfo info) {
        ClientPacketListener self = (ClientPacketListener) (Object) this;
        var level = self.getLevel();
        if (level == null) return;
        PacketHooks.entityEvent(level, packet.getEntity(level), packet.getEventId());
    }

    /** World-time updates arrive on the server's own cadence; their spacing feeds the TPS estimate. */
    @Inject(method = "handleSetTime", at = @At("TAIL"))
    private void agalarhack$onSetTime(ClientboundSetTimePacket packet, CallbackInfo info) {
        PacketHooks.serverTime(packet.gameTime());
    }

    @Inject(method = "handleChunkBlocksUpdate", at = @At("TAIL"))
    private void agalarhack$onSectionBlocksUpdate(ClientboundSectionBlocksUpdatePacket packet, CallbackInfo info) {
        ClientPacketListener self = (ClientPacketListener) (Object) this;
        PacketHooks.sectionUpdated(self.getLevel(), packet::runUpdates);
    }
}
