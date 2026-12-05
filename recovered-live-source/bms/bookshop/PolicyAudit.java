/*
 * Decompiled with CFR 0.152.
 */
package bms.bookshop;

import bms.bookshop.BMSBookShop;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.advancedplugins.ae.Core;
import net.advancedplugins.ae.api.AEAPI;
import net.advancedplugins.ae.api.EnchantApplyEvent;
import net.advancedplugins.ae.api.ItemApplyEvent;
import net.advancedplugins.ae.globallisteners.listeners.ClickListener;
import net.advancedplugins.ae.items.AEItem;
import net.advancedplugins.ae.items.item.BlackScroll;
import net.advancedplugins.ae.utils.nbt.NBTapi;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.RegisteredListener;

final class PolicyAudit {
    PolicyAudit() {
    }

    static void run(BMSBookShop bMSBookShop) throws Exception {
        ItemStack itemStack = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta itemMeta = itemStack.getItemMeta();
        itemMeta.setLore(List.of("\u00a77Synthetic policy audit"));
        itemStack.setItemMeta(itemMeta);
        ItemStack itemStack2 = itemStack = AEAPI.applyEnchant((String)"lifesteal", (int)5, (ItemStack)itemStack);
        BlackScroll blackScroll = (BlackScroll)Core.getItemLoader().getItem(BlackScroll.class);
        ItemStack itemStack3 = blackScroll.build();
        BMSBookShop.require(NBTapi.contains((String)"blackscroll", (ItemStack)itemStack3), "Native extraction item tag mismatch");
        byte[] byArray = itemStack2.serializeAsBytes();
        byte[] byArray2 = itemStack3.serializeAsBytes();
        Inventory inventory = Bukkit.createInventory(null, (int)9, (String)"Synthetic extraction audit");
        PlayerInventory playerInventory = (PlayerInventory)Proxy.newProxyInstance(PlayerInventory.class.getClassLoader(), new Class[]{PlayerInventory.class}, (object, method, objectArray) -> {
            ItemStack[] itemStackArray;
            switch (method.getName()) {
                case "getItem": {
                    itemStackArray = itemStack2;
                    break;
                }
                case "getSize": {
                    itemStackArray = 41;
                    break;
                }
                case "getContents": {
                    ItemStack[] itemStackArray2 = new ItemStack[1];
                    itemStackArray = itemStackArray2;
                    itemStackArray2[0] = itemStack2;
                    break;
                }
                case "getHeldItemSlot": {
                    itemStackArray = 0;
                    break;
                }
                default: {
                    throw new IllegalStateException("Audit attempted player inventory operation " + method.getName());
                }
            }
            return itemStackArray;
        });
        Player player = (Player)Proxy.newProxyInstance(Player.class.getClassLoader(), new Class[]{Player.class}, (object, method, objectArray) -> switch (method.getName()) {
            case "getUniqueId" -> UUID.fromString("84c44ea6-fd95-4798-ac0d-cb49a685f4b8");
            case "getInventory" -> playerInventory;
            case "getWorld" -> Bukkit.getWorld((String)"spawn");
            case "sendMessage", "updateInventory" -> null;
            default -> throw new IllegalStateException("Audit attempted player operation " + method.getName());
        });
        InventoryView inventoryView = (InventoryView)Proxy.newProxyInstance(InventoryView.class.getClassLoader(), new Class[]{InventoryView.class}, (object, method, objectArray) -> switch (method.getName()) {
            case "getTopInventory" -> inventory;
            case "getBottomInventory" -> playerInventory;
            case "getPlayer" -> player;
            case "getCursor" -> itemStack3;
            case "getType" -> InventoryType.CHEST;
            case "getItem" -> itemStack2;
            case "convertSlot" -> Integer.valueOf(0);
            case "getInventory" -> playerInventory;
            case "getSlotType" -> InventoryType.SlotType.CONTAINER;
            case "countSlots" -> Integer.valueOf(50);
            default -> throw new IllegalStateException("Audit attempted inventory operation " + method.getName());
        });
        InventoryClickEvent inventoryClickEvent = new InventoryClickEvent(inventoryView, InventoryType.SlotType.CONTAINER, 9, ClickType.LEFT, InventoryAction.SWAP_WITH_CURSOR);
        bMSBookShop.early(inventoryClickEvent);
        BMSBookShop.require(inventoryClickEvent.isCancelled(), "Extraction was not blocked");
        RegisteredListener registeredListener2 = Arrays.stream(InventoryClickEvent.getHandlerList().getRegisteredListeners()).filter(registeredListener -> registeredListener.getListener() instanceof ClickListener).findFirst().orElseThrow();
        registeredListener2.callEvent((Event)inventoryClickEvent);
        ItemApplyEvent itemApplyEvent = new ItemApplyEvent(player, itemStack2, 0, (AEItem)blackScroll, itemStack3);
        bMSBookShop.extractNative(itemApplyEvent);
        BMSBookShop.require(itemApplyEvent.isCancelled(), "Native extraction event not blocked");
        BMSBookShop.require(Arrays.equals(byArray, itemStack2.serializeAsBytes()) && Arrays.equals(byArray2, itemStack3.serializeAsBytes()), "Native extraction changed the protected item or scroll");
        ItemStack itemStack4 = bMSBookShop.create("lifesteal", null);
        EnchantApplyEvent enchantApplyEvent = new EnchantApplyEvent(AEAPI.getEnchantmentInstance((String)"lifesteal"), itemStack2, 5, player, itemStack4, true);
        bMSBookShop.apply(enchantApplyEvent);
        BMSBookShop.require(!enchantApplyEvent.isCancelled(), "Purchased book application blocked");
        ItemStack itemStack5 = AEAPI.createEnchantmentBook((String)"lifesteal", (int)5, (int)100, (int)0, null);
        EnchantApplyEvent enchantApplyEvent2 = new EnchantApplyEvent(AEAPI.getEnchantmentInstance((String)"lifesteal"), itemStack2, 5, player, itemStack5, true);
        bMSBookShop.apply(enchantApplyEvent2);
        BMSBookShop.require(enchantApplyEvent2.isCancelled(), "Free book application accepted");
    }
}

