package bms.bookshop;
import java.lang.reflect.Proxy;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import net.advancedplugins.ae.api.*;
import net.advancedplugins.ae.items.item.BlackScroll;
import net.advancedplugins.ae.utils.nbt.NBTapi;

/** Exercises native extraction with fake inventories; never uses live player assets. */
final class PolicyAudit {
  static void run(BMSBookShop shop)throws Exception {
    ItemStack sword=new ItemStack(Material.DIAMOND_SWORD);ItemMeta meta=sword.getItemMeta();meta.setLore(List.of("§7Synthetic policy audit"));sword.setItemMeta(meta);
    sword=AEAPI.applyEnchant("lifesteal",5,sword);ItemStack target=sword;
    var nativeScroll=(BlackScroll)net.advancedplugins.ae.Core.getItemLoader().getItem(BlackScroll.class);
    ItemStack scroll=nativeScroll.build();BMSBookShop.require(NBTapi.contains("blackscroll",scroll),"Native extraction item tag mismatch");
    byte[] before=target.serializeAsBytes(),scrollBefore=scroll.serializeAsBytes();Inventory top=Bukkit.createInventory(null,9,"Synthetic extraction audit");
    PlayerInventory inv=(PlayerInventory)Proxy.newProxyInstance(PlayerInventory.class.getClassLoader(),new Class[]{PlayerInventory.class},(p,m,a)->switch(m.getName()){
      case "getItem"->target;case "getSize"->41;case "getContents"->new ItemStack[]{target};case "getHeldItemSlot"->0;
      default->throw new IllegalStateException("Audit attempted player inventory operation "+m.getName());
    });
    Player player=(Player)Proxy.newProxyInstance(Player.class.getClassLoader(),new Class[]{Player.class},(p,m,a)->switch(m.getName()){
      case "getUniqueId"->UUID.fromString("84c44ea6-fd95-4798-ac0d-cb49a685f4b8");case "getInventory"->inv;case "getWorld"->Bukkit.getWorld("spawn");case "sendMessage","updateInventory"->null;
      default->throw new IllegalStateException("Audit attempted player operation "+m.getName());
    });
    InventoryView view=(InventoryView)Proxy.newProxyInstance(InventoryView.class.getClassLoader(),new Class[]{InventoryView.class},(p,m,a)->switch(m.getName()){
      case "getTopInventory"->top;case "getBottomInventory"->inv;case "getPlayer"->player;case "getCursor"->scroll;case "getType"->InventoryType.CHEST;
      case "getItem"->target;case "convertSlot"->0;case "getInventory"->inv;case "getSlotType"->InventoryType.SlotType.CONTAINER;case "countSlots"->50;
      default->throw new IllegalStateException("Audit attempted inventory operation "+m.getName());
    });
    InventoryClickEvent e=new InventoryClickEvent(view,InventoryType.SlotType.CONTAINER,9,ClickType.LEFT,InventoryAction.SWAP_WITH_CURSOR);
    shop.early(e);BMSBookShop.require(e.isCancelled(),"Extraction was not blocked");var listener=Arrays.stream(InventoryClickEvent.getHandlerList().getRegisteredListeners()).filter(r->r.getListener() instanceof net.advancedplugins.ae.globallisteners.listeners.ClickListener).findFirst().orElseThrow();listener.callEvent(e);
    ItemApplyEvent extraction=new ItemApplyEvent(player,target,0,nativeScroll,scroll);shop.extractNative(extraction);BMSBookShop.require(extraction.isCancelled(),"Native extraction event not blocked");
    BMSBookShop.require(Arrays.equals(before,target.serializeAsBytes())&&Arrays.equals(scrollBefore,scroll.serializeAsBytes()),"Native extraction changed the protected item or scroll");
    ItemStack purchased=shop.create("lifesteal",null);EnchantApplyEvent good=new EnchantApplyEvent(AEAPI.getEnchantmentInstance("lifesteal"),target,5,player,purchased,true);shop.apply(good);BMSBookShop.require(!good.isCancelled(),"Purchased book application blocked");
    ItemStack unpurchased=AEAPI.createEnchantmentBook("lifesteal",5,100,0,null);EnchantApplyEvent bad=new EnchantApplyEvent(AEAPI.getEnchantmentInstance("lifesteal"),target,5,player,unpurchased,true);shop.apply(bad);BMSBookShop.require(bad.isCancelled(),"Free book application accepted");
  }
}
