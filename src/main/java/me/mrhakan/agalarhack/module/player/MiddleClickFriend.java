package me.mrhakan.agalarhack.module.player;

import com.mojang.blaze3d.platform.InputConstants;
import me.mrhakan.agalarhack.events.ClientEvents;
import me.mrhakan.agalarhack.events.EventBus;
import me.mrhakan.agalarhack.managers.FriendManager;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.NotificationService;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

/** The friend list without typing names. */
public final class MiddleClickFriend extends Module {
    public MiddleClickFriend() { super("MiddleClickFriend", Category.PLAYER, "Middle-click a player to add or remove them as a friend"); }

    private EventBus.Subscription clicks;

    @Override public void onEnable() {
        onDisable();
        clicks = service(EventBus.class).subscribe(ClientEvents.MouseInput.class, "middle-click-friend", 0, event -> {
            if (!event.pressed() || event.inScreen() || event.button() != InputConstants.MOUSE_BUTTON_MIDDLE) return;
            if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof Player player) toggleFriend(player.getName().getString());
        });
    }

    @Override public void onDisable() {
        if (clicks != null) clicks.close();
        clicks = null;
    }

    public void toggleFriend(String name) {
        FriendManager friends = service(FriendManager.class);
        boolean was = friends.isFriend(name);
        if (was) friends.remove(name);
        else friends.add(name);
        service(NotificationService.class).publish(was ? NotificationService.Type.INFO : NotificationService.Type.SUCCESS,
                name + (was ? " is no longer a friend" : " is now a friend"));
    }
}
