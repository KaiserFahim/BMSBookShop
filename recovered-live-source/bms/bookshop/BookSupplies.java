/*
 * Decompiled with CFR 0.152.
 */
package bms.bookshop;

import bms.bookshop.BMSBookShop;
import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.advancedplugins.ae.Core;
import net.advancedplugins.ae.api.AEAPI;
import net.advancedplugins.ae.api.EnchantApplyEvent;
import net.advancedplugins.ae.enchanthandler.enchantments.AdvancedGroup;
import net.advancedplugins.ae.items.AEItem;
import net.advancedplugins.ae.items.item.BlackScroll;
import net.advancedplugins.ae.items.item.BlockTrack;
import net.advancedplugins.ae.items.item.FishTrack;
import net.advancedplugins.ae.items.item.MobTracker;
import net.advancedplugins.ae.items.item.RenameTag;
import net.advancedplugins.ae.items.item.SlotIncreaser;
import net.advancedplugins.ae.items.item.StatTrack;
import net.advancedplugins.ae.items.item.TransmogScroll;
import net.advancedplugins.ae.utils.nbt.NBTapi;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

final class BookSupplies
implements Listener {
    final BMSBookShop shop;
    final NamespacedKey utility;
    final NamespacedKey proof;

    BookSupplies(BMSBookShop bMSBookShop) {
        this.shop = bMSBookShop;
        this.utility = new NamespacedKey((Plugin)bMSBookShop, "utility");
        this.proof = new NamespacedKey((Plugin)bMSBookShop, "applied_book_receipts");
    }

    AEItem nativeItem(String string) {
        return switch (string) {
            case "blocktrack" -> Core.getItemLoader().getItem(BlockTrack.class);
            case "renametag" -> Core.getItemLoader().getItem(RenameTag.class);
            case "slot_increaser" -> Core.getItemLoader().getItem(SlotIncreaser.class);
            case "revelation" -> Core.getItemLoader().getItem(TransmogScroll.class);
            case "extraction" -> Core.getItemLoader().getItem(BlackScroll.class);
            case "fisherman" -> Core.getItemLoader().getItem(FishTrack.class);
            case "warrior" -> Core.getItemLoader().getItem(StatTrack.class);
            case "slayer" -> Core.getItemLoader().getItem(MobTracker.class);
            default -> null;
        };
    }

    ItemStack create(String string2) {
        ItemStack itemStack;
        AEItem aEItem = this.nativeItem(string2);
        ItemStack itemStack2 = itemStack = string2.equals("universal_book") ? new ItemStack(Material.ENCHANTED_BOOK) : Objects.requireNonNull(aEItem, "Missing utility " + string2).build().clone();
        if (string2.equals("slot_increaser")) {
            itemStack = ((SlotIncreaser)aEItem).buildFor(AdvancedGroup.matchGroup((String)"SIMPLE")).clone();
        }
        ItemMeta itemMeta = itemStack.getItemMeta();
        itemMeta.setDisplayName("\u00a7b\u00a7l" + this.shop.getConfig().getString("utilities." + string2 + ".name"));
        itemMeta.setLore(this.shop.getConfig().getStringList("utilities." + string2 + ".lore").stream().map(string -> ChatColor.translateAlternateColorCodes((char)'&', (String)string)).toList());
        itemMeta.getPersistentDataContainer().set(this.utility, PersistentDataType.STRING, (Object)string2);
        itemStack.setItemMeta(itemMeta);
        itemStack.setAmount(1);
        return itemStack;
    }

    String utility(ItemStack itemStack) {
        return itemStack == null || !itemStack.hasItemMeta() ? null : (String)itemStack.getItemMeta().getPersistentDataContainer().get(this.utility, PersistentDataType.STRING);
    }

    Map<String, String> proofs(ItemStack itemStack) {
        LinkedHashMap<String, String> linkedHashMap = new LinkedHashMap<String, String>();
        if (itemStack == null || !itemStack.hasItemMeta()) {
            return linkedHashMap;
        }
        String string = (String)itemStack.getItemMeta().getPersistentDataContainer().get(this.proof, PersistentDataType.STRING);
        if (string == null) {
            return linkedHashMap;
        }
        for (String string2 : string.split(";")) {
            int n = string2.indexOf(61);
            if (n <= 0) continue;
            linkedHashMap.put(string2.substring(0, n), string2.substring(n + 1));
        }
        return linkedHashMap;
    }

    void proofs(ItemStack itemStack, Map<String, String> map) {
        ItemMeta itemMeta = itemStack.getItemMeta();
        if (map.isEmpty()) {
            itemMeta.getPersistentDataContainer().remove(this.proof);
        } else {
            itemMeta.getPersistentDataContainer().set(this.proof, PersistentDataType.STRING, (Object)String.join((CharSequence)";", map.entrySet().stream().map(entry -> (String)entry.getKey() + "=" + (String)entry.getValue()).toList()));
        }
        itemStack.setItemMeta(itemMeta);
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void applied(EnchantApplyEvent enchantApplyEvent) {
        if (!this.shop.restricted(enchantApplyEvent.getEnchantment().getPath()) || !this.shop.purchased(enchantApplyEvent.getBook()) || AEAPI.isCustomEnchantBook((ItemStack)enchantApplyEvent.getItemStack())) {
            return;
        }
        Map<String, String> map = this.proofs(enchantApplyEvent.getItemStack());
        String string = (String)enchantApplyEvent.getBook().getItemMeta().getPersistentDataContainer().get(this.shop.receipt, PersistentDataType.STRING);
        map.put(enchantApplyEvent.getEnchantment().getPath(), AEAPI.getBookEnchantmentLevel((ItemStack)enchantApplyEvent.getBook()) + ":" + string);
        this.proofs(enchantApplyEvent.getItemStack(), map);
    }

    boolean owns(ItemStack itemStack, String string, int n) {
        String string2 = this.proofs(itemStack).get(string);
        if (string2 == null || !string2.startsWith(n + ":")) {
            return false;
        }
        try {
            UUID.fromString(string2.substring(string2.indexOf(58) + 1));
            return true;
        }
        catch (Exception exception) {
            return false;
        }
    }

    List<String> eligible(ItemStack itemStack) {
        HashMap hashMap = AEAPI.getEnchantmentsOnItem((ItemStack)itemStack);
        return hashMap.keySet().stream().filter(string -> AEAPI.getEnchantmentInstance((String)string).isRemovable()).filter(string -> !this.shop.restricted((String)string) || this.owns(itemStack, (String)string, (Integer)hashMap.get(string))).toList();
    }

    Extraction extract(ItemStack itemStack, String string, Player player) {
        BMSBookShop.require(this.eligible(itemStack).contains(string), "Nothing can be extracted from this item.");
        int n = AEAPI.getEnchantLevel((String)string, (ItemStack)itemStack);
        ItemStack itemStack2 = AEAPI.removeEnchantment((ItemStack)itemStack.clone(), (String)string);
        Map<String, String> map = this.proofs(itemStack2);
        map.remove(string);
        this.proofs(itemStack2, map);
        ItemStack itemStack3 = this.shop.restricted(string) ? this.shop.createAtLevel(string, n, player) : AEAPI.createEnchantmentBook((String)string, (int)n, (int)100, (int)0, (Player)player);
        BMSBookShop.require(!AEAPI.hasCustomEnchant((String)string, (ItemStack)itemStack2) && n == AEAPI.getBookEnchantmentLevel((ItemStack)itemStack3), "Extraction could not finish safely");
        return new Extraction(itemStack2, itemStack3);
    }

    ItemStack extraSlot(ItemStack itemStack) {
        String string3;
        boolean bl = AEAPI.getAllEnchantments().stream().anyMatch(string -> AEAPI.isApplicable((Material)itemStack.getType(), (String)string));
        BMSBookShop.require(bl, "This item cannot hold custom enchantments.");
        YamlConfiguration yamlConfiguration = YamlConfiguration.loadConfiguration((File)new File(this.shop.getDataFolder().getParentFile(), "AdvancedEnchantments/config.yml"));
        BMSBookShop.require(yamlConfiguration.getBoolean("slots.enabled", true), "Custom enchantment slots are unavailable.");
        if (yamlConfiguration.getBoolean("enchantLimitation.enabled", true) && itemStack.hasItemMeta() && itemStack.getItemMeta().hasLore()) {
            string3 = ChatColor.translateAlternateColorCodes((char)'&', (String)yamlConfiguration.getString("enchantLimitation.lore", "&c&lUnmodifiable"));
            BMSBookShop.require(itemStack.getItemMeta().getLore().stream().noneMatch(string2 -> string2.contains(string3)), "This item cannot be modified.");
        }
        BMSBookShop.require((string3 = yamlConfiguration.getString("enchantLimitation.NBT-tag", "")).isBlank() || !NBTapi.containsExternal((String)string3, (ItemStack)itemStack), "This item cannot be modified.");
        int n = AEAPI.getTotalSlots((ItemStack)itemStack);
        int n2 = yamlConfiguration.getInt("slots.max-increase-of-slots", 13);
        BMSBookShop.require(n < n2, "This item already has the maximum " + n2 + " slots.");
        ItemStack itemStack2 = AEAPI.applyOrb((ItemStack)itemStack.clone(), (int)(n + 1));
        BMSBookShop.require(AEAPI.getTotalSlots((ItemStack)itemStack2) == n + 1, "Slot upgrade could not finish safely");
        return itemStack2;
    }

    boolean handle(InventoryClickEvent inventoryClickEvent) {
        int n;
        boolean bl;
        String string = this.utility(inventoryClickEvent.getCursor());
        if (string == null) {
            return false;
        }
        if (inventoryClickEvent.isCancelled()) {
            return true;
        }
        HumanEntity humanEntity = inventoryClickEvent.getWhoClicked();
        if (!(humanEntity instanceof Player)) {
            return true;
        }
        Player player = (Player)humanEntity;
        if (inventoryClickEvent.getClickedInventory() != player.getInventory() || inventoryClickEvent.getView().getType() != InventoryType.CRAFTING) {
            inventoryClickEvent.setCancelled(true);
            player.sendMessage("\u00a7eUse this item from your normal player inventory.");
            return true;
        }
        boolean bl2 = bl = string.equals("universal_book") || string.equals("slot_increaser");
        if (!bl && !string.equals("extraction")) {
            return false;
        }
        inventoryClickEvent.setCancelled(true);
        ItemStack itemStack = inventoryClickEvent.getCurrentItem();
        ItemStack itemStack2 = inventoryClickEvent.getCursor();
        if (itemStack == null || itemStack.getType().isAir()) {
            return true;
        }
        if (!inventoryClickEvent.isLeftClick() && !inventoryClickEvent.isRightClick() || inventoryClickEvent.isShiftClick() || itemStack.getAmount() != 1) {
            player.sendMessage("\u00a7eDrag this onto one equipment item.");
            return true;
        }
        ItemStack itemStack3 = itemStack.clone();
        ItemStack itemStack4 = itemStack2.clone();
        int n2 = n = string.equals("extraction") ? player.getInventory().firstEmpty() : -1;
        if (string.equals("extraction") && n < 0) {
            player.sendMessage("\u00a7cMake one empty slot for the extracted book. The rune was not used.");
            return true;
        }
        ItemStack itemStack5 = null;
        try {
            ItemStack itemStack6;
            ItemStack itemStack7;
            if (bl) {
                itemStack7 = this.extraSlot(itemStack);
            } else {
                itemStack6 = this.eligible(itemStack);
                BMSBookShop.require(!itemStack6.isEmpty(), "Nothing can be extracted from this item.");
                Extraction extraction = this.extract(itemStack, (String)itemStack6.get(ThreadLocalRandom.current().nextInt(itemStack6.size())), player);
                itemStack7 = extraction.gear();
                itemStack5 = extraction.book();
            }
            itemStack6 = itemStack2.clone();
            itemStack6.setAmount(itemStack2.getAmount() - 1);
            inventoryClickEvent.setCurrentItem(itemStack7);
            player.setItemOnCursor(itemStack6.getAmount() == 0 ? null : itemStack6);
            if (itemStack5 != null) {
                player.getInventory().setItem(n, itemStack5);
            }
            player.sendMessage(bl ? "\u00a7aAdded one custom enchantment slot. Total: \u00a7f" + AEAPI.getTotalSlots((ItemStack)itemStack7) : "\u00a7aRecovered \u00a7f" + AEAPI.getBookEnchantment((ItemStack)itemStack5) + " " + AEAPI.getBookEnchantmentLevel((ItemStack)itemStack5) + "\u00a7a into one book.");
        }
        catch (Exception exception) {
            ItemStack itemStack8;
            inventoryClickEvent.setCurrentItem(itemStack3);
            player.setItemOnCursor(itemStack4);
            if (itemStack5 != null && (itemStack8 = player.getInventory().getItem(n)) != null && itemStack8.isSimilar(itemStack5)) {
                player.getInventory().setItem(n, null);
            }
            player.sendMessage("\u00a7c" + exception.getMessage());
        }
        return true;
    }

    void audit() throws Exception {
        Object object;
        String string2;
        for (String string2 : this.shop.getConfig().getConfigurationSection("utilities").getKeys(false)) {
            BMSBookShop.require(string2.equals(this.utility((ItemStack)(object = this.create(string2)))) && object.getAmount() == 1, "Utility identity mismatch");
            if (string2.equals("universal_book")) continue;
            BMSBookShop.require(NBTapi.contains((String)this.nativeItem((String)string2).nbtKey, (ItemStack)object), "Native utility tag missing " + string2);
        }
        BMSBookShop.require("1".equals(NBTapi.get((String)this.nativeItem((String)"slot_increaser").nbtKey, (ItemStack)this.create("slot_increaser"))), "Native socket must add one slot");
        ItemStack itemStack = new ItemStack(Material.DIAMOND_SWORD);
        string2 = itemStack.getItemMeta();
        string2.setLore(List.of("\u00a77Synthetic supply audit"));
        itemStack.setItemMeta((ItemMeta)string2);
        object = itemStack.serializeAsBytes();
        ItemStack itemStack2 = this.extraSlot(itemStack);
        BMSBookShop.require(AEAPI.getTotalSlots((ItemStack)itemStack2) == AEAPI.getTotalSlots((ItemStack)itemStack) + 1 && Arrays.equals((byte[])object, itemStack.serializeAsBytes()), "Slot change was not +1 or changed original");
        ItemStack itemStack3 = AEAPI.applyOrb((ItemStack)itemStack.clone(), (int)13);
        boolean bl = false;
        try {
            this.extraSlot(itemStack3);
        }
        catch (IllegalStateException illegalStateException) {
            bl = true;
        }
        BMSBookShop.require(bl, "Slot cap not enforced");
        ItemStack itemStack4 = this.shop.create("lifesteal", null);
        EnchantApplyEvent enchantApplyEvent = new EnchantApplyEvent(AEAPI.getEnchantmentInstance((String)"lifesteal"), itemStack, 5, null, itemStack4, true);
        this.applied(enchantApplyEvent);
        ItemStack itemStack5 = AEAPI.applyEnchant((String)"lifesteal", (int)5, (ItemStack)itemStack.clone());
        BMSBookShop.require(this.owns(itemStack5, "lifesteal", 5), "Purchase ownership did not survive native enchanting");
        byte[] byArray = itemStack5.serializeAsBytes();
        Extraction extraction = this.extract(itemStack5, "lifesteal", null);
        BMSBookShop.require(this.shop.purchased(extraction.book()) && !AEAPI.hasCustomEnchant((String)"lifesteal", (ItemStack)extraction.gear()) && Arrays.equals(byArray, itemStack5.serializeAsBytes()), "Recovery copied enchant or altered original");
        ItemStack itemStack6 = AEAPI.applyEnchant((String)"lifesteal", (int)5, (ItemStack)new ItemStack(Material.DIAMOND_SWORD));
        BMSBookShop.require(!this.eligible(itemStack6).contains("lifesteal"), "Unpurchased gear was eligible for protected recovery");
    }

    record Extraction(ItemStack gear, ItemStack book) {
    }
}

