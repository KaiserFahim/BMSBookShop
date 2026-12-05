package bms.bookshop;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import net.advancedplugins.ae.Core;
import net.advancedplugins.ae.api.*;
import net.advancedplugins.ae.items.AEItem;
import net.advancedplugins.ae.items.item.*;

/** Nine unrestricted supply SKUs; purchased enchant ownership survives recovery. */
final class BookSupplies implements Listener {
  final BMSBookShop shop;final NamespacedKey utility,proof;
  BookSupplies(BMSBookShop shop){this.shop=shop;utility=new NamespacedKey(shop,"utility");proof=new NamespacedKey(shop,"applied_book_receipts");}
  AEItem nativeItem(String id){return switch(id){
    case "blocktrack"->Core.getItemLoader().getItem(BlockTrack.class);
    case "renametag"->Core.getItemLoader().getItem(RenameTag.class);
    case "slot_increaser"->Core.getItemLoader().getItem(SlotIncreaser.class);
    case "revelation"->Core.getItemLoader().getItem(TransmogScroll.class);
    case "extraction"->Core.getItemLoader().getItem(BlackScroll.class);
    case "fisherman"->Core.getItemLoader().getItem(FishTrack.class);
    case "warrior"->Core.getItemLoader().getItem(StatTrack.class);
    case "slayer"->Core.getItemLoader().getItem(MobTracker.class);
    default->null;
  };}
  ItemStack create(String id){
    AEItem nativeItem=nativeItem(id);ItemStack item=id.equals("universal_book")?new ItemStack(Material.ENCHANTED_BOOK):Objects.requireNonNull(nativeItem,"Missing utility "+id).build().clone();
    if(id.equals("slot_increaser"))item=((SlotIncreaser)nativeItem).buildFor(net.advancedplugins.ae.enchanthandler.enchantments.AdvancedGroup.matchGroup("SIMPLE")).clone();
    ItemMeta meta=item.getItemMeta();meta.setDisplayName("§b§l"+shop.getConfig().getString("utilities."+id+".name"));
    meta.setLore(shop.getConfig().getStringList("utilities."+id+".lore").stream().map(x->ChatColor.translateAlternateColorCodes('&',x)).toList());
    meta.getPersistentDataContainer().set(utility,PersistentDataType.STRING,id);item.setItemMeta(meta);item.setAmount(1);return item;
  }
  String utility(ItemStack item){return item==null||!item.hasItemMeta()?null:item.getItemMeta().getPersistentDataContainer().get(utility,PersistentDataType.STRING);}
  Map<String,String> proofs(ItemStack item){
    Map<String,String> result=new LinkedHashMap<>();if(item==null||!item.hasItemMeta())return result;
    String text=item.getItemMeta().getPersistentDataContainer().get(proof,PersistentDataType.STRING);if(text==null)return result;
    for(String part:text.split(";")){int eq=part.indexOf('=');if(eq>0)result.put(part.substring(0,eq),part.substring(eq+1));}return result;
  }
  void proofs(ItemStack item,Map<String,String> entries){ItemMeta meta=item.getItemMeta();if(entries.isEmpty())meta.getPersistentDataContainer().remove(proof);else meta.getPersistentDataContainer().set(proof,PersistentDataType.STRING,String.join(";",entries.entrySet().stream().map(e->e.getKey()+"="+e.getValue()).toList()));item.setItemMeta(meta);}
  @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void applied(EnchantApplyEvent e){
    if(!shop.restricted(e.getEnchantment().getPath())||!shop.purchased(e.getBook())||AEAPI.isCustomEnchantBook(e.getItemStack()))return;
    Map<String,String> map=proofs(e.getItemStack());String token=e.getBook().getItemMeta().getPersistentDataContainer().get(shop.receipt,PersistentDataType.STRING);
    map.put(e.getEnchantment().getPath(),AEAPI.getBookEnchantmentLevel(e.getBook())+":"+token);proofs(e.getItemStack(),map);
  }
  boolean owns(ItemStack gear,String id,int level){String value=proofs(gear).get(id);if(value==null||!value.startsWith(level+":"))return false;try{UUID.fromString(value.substring(value.indexOf(':')+1));return true;}catch(Exception ex){return false;}}
  List<String> eligible(ItemStack gear){
    var enchants=AEAPI.getEnchantmentsOnItem(gear);return enchants.keySet().stream().filter(id->AEAPI.getEnchantmentInstance(id).isRemovable()).filter(id->!shop.restricted(id)||owns(gear,id,enchants.get(id))).toList();
  }
  record Extraction(ItemStack gear,ItemStack book){}
  Extraction extract(ItemStack original,String id,Player player){
    BMSBookShop.require(eligible(original).contains(id),"Nothing can be extracted from this item.");int level=AEAPI.getEnchantLevel(id,original);
    ItemStack result=AEAPI.removeEnchantment(original.clone(),id);Map<String,String> entries=proofs(result);entries.remove(id);proofs(result,entries);
    ItemStack book=shop.restricted(id)?shop.createAtLevel(id,level,player):AEAPI.createEnchantmentBook(id,level,100,0,player);
    BMSBookShop.require(!AEAPI.hasCustomEnchant(id,result)&&level==AEAPI.getBookEnchantmentLevel(book),"Extraction could not finish safely");return new Extraction(result,book);
  }
  ItemStack extraSlot(ItemStack original){
    boolean compatible=AEAPI.getAllEnchantments().stream().anyMatch(id->AEAPI.isApplicable(original.getType(),id));BMSBookShop.require(compatible,"This item cannot hold custom enchantments.");
    var cfg=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File(shop.getDataFolder().getParentFile(),"AdvancedEnchantments/config.yml"));
    BMSBookShop.require(cfg.getBoolean("slots.enabled",true),"Custom enchantment slots are unavailable.");
    if(cfg.getBoolean("enchantLimitation.enabled",true)&&original.hasItemMeta()&&original.getItemMeta().hasLore()){
      String blocked=ChatColor.translateAlternateColorCodes('&',cfg.getString("enchantLimitation.lore","&c&lUnmodifiable"));
      BMSBookShop.require(original.getItemMeta().getLore().stream().noneMatch(x->x.contains(blocked)),"This item cannot be modified.");
    }
    String tag=cfg.getString("enchantLimitation.NBT-tag","");BMSBookShop.require(tag.isBlank()||!net.advancedplugins.ae.utils.nbt.NBTapi.containsExternal(tag,original),"This item cannot be modified.");
    int total=AEAPI.getTotalSlots(original),cap=cfg.getInt("slots.max-increase-of-slots",13);BMSBookShop.require(total<cap,"This item already has the maximum "+cap+" slots.");
    ItemStack result=AEAPI.applyOrb(original.clone(),total+1);BMSBookShop.require(AEAPI.getTotalSlots(result)==total+1,"Slot upgrade could not finish safely");return result;
  }
  boolean handle(InventoryClickEvent e){
    String id=utility(e.getCursor());if(id==null)return false;
    if(e.isCancelled())return true;
    if(!(e.getWhoClicked() instanceof Player p))return true;
    if(e.getClickedInventory()!=p.getInventory()||e.getView().getType()!=InventoryType.CRAFTING){e.setCancelled(true);p.sendMessage("§eUse this item from your normal player inventory.");return true;}
    boolean slotUpgrade=id.equals("universal_book")||id.equals("slot_increaser");
    if(!slotUpgrade&&!id.equals("extraction"))return false;
    e.setCancelled(true);ItemStack target=e.getCurrentItem(),cursor=e.getCursor();
    if(target==null||target.getType().isAir())return true;
    if(!e.isLeftClick()&&!e.isRightClick()||e.isShiftClick()||target.getAmount()!=1){p.sendMessage("§eDrag this onto one equipment item.");return true;}
    ItemStack before=target.clone(),scrollBefore=cursor.clone();int slot=id.equals("extraction")?p.getInventory().firstEmpty():-1;
    if(id.equals("extraction")&&slot<0){p.sendMessage("§cMake one empty slot for the extracted book. The rune was not used.");return true;}
    ItemStack output=null;
    try{
      ItemStack changed;
      if(slotUpgrade)changed=extraSlot(target);
      else {var candidates=eligible(target);BMSBookShop.require(!candidates.isEmpty(),"Nothing can be extracted from this item.");var plan=extract(target,candidates.get(ThreadLocalRandom.current().nextInt(candidates.size())),p);changed=plan.gear();output=plan.book();}
      ItemStack remaining=cursor.clone();remaining.setAmount(cursor.getAmount()-1);
      e.setCurrentItem(changed);p.setItemOnCursor(remaining.getAmount()==0?null:remaining);
      if(output!=null)p.getInventory().setItem(slot,output);
      p.sendMessage(slotUpgrade?"§aAdded one custom enchantment slot. Total: §f"+AEAPI.getTotalSlots(changed):"§aRecovered §f"+AEAPI.getBookEnchantment(output)+" "+AEAPI.getBookEnchantmentLevel(output)+"§a into one book.");
    }catch(Exception ex){
      e.setCurrentItem(before);p.setItemOnCursor(scrollBefore);
      if(output!=null){ItemStack delivered=p.getInventory().getItem(slot);if(delivered!=null&&delivered.isSimilar(output))p.getInventory().setItem(slot,null);}
      p.sendMessage("§c"+ex.getMessage());
    }
    return true;
  }
  void audit()throws Exception{
    for(String id:shop.getConfig().getConfigurationSection("utilities").getKeys(false)){
      ItemStack item=create(id);BMSBookShop.require(id.equals(utility(item))&&item.getAmount()==1,"Utility identity mismatch");
      if(!id.equals("universal_book"))BMSBookShop.require(net.advancedplugins.ae.utils.nbt.NBTapi.contains(nativeItem(id).nbtKey,item),"Native utility tag missing "+id);
    }
    BMSBookShop.require("1".equals(net.advancedplugins.ae.utils.nbt.NBTapi.get(nativeItem("slot_increaser").nbtKey,create("slot_increaser"))),"Native socket must add one slot");
    ItemStack base=new ItemStack(Material.DIAMOND_SWORD);ItemMeta meta=base.getItemMeta();meta.setLore(List.of("§7Synthetic supply audit"));base.setItemMeta(meta);byte[] original=base.serializeAsBytes();
    ItemStack slot=extraSlot(base);BMSBookShop.require(AEAPI.getTotalSlots(slot)==AEAPI.getTotalSlots(base)+1&&Arrays.equals(original,base.serializeAsBytes()),"Slot change was not +1 or changed original");
    ItemStack cap=AEAPI.applyOrb(base.clone(),13);boolean stopped=false;try{extraSlot(cap);}catch(IllegalStateException ex){stopped=true;}BMSBookShop.require(stopped,"Slot cap not enforced");
    ItemStack book=shop.create("lifesteal",null);var event=new EnchantApplyEvent(AEAPI.getEnchantmentInstance("lifesteal"),base,5,null,book,true);applied(event);
    ItemStack gear=AEAPI.applyEnchant("lifesteal",5,base.clone());BMSBookShop.require(owns(gear,"lifesteal",5),"Purchase ownership did not survive native enchanting");
    byte[] before=gear.serializeAsBytes();Extraction result=extract(gear,"lifesteal",null);
    BMSBookShop.require(shop.purchased(result.book())&&!AEAPI.hasCustomEnchant("lifesteal",result.gear())&&Arrays.equals(before,gear.serializeAsBytes()),"Recovery copied enchant or altered original");
    ItemStack free=AEAPI.applyEnchant("lifesteal",5,new ItemStack(Material.DIAMOND_SWORD));BMSBookShop.require(!eligible(free).contains("lifesteal"),"Unpurchased gear was eligible for protected recovery");
  }
}
