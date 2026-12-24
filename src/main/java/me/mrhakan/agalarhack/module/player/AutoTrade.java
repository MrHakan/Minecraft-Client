package me.mrhakan.agalarhack.module.player;

import java.util.Set;
import me.mrhakan.agalarhack.AgalarHackClient;
import me.mrhakan.agalarhack.module.Category;
import me.mrhakan.agalarhack.module.Module;
import me.mrhakan.agalarhack.services.ItemIdList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;

/** Trades with whichever villager is open: sells what is on one list for emeralds, and buys what is on the other. */
public final class AutoTrade extends Module {
    public AutoTrade() { super("AutoTrade", Category.PLAYER, "Sells and buys what is on your lists as soon as a villager is open; .trade calls on all of them"); }

    private int wait, stuck;

    @Override public void selfSettings() {
        settings.addStringSetting("sell", "wheat,carrot,potato,beetroot,pumpkin,melon,paper,stick,rotten_flesh,string", "Items to sell for emeralds, separated by commas");
        settings.addStringSetting("buy", "", "Items to buy, separated by commas. An enchantment such as mending buys the book");
        addNumberSetting("maxPrice", 20, 1, 64, "Most emeralds to pay for one trade");
        addNumberSetting("keep", 0, 0, 64, "How many of each item not to sell");
        addNumberSetting("delay", 4, 1, 20, "Ticks between trades");
        addBooleanSetting("close", true, "Close the villager once there is nothing more to trade");
    }

    @Override public void onEnable() { wait = stuck = 0; }

    @Override public void onUpdate() {
        if (mc.player == null || mc.gameMode == null || mc.getConnection() == null || !(mc.player.containerMenu instanceof MerchantMenu menu)) { wait = 6; stuck = 0; return; }
        // The offers come a moment after the window does.
        if (wait-- > 0 || !AgalarHackClient.UTILITY_ACTIONS.claimContainer("autotrade", 20)) return;
        wait = (int) getNumberSetting("delay", 4);
        ItemStack result = menu.getSlot(2).getItem();
        if (!result.isEmpty() && room(result) && stuck < 3) {
            // Goes on by itself for as long as there is enough to pay with.
            int before = mc.player.getInventory().countItem(result.getItem());
            mc.gameMode.handleContainerInput(menu.containerId, 2, 0, ContainerInput.QUICK_MOVE, mc.player);
            stuck = mc.player.getInventory().countItem(result.getItem()) > before ? 0 : stuck + 1;
            return;
        }
        stuck = 0;
        Set<String> sell = ItemIdList.parse(getStringSetting("sell", "")), buy = ItemIdList.parse(getStringSetting("buy", ""));
        for (int index = 0; index < menu.getOffers().size(); index++) {
            MerchantOffer offer = menu.getOffers().get(index);
            if (offer.isOutOfStock() || !wanted(offer, sell, buy) || !affordable(offer) || !room(offer.getResult())) continue;
            menu.setSelectionHint(index);
            menu.tryMoveItems(index);
            mc.getConnection().send(new ServerboundSelectTradePacket(index));
            return;
        }
        if (getBooleanSetting("close", true)) mc.player.closeContainer();
    }

    private boolean wanted(MerchantOffer offer, Set<String> sell, Set<String> buy) {
        ItemStack result = offer.getResult(), cost = offer.getCostA();
        if (result.is(Items.EMERALD)) return sell.contains(id(cost)) && mc.player.getInventory().countItem(cost.getItem()) - cost.getCount() >= getNumberSetting("keep", 0);
        if (cost.is(Items.EMERALD) && cost.getCount() > getNumberSetting("maxPrice", 20)) return false;
        if (buy.contains(id(result))) return true;
        var enchantments = result.get(DataComponents.STORED_ENCHANTMENTS);
        return enchantments != null && enchantments.keySet().stream().anyMatch(enchantment -> enchantment.unwrapKey().map(key -> buy.contains(key.identifier().toString())).orElse(false));
    }

    private static String id(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(); }

    private boolean affordable(MerchantOffer offer) {
        ItemStack first = offer.getCostA(), second = offer.getCostB();
        return mc.player.getInventory().countItem(first.getItem()) >= first.getCount() && (second.isEmpty() || mc.player.getInventory().countItem(second.getItem()) >= second.getCount());
    }

    private boolean room(ItemStack stack) { return mc.player.getInventory().getFreeSlot() >= 0 || mc.player.getInventory().getSlotWithRemainingSpace(stack) >= 0; }
}
