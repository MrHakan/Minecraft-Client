package me.mrhakan.agalarhack.mixin;

import java.util.List;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How many lines of the chat are on the screen, which nobody but the chat knows. */
@Mixin(ChatComponent.class)
public interface ChatAccessor {
    @Accessor("trimmedMessages") List<GuiMessage.Line> agalarhack$trimmedMessages();
    @Accessor("chatScrollbarPos") int agalarhack$chatScrollbarPos();
}
