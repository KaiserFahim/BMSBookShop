package bms.bookshop;

import java.lang.reflect.Field;
import java.util.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import net.advancedplugins.ae.api.AEAPI;
import net.advancedplugins.ae.api.EnchantApplyEvent;
import net.advancedplugins.ae.api.ItemApplyEvent;
import net.advancedplugins.ae.items.item.BlackScroll;
import net.advancedplugins.ae.utils.nbt.NBTapi;
import net.advancedplugins.ae.features.alchemist.AlchemistInventory;
import org.illustro.pixelprofile.currency.CurrencyManager;

/** Fixed-price Shard checkout and acquisition policy for the selected 41 enchants. */
public final class BMSBookShop extends JavaPlugin implements Listener,CommandExecutor {
  CurrencyManager currencies;BookSupplies supplies;
  NamespacedKey receipt,identity,bookLevel;
  final Map<UUID,Long> clicks=new HashMap<>(),messages=new HashMap<>();
  public void onEnable(){
    saveDefaultConfig();receipt=new NamespacedKey(this,"purchase_receipt");identity=new NamespacedKey(this,"enchantment");bookLevel=new NamespacedKey(this,"level");
    try{
      var pixel=Bukkit.getPluginManager().getPlugin("PixelProfiler");Field field=pixel.getClass().getDeclaredField("currencyManager");field.setAccessible(true);currencies=(CurrencyManager)field.get(pixel);
      if(currencies==null||!currencies.registry().has("shard"))throw new IllegalStateException("Shard currency unavailable");
    }catch(Exception ex){getLogger().log(java.util.logging.Level.SEVERE,"Book shop cannot start safely",ex);Bukkit.getPluginManager().disablePlugin(this);return;}
    getCommand("bmsbooks").setExecutor(this);Bukkit.getPluginManager().registerEvents(this,this);supplies=new BookSupplies(this);Bukkit.getPluginManager().registerEvents(supplies,this);
    getLogger().info("41-book shop policy active. Shard checkout, receipts, extraction and acquisition guards enabled.");
  }
  ConfigurationSection books(){return getConfig().getConfigurationSection("books");}
  boolean restricted(String id){return id!=null&&books().isConfigurationSection(id.toLowerCase(Locale.ROOT));}
  String id(ItemStack item){return item!=null&&!item.getType().isAir()&&AEAPI.isCustomEnchantBook(item)?AEAPI.getBookEnchantment(item):null;}
  boolean protectedBook(ItemStack item){return restricted(id(item));}
  boolean purchased(ItemStack item){
    String id=id(item);if(!restricted(id)||!item.hasItemMeta())return false;
    var pdc=item.getItemMeta().getPersistentDataContainer();String token=pdc.get(receipt,PersistentDataType.STRING);
    try{UUID.fromString(token);}catch(Exception ex){return false;}
    return id.equals(pdc.get(identity,PersistentDataType.STRING))&&Objects.equals(AEAPI.getBookEnchantmentLevel(item),pdc.get(bookLevel,PersistentDataType.INTEGER));
  }
  ItemStack create(String id,Player p){
    return createAtLevel(id,books().getInt(id+".level"),p);
  }
  ItemStack createAtLevel(String id,int level,Player p){
    ItemStack item=AEAPI.createEnchantmentBook(id,level,100,0,p);
    if(item==null||!id.equals(id(item))||AEAPI.getBookEnchantmentLevel(item)!=level)throw new IllegalStateException("Unexpected AE book for "+id);
    ItemMeta meta=item.getItemMeta();var pdc=meta.getPersistentDataContainer();
    pdc.set(receipt,PersistentDataType.STRING,UUID.randomUUID().toString());pdc.set(identity,PersistentDataType.STRING,id);pdc.set(bookLevel,PersistentDataType.INTEGER,level);
    item.setItemMeta(meta);item.setAmount(1);return item;
  }
  static void require(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
  void notice(Player p){if(p==null)return;long now=System.currentTimeMillis();if(now-messages.getOrDefault(p.getUniqueId(),0L)<1500)return;messages.put(p.getUniqueId(),now);p.sendMessage("§cThis book cannot be used.");}
  boolean containsProtectedGear(ItemStack item){return item!=null&&!item.getType().isAir()&&AEAPI.getEnchantmentsOnItem(item).keySet().stream().anyMatch(this::restricted);}
  boolean extraction(InventoryClickEvent e){return e.getCursor()!=null&&NBTapi.contains("blackscroll",e.getCursor())&&containsProtectedGear(e.getCurrentItem());}
  @EventHandler(priority=EventPriority.LOWEST) public void early(InventoryClickEvent e){
    if(supplies!=null&&supplies.handle(e))return;
    if(!(e.getWhoClicked() instanceof Player p))return;
    if(extraction(e)){e.setCancelled(true);notice(p);return;}
    // Unpurchased copies stay in their source container, rather than being deleted.
    if(e.getClickedInventory()==e.getView().getTopInventory()&&protectedBook(e.getCurrentItem())&&!purchased(e.getCurrentItem())){e.setCancelled(true);notice(p);}
  }
  @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void extractNative(ItemApplyEvent e){if(e.getAeItem() instanceof BlackScroll&&containsProtectedGear(e.getItemStack())){e.setCancelled(true);notice(e.getPlayer());}}
  @EventHandler(priority=EventPriority.HIGHEST) public void late(InventoryClickEvent e){if(extraction(e))e.setCancelled(true);}
  @EventHandler(priority=EventPriority.LOWEST,ignoreCancelled=true) public void pickup(EntityPickupItemEvent e){if(e.getEntity() instanceof Player p&&protectedBook(e.getItem().getItemStack())&&!purchased(e.getItem().getItemStack())){e.setCancelled(true);notice(p);}}
  @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void apply(EnchantApplyEvent e){if(restricted(e.getEnchantment().getPath())&&!purchased(e.getBook())){e.setCancelled(true);notice(e.getPlayer());}}
  @EventHandler(priority=EventPriority.HIGHEST) public void anvil(PrepareAnvilEvent e){if(protectedBook(e.getResult())&&!purchased(e.getResult()))e.setResult(null);}
  @EventHandler(priority=EventPriority.LOWEST) public void alchemist(InventoryOpenEvent e){if(AlchemistInventory.isAlchemistInventory(e.getView())){e.setCancelled(true);if(e.getPlayer() instanceof Player p)p.sendMessage("§eBook combining is currently unavailable.");}}
  public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
    if(args.length>0&&args[0].equalsIgnoreCase("reload")){
      if(!sender.hasPermission("bmsbooks.admin"))return true;
      try{
        var candidate=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File(getDataFolder(),"config.yml"));
        require(candidate.getConfigurationSection("books").getKeys(false).equals(books().getKeys(false)),"The protected enchantment set must remain unchanged");
        for(String id:books().getKeys(false))require(candidate.getInt("books."+id+".price")>=50,"Prices must be at least 50 Shards");
        reloadConfig();
        for(String page:List.of("enchantment_books","enchantment_books_2","enchantment_books_3")){
          var file=new java.io.File(getDataFolder().getParentFile(),"PixelProfiler/shops/market/"+page+".yml");var menu=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file);
          for(String id:books().getKeys(false)){String key="items.book_"+id+".lore";if(!menu.contains(key))continue;var lore=menu.getStringList(key);for(int i=0;i<lore.size();i++)if(lore.get(i).startsWith("&7Price:"))lore.set(i,"&7Price: &b"+String.format(java.util.Locale.US,"%,d",books().getInt(id+".price"))+" Shards");menu.set(key,lore);}for(String id:getConfig().getConfigurationSection("utilities").getKeys(false)){String key="items.utility_"+id+".lore";if(!menu.contains(key))continue;var lore=menu.getStringList(key);for(int i=0;i<lore.size();i++)if(lore.get(i).startsWith("&7Price:"))lore.set(i,"&7Price: &b"+String.format(java.util.Locale.US,"%,d",getConfig().getInt("utilities."+id+".price"))+" Shards");menu.set(key,lore);}menu.save(file);
        }
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"pishop reload");sender.sendMessage("Enchantment book prices reloaded and shop menus synchronized.");
      }catch(Exception ex){sender.sendMessage("Book price reload failed: "+ex.getMessage());}
      return true;
    }
    if(args.length>0&&args[0].equalsIgnoreCase("sources")){if(sender.hasPermission("bmsbooks.admin"))sources(sender);return true;}
    if(args.length>0&&args[0].equalsIgnoreCase("audit")){
      if(sender.hasPermission("bmsbooks.admin"))audit(sender);return true;
    }
    if(!(sender instanceof Player p)){sender.sendMessage("Use bmsbooks audit for verification.");return true;}
    if(args.length==0){Bukkit.dispatchCommand(p,"shop market/enchantment_books");return true;}
    if(args.length!=2||!Set.of("buy","buyitem").contains(args[0].toLowerCase(Locale.ROOT))){p.sendMessage("§eOpen /shop > Enchantment Books to purchase a book.");return true;}
    boolean supply=args[0].equalsIgnoreCase("buyitem");String id=args[1].toLowerCase(Locale.ROOT);if(!(supply?getConfig().isConfigurationSection("utilities."+id):restricted(id))){p.sendMessage("§cThat book is not sold here.");return true;}
    if(!Bukkit.isPrimaryThread())return true;
    long now=System.currentTimeMillis();if(now-clicks.getOrDefault(p.getUniqueId(),0L)<getConfig().getLong("purchase-cooldown-ms",1000))return true;clicks.put(p.getUniqueId(),now);
    if(!currencies.loaded(p.getUniqueId())){p.sendMessage("§eYour currency is still loading. Try again shortly.");return true;}
    int slot=p.getInventory().firstEmpty();if(slot<0){p.sendMessage("§cMake one empty inventory slot before buying. No Shards were taken.");return true;}
    int price=getConfig().getInt((supply?"utilities.":"books.")+id+".price");if(price<50){p.sendMessage("§cThis book's price is unavailable.");return true;}
    ItemStack book;
    try{book=supply?supplies.create(id):create(id,p);}catch(Exception ex){getLogger().log(java.util.logging.Level.SEVERE,"Cannot prepare book "+id,ex);p.sendMessage("§cThis book is temporarily unavailable. No Shards were taken.");return true;}
    Checkout.Result result=Checkout.run(price,new Checkout.Transaction(){
      public boolean hasSpace(){ItemStack existing=p.getInventory().getItem(slot);return existing==null||existing.getType().isAir();}
      public boolean debit(){return currencies.take(p,"shard",price,"enchantment_book:"+id,"BMSBookShop");}
      public void deliver(){p.getInventory().setItem(slot,book);require(book.isSimilar(p.getInventory().getItem(slot)),"Book delivery did not match");}
      public void rollbackDelivery(){ItemStack current=p.getInventory().getItem(slot);if(current!=null&&book.isSimilar(current))p.getInventory().setItem(slot,null);}
      public void refund(){currencies.give(p,"shard",price,"enchantment_book_refund:"+id,"BMSBookShop");getLogger().warning("Book checkout refunded for "+p.getName()+" / "+id);}
    });
    if(result!=Checkout.Result.SUCCESS){
      p.sendMessage(result==Checkout.Result.INSUFFICIENT?"§cYou need §f"+price+" Shards §cfor this book.":result==Checkout.Result.FULL?"§cMake an empty slot. No Shards were taken.":"§cThe purchase could not finish. Your Shards were refunded.");return true;
    }
    getLogger().info("Purchased "+id+" "+books().getInt(id+".level")+" for "+price+" Shards by "+p.getName());
    p.sendMessage("§aPurchased §f"+getConfig().getString((supply?"utilities.":"books.")+id+".name")+(supply?"":" "+books().getInt(id+".level"))+" §afor §b"+price+" Shards§a."+(supply?" Quantity: 1.":" 100% success, 0% destruction."));p.playSound(p.getLocation(),Sound.ENTITY_EXPERIENCE_ORB_PICKUP,0.7f,1.2f);return true;
  }
  void sources(CommandSender out){
    try{
      var base=getDataFolder().getParentFile().toPath();
      var roots=List.of("ExcellentCrates/crates","ExcellentCrates/milestones.yml","AnotherLevelBattlePass/Rewards","PixelProfiler/kits","ExcellentQuests/quests","ExcellentQuests/milestones","ExcellentQuests/rewards.yml","Quests/quests","Quests/items","MythicMobs/packs","MythicMobs/items","MythicMobs/droptables","MythicMobs/mobs","MythicMobs/skills","MythicDungeons/loottables");
      var pattern=java.util.regex.Pattern.compile("(?i)(?:advancedenchantments:)?ae\\s+(?:givebook|giverandombook|givercbook|giveitem|give|enchant)\\b|randomenchant(?:ment)?book|ae_enchantment|aebook|blackscroll|rune of extraction");
      List<String> hits=new ArrayList<>();int files=0;
      for(String root:roots){var path=base.resolve(root);if(!java.nio.file.Files.exists(path))continue;
        try(var stream=java.nio.file.Files.walk(path)){
          for(var file:stream.filter(java.nio.file.Files::isRegularFile).filter(f->f.toString().endsWith(".yml")).toList()){
            files++;var lines=java.nio.file.Files.readAllLines(file);for(int i=0;i<lines.size();i++)if(!lines.get(i).stripLeading().startsWith("#")&&pattern.matcher(lines.get(i)).find())hits.add(base.relativize(file)+":"+(i+1)+": "+lines.get(i));
          }
        }
      }
      java.nio.file.Files.write(getDataFolder().toPath().resolve("source-audit.txt"),hits);out.sendMessage("BMS BOOK SOURCE AUDIT: yamlFiles="+files+" relevantLines="+hits.size()+" saved=BMSBookShop/source-audit.txt");for(String line:hits.stream().limit(35).toList())out.sendMessage(line);
    }catch(Exception ex){out.sendMessage("BMS BOOK SOURCE AUDIT FAILED: "+ex);}
  }
  void audit(CommandSender out){
    try{
      require(books().getKeys(false).size()==41,"Expected 41 protected enchants");int count=0;Set<String> receipts=new HashSet<>();
      for(String id:books().getKeys(false)){
        var enchant=AEAPI.getEnchantmentInstance(id);require(enchant!=null&&enchant.isEnabled(),"Disabled or missing "+id);require(!enchant.isAvailableFromEnchanter(),"Random source still includes "+id);
        require(books().getInt(id+".price")>=50,"Invalid price "+id);ItemStack book=create(id,null);require(purchased(book),"Receipt not accepted "+id);
        require(AEAPI.getSuccessOnBook(book)==100&&AEAPI.getFailureOnBook(book)==0,"Unexpected book rates");
        require(receipts.add(book.getItemMeta().getPersistentDataContainer().get(receipt,PersistentDataType.STRING)),"Duplicate receipt");
        ItemStack unpurchased=book.clone();ItemMeta m=unpurchased.getItemMeta();m.getPersistentDataContainer().remove(receipt);unpurchased.setItemMeta(m);require(!purchased(unpurchased),"Unpurchased copy accepted");
        require(!purchased(new ItemStack(Material.ENCHANTED_BOOK)),"Vanilla book accepted as purchased AE book");count++;
      }
      require(currencies.registry().has("shard"),"Shards unavailable");
      PolicyAudit.run(this);supplies.audit();
      var folder=getDataFolder().getParentFile();
      var table=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File(folder,"AdvancedEnchantments/enchantmentTable.yml"));require(!table.getBoolean("enabled")&&!table.getBoolean("enchantmentBooks.enabled"),"Custom table source active");
      var config=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File(folder,"AdvancedEnchantments/config.yml"));require(!config.getBoolean("commands.alchemist.enabled"),"Alchemist source active");
      var loot=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File(folder,"AdvancedEnchantments/lootConfiguration.yml"));require(!loot.getBoolean("randomLoot.randomLootEnabled")&&!loot.getBoolean("villagerTrades.villagerTradesEnabled"),"Natural loot source active");
      out.sendMessage("BMS BOOK SHOP AUDIT PASS: books="+count+" validLevelsAndPositivePrices=true nativeRandomExclusion=true realAEBooks=true receiptUniqueness=true unpurchasedRejected=true success100Destroy0=true shardManager=true nativeExtractionBlockedWithoutItemLoss=true unpurchasedApplyBlocked=true purchasedApplyAllowed=true naturalSourcesOff=true nineSuppliesNativeTagsValid=true universalPlusOneAndCap13=true purchasedRecoveryRemovesEnchantAndReturnsOneBook=true legacyProtectedGearCannotCreateFreeBooks=true noRealPlayerItemsOrShardsUsed=true");
    }catch(Throwable ex){getLogger().log(java.util.logging.Level.SEVERE,"Book shop audit failed",ex);out.sendMessage("BMS BOOK SHOP AUDIT FAILED: "+ex);}
  }
}
