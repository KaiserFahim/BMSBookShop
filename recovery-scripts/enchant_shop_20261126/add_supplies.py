from pathlib import Path
import json,yaml
r=Path('enchant_shop_20261126');c=json.loads((r/'books.json').read_text(encoding='utf-8'))
c['utilities']={
'revelation':{'name':'Rune of Revelation','price':50,'material':'PAPER','description':'Sorts custom enchants by rarity and adds an enchantment counter.','count-needed':'1 per equipment item.','lore':['&7Sorts enchants by rarity and adds a counter.','&7Use 1 rune per equipment item.','&eDrag onto equipment to apply.']},
'extraction':{'name':'Rune of Extraction','price':150,'material':'INK_SAC','description':'Recovers one eligible random custom enchantment into a guaranteed book.','count-needed':'1 per enchantment recovered.','lore':['&7Recovers one eligible random enchantment.','&7Returns one book with 100% success','&7and 0% destruction.','&7Use 1 rune per enchantment recovered.','&eDrag onto equipment to apply.']},
'universal_book':{'name':'Universal Book','price':50,'material':'ENCHANTED_BOOK','description':'Adds exactly one custom enchantment slot, up to 13 total.','count-needed':'1 per extra slot; 4 to increase the default 9 to 13.','lore':['&7Adds &a+1 &7custom enchantment slot.','&7Maximum total: &f13 slots.','&7Use 1 book per extra slot.','&7Default 9 to 13 slots needs 4 books.','&eDrag onto equipment to apply.']},
'fisherman':{'name':'Fisherman Scroll','price':100,'material':'FIREWORK_STAR','description':'Adds a fish-caught counter to a fishing rod.','count-needed':'1 per fishing rod.','lore':['&7Tracks fish caught with a fishing rod.','&7Use 1 scroll per fishing rod.','&eDrag onto a fishing rod to apply.']},
'warrior':{'name':'Warrior Scroll','price':100,'material':'MAGMA_CREAM','description':'Adds a weapon kill counter.','count-needed':'1 per weapon.','lore':['&7Tracks kills with a weapon.','&7Use 1 scroll per weapon.','&eDrag onto a weapon to apply.']},
'slayer':{'name':'Slayer Scroll','price':100,'material':'SLIME_BALL','description':'Adds a mob-kill counter to a weapon.','count-needed':'1 per weapon.','lore':['&7Tracks mob kills with a weapon.','&7Use 1 scroll per weapon.','&eDrag onto a weapon to apply.']}}
(r/'books.json').write_text(json.dumps(c,indent=2,ensure_ascii=False),encoding='utf-8');(r/'classes/config.yml').write_text(yaml.safe_dump(c,sort_keys=False,allow_unicode=True),encoding='utf-8');(r/'after/plugins/BMSBookShop/config.yml').write_bytes((r/'classes/config.yml').read_bytes())
p=r/'BMSBookShop.java';s=p.read_text(encoding='utf-8');s=s.replace('  CurrencyManager currencies;', '  CurrencyManager currencies;BookSupplies supplies;')
s=s.replace('getCommand("bmsbooks").setExecutor(this);Bukkit.getPluginManager().registerEvents(this,this);','getCommand("bmsbooks").setExecutor(this);Bukkit.getPluginManager().registerEvents(this,this);supplies=new BookSupplies(this);Bukkit.getPluginManager().registerEvents(supplies,this);')
s=s.replace('    int level=books().getInt(id+".level");ItemStack item=', '    return createAtLevel(id,books().getInt(id+".level"),p);\n  }\n  ItemStack createAtLevel(String id,int level,Player p){\n    ItemStack item=')
s=s.replace('    if(!(e.getWhoClicked() instanceof Player p))return;','    if(supplies!=null&&supplies.handle(e))return;\n    if(!(e.getWhoClicked() instanceof Player p))return;',1)
s=s.replace('List.of("enchantment_books","enchantment_books_2")','List.of("enchantment_books","enchantment_books_2","enchantment_books_3")')
s=s.replace('menu.save(file);','''for(String id:getConfig().getConfigurationSection("utilities").getKeys(false)){String key="items.utility_"+id+".lore";if(!menu.contains(key))continue;var lore=menu.getStringList(key);for(int i=0;i<lore.size();i++)if(lore.get(i).startsWith("&7Price:"))lore.set(i,"&7Price: &b"+String.format(java.util.Locale.US,"%,d",getConfig().getInt("utilities."+id+".price"))+" Shards");menu.set(key,lore);}menu.save(file);''')
s=s.replace('if(args.length!=2||!args[0].equalsIgnoreCase("buy"))','if(args.length!=2||!Set.of("buy","buyitem").contains(args[0].toLowerCase(Locale.ROOT)))')
s=s.replace('String id=args[1].toLowerCase(Locale.ROOT);if(!restricted(id))','boolean supply=args[0].equalsIgnoreCase("buyitem");String id=args[1].toLowerCase(Locale.ROOT);if(!(supply?getConfig().isConfigurationSection("utilities."+id):restricted(id)))')
s=s.replace('int price=books().getInt(id+".price");if(price<50)', 'int price=getConfig().getInt((supply?"utilities.":"books.")+id+".price");if(price<50)')
s=s.replace('try{book=create(id,p);}', 'try{book=supply?supplies.create(id):create(id,p);}')
s=s.replace('books().getString(id+".name")+" "+books().getInt(id+".level")','getConfig().getString((supply?"utilities.":"books.")+id+".name")+(supply?"":" "+books().getInt(id+".level"))')
s=s.replace('" Shards§a. 100% success, 0% destruction."','" Shards§a."+(supply?" Quantity: 1.":" 100% success, 0% destruction.")')
s=s.replace('      PolicyAudit.run(this);','      PolicyAudit.run(this);supplies.audit();')
s=s.replace('naturalSourcesOff=true noRealPlayerItemsOrShardsUsed=true','naturalSourcesOff=true sixNativeSupplies=true universalPlusOneAndCap13=true purchasedRecoveryRemovesEnchantAndReturnsOneBook=true legacyProtectedGearCannotCreateFreeBooks=true noRealPlayerItemsOrShardsUsed=true')
p.write_text(s,encoding='utf-8')
p=r/'classes/plugin.yml';m=yaml.safe_load(p.read_text());m['version']='1.2.0';p.write_text(yaml.safe_dump(m,sort_keys=False),encoding='utf-8')
# Three pages of 14 books, a blank separator row, then six utilities.
p=r/'build.py';s=p.read_text(encoding='utf-8');s=s.replace('for page in range(2):','for page in range(3):').replace("'&7Choose your next equipment upgrade.'","'&7Books above; runes and trackers below.'")
a=s.index(" 'previous' if page else 'next':");b=s.index(' for slot,id in zip(',a)
s=s[:a]+''' }
 if page>0:items['previous']={'slot':45,'material':'ARROW','display_name':'&bPrevious page','click_commands':['[openmenu] market/enchantment_books'+('_2' if page==2 else '')]}
 if page<2:items['next']={'slot':53,'material':'ARROW','display_name':'&bNext page','click_commands':['[openmenu] market/enchantment_books_'+str(page+2)]}
'''+s[b:]
s=s.replace('zip(slots,c[\'display-order\'][page*21:(page+1)*21])','zip(slots[:14],c[\'display-order\'][page*14:(page+1)*14])')
anchor=" path=after/f'plugins/PixelProfiler/shops/market/{name}.yml'"
s=s.replace(anchor,''' for slot,(id,u) in zip(range(37,43),c['utilities'].items()):
  items['utility_'+id]={'slot':slot,'material':u['material'],'display_name':'&b&l'+u['name'],'lore':['&8Runes & Trackers','&7'+u['description'],'&7Needed: &f'+u['count-needed'],' ','&7Price: &b'+format(u['price'],',')+' Shards','&7Quantity per purchase: &f1','&eClick to buy.'],'click_commands':['[player] bmsbooks buyitem '+id]}
'''+anchor)
s=s.replace("str(page+1)+'/2)'", "str(page+1)+'/3)'")
s=s.replace('41 custom enchantment books','41 enchantment books and 6 supplies')
p.write_text(s,encoding='utf-8')
print('Prepared six supplies and three pages with a full blank separator row. Utility set total:',sum(u['price'] for u in c['utilities'].values()),'Shards')
