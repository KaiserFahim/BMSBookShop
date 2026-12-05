/*
 * Decompiled with CFR 0.152.
 */
package bms.bookshop;

import bms.bookshop.BookSupplies;
import bms.bookshop.Checkout;
import bms.bookshop.PolicyAudit;
import java.io.File;
import java.lang.invoke.CallSite;
import java.lang.reflect.Field;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.advancedplugins.ae.api.AEAPI;
import net.advancedplugins.ae.api.EnchantApplyEvent;
import net.advancedplugins.ae.api.ItemApplyEvent;
import net.advancedplugins.ae.enchanthandler.enchantments.AdvancedEnchantment;
import net.advancedplugins.ae.features.alchemist.AlchemistInventory;
import net.advancedplugins.ae.items.item.BlackScroll;
import net.advancedplugins.ae.utils.nbt.NBTapi;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.illustro.pixelprofile.currency.CurrencyManager;

public final class BMSBookShop
extends JavaPlugin
implements Listener,
CommandExecutor {
    CurrencyManager currencies;
    BookSupplies supplies;
    NamespacedKey receipt;
    NamespacedKey identity;
    NamespacedKey bookLevel;
    final Map<UUID, Long> clicks = new HashMap<UUID, Long>();
    final Map<UUID, Long> messages = new HashMap<UUID, Long>();

    public void onEnable() {
        this.saveDefaultConfig();
        this.receipt = new NamespacedKey((Plugin)this, "purchase_receipt");
        this.identity = new NamespacedKey((Plugin)this, "enchantment");
        this.bookLevel = new NamespacedKey((Plugin)this, "level");
        try {
            Plugin plugin = Bukkit.getPluginManager().getPlugin("PixelProfiler");
            Field field = plugin.getClass().getDeclaredField("currencyManager");
            field.setAccessible(true);
            this.currencies = (CurrencyManager)field.get(plugin);
            if (this.currencies == null || !this.currencies.registry().has("shard")) {
                throw new IllegalStateException("Shard currency unavailable");
            }
        }
        catch (Exception exception) {
            this.getLogger().log(Level.SEVERE, "Book shop cannot start safely", exception);
            Bukkit.getPluginManager().disablePlugin((Plugin)this);
            return;
        }
        this.getCommand("bmsbooks").setExecutor((CommandExecutor)this);
        Bukkit.getPluginManager().registerEvents((Listener)this, (Plugin)this);
        this.supplies = new BookSupplies(this);
        Bukkit.getPluginManager().registerEvents((Listener)this.supplies, (Plugin)this);
        this.getLogger().info("41-book shop policy active. Shard checkout, receipts, extraction and acquisition guards enabled.");
    }

    ConfigurationSection books() {
        return this.getConfig().getConfigurationSection("books");
    }

    boolean restricted(String string) {
        return string != null && this.books().isConfigurationSection(string.toLowerCase(Locale.ROOT));
    }

    String id(ItemStack itemStack) {
        return itemStack != null && !itemStack.getType().isAir() && AEAPI.isCustomEnchantBook((ItemStack)itemStack) ? AEAPI.getBookEnchantment((ItemStack)itemStack) : null;
    }

    boolean protectedBook(ItemStack itemStack) {
        return this.restricted(this.id(itemStack));
    }

    boolean purchased(ItemStack itemStack) {
        String string = this.id(itemStack);
        if (!this.restricted(string) || !itemStack.hasItemMeta()) {
            return false;
        }
        PersistentDataContainer persistentDataContainer = itemStack.getItemMeta().getPersistentDataContainer();
        String string2 = (String)persistentDataContainer.get(this.receipt, PersistentDataType.STRING);
        try {
            UUID.fromString(string2);
        }
        catch (Exception exception) {
            return false;
        }
        return string.equals(persistentDataContainer.get(this.identity, PersistentDataType.STRING)) && Objects.equals(AEAPI.getBookEnchantmentLevel((ItemStack)itemStack), persistentDataContainer.get(this.bookLevel, PersistentDataType.INTEGER));
    }

    ItemStack create(String string, Player player) {
        return this.createAtLevel(string, this.books().getInt(string + ".level"), player);
    }

    ItemStack createAtLevel(String string, int n, Player player) {
        ItemStack itemStack = AEAPI.createEnchantmentBook((String)string, (int)n, (int)100, (int)0, (Player)player);
        if (itemStack == null || !string.equals(this.id(itemStack)) || AEAPI.getBookEnchantmentLevel((ItemStack)itemStack) != n) {
            throw new IllegalStateException("Unexpected AE book for " + string);
        }
        ItemMeta itemMeta = itemStack.getItemMeta();
        PersistentDataContainer persistentDataContainer = itemMeta.getPersistentDataContainer();
        persistentDataContainer.set(this.receipt, PersistentDataType.STRING, (Object)UUID.randomUUID().toString());
        persistentDataContainer.set(this.identity, PersistentDataType.STRING, (Object)string);
        persistentDataContainer.set(this.bookLevel, PersistentDataType.INTEGER, (Object)n);
        itemStack.setItemMeta(itemMeta);
        itemStack.setAmount(1);
        return itemStack;
    }

    static void require(boolean bl, String string) {
        if (!bl) {
            throw new IllegalStateException(string);
        }
    }

    void notice(Player player) {
        if (player == null) {
            return;
        }
        long l = System.currentTimeMillis();
        if (l - this.messages.getOrDefault(player.getUniqueId(), 0L) < 1500L) {
            return;
        }
        this.messages.put(player.getUniqueId(), l);
        player.sendMessage("\u00a7cThis book cannot be used.");
    }

    boolean containsProtectedGear(ItemStack itemStack) {
        return itemStack != null && !itemStack.getType().isAir() && AEAPI.getEnchantmentsOnItem((ItemStack)itemStack).keySet().stream().anyMatch(this::restricted);
    }

    boolean extraction(InventoryClickEvent inventoryClickEvent) {
        return inventoryClickEvent.getCursor() != null && NBTapi.contains((String)"blackscroll", (ItemStack)inventoryClickEvent.getCursor()) && this.containsProtectedGear(inventoryClickEvent.getCurrentItem());
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void early(InventoryClickEvent inventoryClickEvent) {
        if (this.supplies != null && this.supplies.handle(inventoryClickEvent)) {
            return;
        }
        HumanEntity humanEntity = inventoryClickEvent.getWhoClicked();
        if (!(humanEntity instanceof Player)) {
            return;
        }
        Player player = (Player)humanEntity;
        if (this.extraction(inventoryClickEvent)) {
            inventoryClickEvent.setCancelled(true);
            this.notice(player);
            return;
        }
        if (inventoryClickEvent.getClickedInventory() == inventoryClickEvent.getView().getTopInventory() && this.protectedBook(inventoryClickEvent.getCurrentItem()) && !this.purchased(inventoryClickEvent.getCurrentItem())) {
            inventoryClickEvent.setCancelled(true);
            this.notice(player);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void extractNative(ItemApplyEvent itemApplyEvent) {
        if (itemApplyEvent.getAeItem() instanceof BlackScroll && this.containsProtectedGear(itemApplyEvent.getItemStack())) {
            itemApplyEvent.setCancelled(true);
            this.notice(itemApplyEvent.getPlayer());
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void late(InventoryClickEvent inventoryClickEvent) {
        if (this.extraction(inventoryClickEvent)) {
            inventoryClickEvent.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.LOWEST, ignoreCancelled=true)
    public void pickup(EntityPickupItemEvent entityPickupItemEvent) {
        LivingEntity livingEntity = entityPickupItemEvent.getEntity();
        if (livingEntity instanceof Player) {
            Player player = (Player)livingEntity;
            if (this.protectedBook(entityPickupItemEvent.getItem().getItemStack()) && !this.purchased(entityPickupItemEvent.getItem().getItemStack())) {
                entityPickupItemEvent.setCancelled(true);
                this.notice(player);
            }
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void apply(EnchantApplyEvent enchantApplyEvent) {
        if (this.restricted(enchantApplyEvent.getEnchantment().getPath()) && !this.purchased(enchantApplyEvent.getBook())) {
            enchantApplyEvent.setCancelled(true);
            this.notice(enchantApplyEvent.getPlayer());
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void anvil(PrepareAnvilEvent prepareAnvilEvent) {
        if (this.protectedBook(prepareAnvilEvent.getResult()) && !this.purchased(prepareAnvilEvent.getResult())) {
            prepareAnvilEvent.setResult(null);
        }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void alchemist(InventoryOpenEvent inventoryOpenEvent) {
        if (AlchemistInventory.isAlchemistInventory((InventoryView)inventoryOpenEvent.getView())) {
            inventoryOpenEvent.setCancelled(true);
            HumanEntity humanEntity = inventoryOpenEvent.getPlayer();
            if (humanEntity instanceof Player) {
                Player player = (Player)humanEntity;
                player.sendMessage("\u00a7eBook combining is currently unavailable.");
            }
        }
    }

    public boolean onCommand(CommandSender commandSender, Command command, String string, String[] stringArray) {
        ItemStack itemStack;
        if (stringArray.length > 0 && stringArray[0].equalsIgnoreCase("reload")) {
            if (!commandSender.hasPermission("bmsbooks.admin")) {
                return true;
            }
            try {
                YamlConfiguration yamlConfiguration = YamlConfiguration.loadConfiguration((File)new File(this.getDataFolder(), "config.yml"));
                BMSBookShop.require(yamlConfiguration.getConfigurationSection("books").getKeys(false).equals(this.books().getKeys(false)), "The protected enchantment set must remain unchanged");
                for (String string2 : this.books().getKeys(false)) {
                    BMSBookShop.require(yamlConfiguration.getInt("books." + string2 + ".price") >= 50, "Prices must be at least 50 Shards");
                }
                this.reloadConfig();
                for (String string2 : List.of("enchantment_books", "enchantment_books_2", "enchantment_books_3")) {
                    int n;
                    List list;
                    String string3;
                    File file = new File(this.getDataFolder().getParentFile(), "PixelProfiler/shops/market/" + string2 + ".yml");
                    YamlConfiguration yamlConfiguration2 = YamlConfiguration.loadConfiguration((File)file);
                    for (String string4 : this.books().getKeys(false)) {
                        string3 = "items.book_" + string4 + ".lore";
                        if (!yamlConfiguration2.contains(string3)) continue;
                        list = yamlConfiguration2.getStringList(string3);
                        for (n = 0; n < list.size(); ++n) {
                            if (!((String)list.get(n)).startsWith("&7Price:")) continue;
                            list.set(n, "&7Price: &b" + String.format(Locale.US, "%,d", this.books().getInt(string4 + ".price")) + " Shards");
                        }
                        yamlConfiguration2.set(string3, (Object)list);
                    }
                    for (String string4 : this.getConfig().getConfigurationSection("utilities").getKeys(false)) {
                        string3 = "items.utility_" + string4 + ".lore";
                        if (!yamlConfiguration2.contains(string3)) continue;
                        list = yamlConfiguration2.getStringList(string3);
                        for (n = 0; n < list.size(); ++n) {
                            if (!((String)list.get(n)).startsWith("&7Price:")) continue;
                            list.set(n, "&7Price: &b" + String.format(Locale.US, "%,d", this.getConfig().getInt("utilities." + string4 + ".price")) + " Shards");
                        }
                        yamlConfiguration2.set(string3, (Object)list);
                    }
                    yamlConfiguration2.save(file);
                }
                Bukkit.dispatchCommand((CommandSender)Bukkit.getConsoleSender(), (String)"pishop reload");
                commandSender.sendMessage("Enchantment book prices reloaded and shop menus synchronized.");
            }
            catch (Exception exception) {
                commandSender.sendMessage("Book price reload failed: " + exception.getMessage());
            }
            return true;
        }
        if (stringArray.length > 0 && stringArray[0].equalsIgnoreCase("sources")) {
            if (commandSender.hasPermission("bmsbooks.admin")) {
                this.sources(commandSender);
            }
            return true;
        }
        if (stringArray.length > 0 && stringArray[0].equalsIgnoreCase("audit")) {
            if (commandSender.hasPermission("bmsbooks.admin")) {
                this.audit(commandSender);
            }
            return true;
        }
        if (!(commandSender instanceof Player)) {
            commandSender.sendMessage("Use bmsbooks audit for verification.");
            return true;
        }
        final Player player = (Player)commandSender;
        if (stringArray.length == 0) {
            Bukkit.dispatchCommand((CommandSender)player, (String)"shop market/enchantment_books");
            return true;
        }
        if (stringArray.length != 2 || !Set.of("buy", "buyitem").contains(stringArray[0].toLowerCase(Locale.ROOT))) {
            player.sendMessage("\u00a7eOpen /shop > Enchantment Books to purchase a book.");
            return true;
        }
        boolean bl = stringArray[0].equalsIgnoreCase("buyitem");
        final String string5 = stringArray[1].toLowerCase(Locale.ROOT);
        if (!(!bl ? this.restricted(string5) : this.getConfig().isConfigurationSection("utilities." + string5))) {
            player.sendMessage("\u00a7cThat book is not sold here.");
            return true;
        }
        if (!Bukkit.isPrimaryThread()) {
            return true;
        }
        long l = System.currentTimeMillis();
        if (l - this.clicks.getOrDefault(player.getUniqueId(), 0L) < this.getConfig().getLong("purchase-cooldown-ms", 1000L)) {
            return true;
        }
        this.clicks.put(player.getUniqueId(), l);
        if (!this.currencies.loaded(player.getUniqueId())) {
            player.sendMessage("\u00a7eYour currency is still loading. Try again shortly.");
            return true;
        }
        final int n = player.getInventory().firstEmpty();
        if (n < 0) {
            player.sendMessage("\u00a7cMake one empty inventory slot before buying. No Shards were taken.");
            return true;
        }
        final int n2 = this.getConfig().getInt((bl ? "utilities." : "books.") + string5 + ".price");
        if (n2 < 50) {
            player.sendMessage("\u00a7cThis book's price is unavailable.");
            return true;
        }
        try {
            itemStack = bl ? this.supplies.create(string5) : this.create(string5, player);
        }
        catch (Exception exception) {
            this.getLogger().log(Level.SEVERE, "Cannot prepare book " + string5, exception);
            player.sendMessage("\u00a7cThis book is temporarily unavailable. No Shards were taken.");
            return true;
        }
        Checkout.Result result = Checkout.run(n2, new Checkout.Transaction(){
            final /* synthetic */ BMSBookShop this$0;
            {
                BMSBookShop bMSBookShop2 = bMSBookShop;
                Objects.requireNonNull(bMSBookShop2);
                this.this$0 = bMSBookShop2;
            }

            @Override
            public boolean hasSpace() {
                ItemStack itemStack2 = player.getInventory().getItem(n);
                return itemStack2 == null || itemStack2.getType().isAir();
            }

            @Override
            public boolean debit() {
                return this.this$0.currencies.take(player, "shard", (double)n2, "enchantment_book:" + string5, "BMSBookShop");
            }

            @Override
            public void deliver() {
                player.getInventory().setItem(n, itemStack);
                BMSBookShop.require(itemStack.isSimilar(player.getInventory().getItem(n)), "Book delivery did not match");
            }

            @Override
            public void rollbackDelivery() {
                ItemStack itemStack2 = player.getInventory().getItem(n);
                if (itemStack2 != null && itemStack.isSimilar(itemStack2)) {
                    player.getInventory().setItem(n, null);
                }
            }

            @Override
            public void refund() {
                this.this$0.currencies.give(player, "shard", (double)n2, "enchantment_book_refund:" + string5, "BMSBookShop");
                this.this$0.getLogger().warning("Book checkout refunded for " + player.getName() + " / " + string5);
            }
        });
        if (result != Checkout.Result.SUCCESS) {
            player.sendMessage((String)(result == Checkout.Result.INSUFFICIENT ? "\u00a7cYou need \u00a7f" + n2 + " Shards \u00a7cfor this book." : (result == Checkout.Result.FULL ? "\u00a7cMake an empty slot. No Shards were taken." : "\u00a7cThe purchase could not finish. Your Shards were refunded.")));
            return true;
        }
        this.getLogger().info("Purchased " + string5 + " " + this.books().getInt(string5 + ".level") + " for " + n2 + " Shards by " + player.getName());
        player.sendMessage("\u00a7aPurchased \u00a7f" + this.getConfig().getString((bl ? "utilities." : "books.") + string5 + ".name") + (String)(bl ? "" : " " + this.books().getInt(string5 + ".level")) + " \u00a7afor \u00a7b" + n2 + " Shards\u00a7a." + (bl ? " Quantity: 1." : " 100% success, 0% destruction."));
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.2f);
        return true;
    }

    void sources(CommandSender commandSender) {
        try {
            Path path2 = this.getDataFolder().getParentFile().toPath();
            List<String> list = List.of("ExcellentCrates/crates", "ExcellentCrates/milestones.yml", "AnotherLevelBattlePass/Rewards", "PixelProfiler/kits", "ExcellentQuests/quests", "ExcellentQuests/milestones", "ExcellentQuests/rewards.yml", "Quests/quests", "Quests/items", "MythicMobs/packs", "MythicMobs/items", "MythicMobs/droptables", "MythicMobs/mobs", "MythicMobs/skills", "MythicDungeons/loottables");
            Pattern pattern = Pattern.compile("(?i)(?:advancedenchantments:)?ae\\s+(?:givebook|giverandombook|givercbook|giveitem|give|enchant)\\b|randomenchant(?:ment)?book|ae_enchantment|aebook|blackscroll|rune of extraction");
            ArrayList<CallSite> arrayList = new ArrayList<CallSite>();
            int n = 0;
            for (String string : list) {
                Path path3 = path2.resolve(string);
                if (!Files.exists(path3, new LinkOption[0])) continue;
                Stream<Path> stream = Files.walk(path3, new FileVisitOption[0]);
                try {
                    for (Path path4 : stream.filter(path -> Files.isRegularFile(path, new LinkOption[0])).filter(path -> path.toString().endsWith(".yml")).toList()) {
                        ++n;
                        List<String> list2 = Files.readAllLines(path4);
                        for (int i = 0; i < list2.size(); ++i) {
                            if (list2.get(i).stripLeading().startsWith("#") || !pattern.matcher(list2.get(i)).find()) continue;
                            arrayList.add((CallSite)((Object)(String.valueOf(path2.relativize(path4)) + ":" + (i + 1) + ": " + list2.get(i))));
                        }
                    }
                }
                finally {
                    if (stream == null) continue;
                    stream.close();
                }
            }
            Files.write(this.getDataFolder().toPath().resolve("source-audit.txt"), arrayList, new OpenOption[0]);
            commandSender.sendMessage("BMS BOOK SOURCE AUDIT: yamlFiles=" + n + " relevantLines=" + arrayList.size() + " saved=BMSBookShop/source-audit.txt");
            for (String string : arrayList.stream().limit(35L).toList()) {
                commandSender.sendMessage(string);
            }
        }
        catch (Exception exception) {
            commandSender.sendMessage("BMS BOOK SOURCE AUDIT FAILED: " + String.valueOf(exception));
        }
    }

    void audit(CommandSender commandSender) {
        try {
            ItemStack itemStack;
            AdvancedEnchantment advancedEnchantment;
            String string2;
            BMSBookShop.require(this.books().getKeys(false).size() == 41, "Expected 41 protected enchants");
            int n = 0;
            HashSet<String> hashSet = new HashSet<String>();
            for (String string2 : this.books().getKeys(false)) {
                advancedEnchantment = AEAPI.getEnchantmentInstance((String)string2);
                BMSBookShop.require(advancedEnchantment != null && advancedEnchantment.isEnabled(), "Disabled or missing " + string2);
                BMSBookShop.require(!advancedEnchantment.isAvailableFromEnchanter(), "Random source still includes " + string2);
                BMSBookShop.require(this.books().getInt(string2 + ".price") >= 50, "Invalid price " + string2);
                itemStack = this.create(string2, null);
                BMSBookShop.require(this.purchased(itemStack), "Receipt not accepted " + string2);
                BMSBookShop.require(AEAPI.getSuccessOnBook((ItemStack)itemStack) == 100 && AEAPI.getFailureOnBook((ItemStack)itemStack) == 0, "Unexpected book rates");
                BMSBookShop.require(hashSet.add((String)itemStack.getItemMeta().getPersistentDataContainer().get(this.receipt, PersistentDataType.STRING)), "Duplicate receipt");
                ItemStack itemStack2 = itemStack.clone();
                ItemMeta itemMeta = itemStack2.getItemMeta();
                itemMeta.getPersistentDataContainer().remove(this.receipt);
                itemStack2.setItemMeta(itemMeta);
                BMSBookShop.require(!this.purchased(itemStack2), "Unpurchased copy accepted");
                BMSBookShop.require(!this.purchased(new ItemStack(Material.ENCHANTED_BOOK)), "Vanilla book accepted as purchased AE book");
                ++n;
            }
            BMSBookShop.require(this.currencies.registry().has("shard"), "Shards unavailable");
            PolicyAudit.run(this);
            this.supplies.audit();
            File file = this.getDataFolder().getParentFile();
            string2 = YamlConfiguration.loadConfiguration((File)new File(file, "AdvancedEnchantments/enchantmentTable.yml"));
            BMSBookShop.require(!string2.getBoolean("enabled") && !string2.getBoolean("enchantmentBooks.enabled"), "Custom table source active");
            advancedEnchantment = YamlConfiguration.loadConfiguration((File)new File(file, "AdvancedEnchantments/config.yml"));
            BMSBookShop.require(!advancedEnchantment.getBoolean("commands.alchemist.enabled"), "Alchemist source active");
            itemStack = YamlConfiguration.loadConfiguration((File)new File(file, "AdvancedEnchantments/lootConfiguration.yml"));
            BMSBookShop.require(!itemStack.getBoolean("randomLoot.randomLootEnabled") && !itemStack.getBoolean("villagerTrades.villagerTradesEnabled"), "Natural loot source active");
            commandSender.sendMessage("BMS BOOK SHOP AUDIT PASS: books=" + n + " validLevelsAndPositivePrices=true nativeRandomExclusion=true realAEBooks=true receiptUniqueness=true unpurchasedRejected=true success100Destroy0=true shardManager=true nativeExtractionBlockedWithoutItemLoss=true unpurchasedApplyBlocked=true purchasedApplyAllowed=true naturalSourcesOff=true nineSuppliesNativeTagsValid=true universalPlusOneAndCap13=true purchasedRecoveryRemovesEnchantAndReturnsOneBook=true legacyProtectedGearCannotCreateFreeBooks=true noRealPlayerItemsOrShardsUsed=true");
        }
        catch (Throwable throwable) {
            this.getLogger().log(Level.SEVERE, "Book shop audit failed", throwable);
            commandSender.sendMessage("BMS BOOK SHOP AUDIT FAILED: " + String.valueOf(throwable));
        }
    }
}

