from pathlib import Path
import json,yaml,re
r=Path('enchant_shop_20261126');c=json.loads((r/'books.json').read_text(encoding='utf-8'));v=json.loads(Path('E:/Thesis/cmd_cache/temp/bms-video-review/catalog.json').read_text())['shops'];ref={re.sub('[^a-z]','',re.sub(r' [IVX]+$','',x['item']).lower()):x['buy'] for x in v if x['category']=='Enchantment books'}
extra={'lifesteal':180,'critical':110,'doublestrike':200,'beastslayer':90,'armored':140,'tank':140,'dodge':150,'safeguard':95,'arrowdeflect':120,'sniper':150,'reinforced':100,'implants':65}
for id,b in c['books'].items():
 b['price']=max(50,int(ref[id]/5)) if id in ref else extra[id]
 b['pricing-basis']='Video Pebbles / 5, minimum 50 Shards' if id in ref else 'BMS additional book'
 if id in ref:b['video-pebbles']=ref[id]
assert len(ref)==29 and len(extra)==12 and all(b['price']>=50 for b in c['books'].values())
(r/'books.json').write_text(json.dumps(c,indent=2,ensure_ascii=False),encoding='utf-8');(r/'classes/config.yml').write_text(yaml.safe_dump(c,sort_keys=False,allow_unicode=True),encoding='utf-8')
(r/'after/plugins/BMSBookShop/config.yml').write_bytes((r/'classes/config.yml').read_bytes())
# Remove acquisition-source announcements from the native descriptions.
p=r/'after/plugins/AdvancedEnchantments/enchantments.yml';text=p.read_text(encoding='utf-8');old=yaml.safe_load((r/'enchantments.yml').read_text(encoding='utf-8'));new=yaml.safe_load(text)
for id in c['books']:
 new[id]['description']=old[id]['description'];pat=re.compile(r'^'+re.escape(id)+r':\s*\n[\s\S]*?(?=^[^\s#]|\Z)',re.M);text=pat.sub(lambda m:yaml.safe_dump({id:new[id]},sort_keys=False,allow_unicode=True),text,count=1)
p.write_text(text,encoding='utf-8');assert 'Shop purchase only' not in text and all(new[id]['settings']['disable-in-enchanter'] for id in c['books'])
# Remove the policy block from the checker, retaining equipment and effect information.
p=r/'checker/BMSAdvancedEnhancementPluginChecker.java';s=p.read_text(encoding='utf-8')
s=re.sub(r'      if\(r.isCustom\(\)\)\{\n        if\(shop.isConfigurationSection\("books\."\+r.key\(\).substring\(2\)\)\)lore.addAll\(List.of\([\s\S]*?\)\);\n      \}\n','',s)
s=s.replace('    var shop=YamlConfiguration.loadConfiguration(new File(getDataFolder().getParentFile(),"BMSBookShop/config.yml"));\n','');assert 'SHOP PURCHASE ONLY' not in s;p.write_text(s,encoding='utf-8')
# Silent restrictions with ordinary error text. Book tags remain invisible.
p=r/'BMSBookShop.java';s=p.read_text(encoding='utf-8');s=s.replace('    var lore=meta.hasLore()?new ArrayList<>(meta.getLore()):new ArrayList<String>();lore.add("§6BMS Shop Purchase");lore.add("§7Obtained from the Enchantment Books shop.");meta.setLore(lore);item.setItemMeta(meta);item.setAmount(1);return item;','    item.setItemMeta(meta);item.setAmount(1);return item;')
s=s.replace('§6§lSHOP PURCHASE ONLY! §eThese books must be purchased from §f/shop §e> §fEnchantment Books§e.','§cThis book cannot be used.')
s=s.replace('§eBook combining is disabled. Purchase the listed level from the Enchantment Books shop.','§eBook combining is currently unavailable.')
s=s.replace('if(price<=0)', 'if(price<50)').replace('books().getInt(id+".price")>0','books().getInt(id+".price")>=50')
s=s.replace('void notice(Player p){long now=', 'void notice(Player p){if(p==null)return;long now=')
# Reload config and synchronize visible prices for future adjustments without a restart.
s=s.replace('    if(args.length>0&&args[0].equalsIgnoreCase("sources")){', '''    if(args.length>0&&args[0].equalsIgnoreCase("reload")){
      if(!sender.hasPermission("bmsbooks.admin"))return true;
      try{
        var candidate=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File(getDataFolder(),"config.yml"));
        require(candidate.getConfigurationSection("books").getKeys(false).equals(books().getKeys(false)),"The protected enchantment set must remain unchanged");
        for(String id:books().getKeys(false))require(candidate.getInt("books."+id+".price")>=50,"Prices must be at least 50 Shards");
        reloadConfig();
        for(String page:List.of("enchantment_books","enchantment_books_2")){
          var file=new java.io.File(getDataFolder().getParentFile(),"PixelProfiler/shops/market/"+page+".yml");var menu=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file);
          for(String id:books().getKeys(false)){String key="items.book_"+id+".lore";if(!menu.contains(key))continue;var lore=menu.getStringList(key);for(int i=0;i<lore.size();i++)if(lore.get(i).startsWith("&7Price:"))lore.set(i,"&7Price: &b"+String.format(java.util.Locale.US,"%,d",books().getInt(id+".price"))+" Shards");menu.set(key,lore);}menu.save(file);
        }
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"pishop reload");sender.sendMessage("Enchantment book prices reloaded and shop menus synchronized.");
      }catch(Exception ex){sender.sendMessage("Book price reload failed: "+ex.getMessage());}
      return true;
    }
    if(args.length>0&&args[0].equalsIgnoreCase("sources")){''')
p.write_text(s,encoding='utf-8')
p=r/'classes/plugin.yml';m=yaml.safe_load(p.read_text());m['version']='1.1.0';p.write_text(yaml.safe_dump(m,sort_keys=False),encoding='utf-8')
# Update the build generator, so subsequent builds preserve these choices.
p=r/'build.py';s=p.read_text(encoding='utf-8');s=s.replace("'&7Shop purchase only.'", "'&7Choose your next equipment upgrade.'").replace("'&6Shop purchase only. Not obtainable normally.',",'').replace('41 shop-only custom enchantment books','41 custom enchantment books').replace('b\'version: 2.2.0\'','b\'version: 2.3.0\'')
# Do not add an acquisition-policy lookup to the checker anymore.
a=s.index("check=root/'checker';s=");b=s.index("(check/'classes').mkdir",a)
s=s[:a]+"check=root/'checker'\n"+s[b:]
# Restore the decoration merchant and create a separate books merchant at the new coordinates.
a=s.index("original=yaml.safe_load");b=s.index('# Package source plugin',a)
s=s[:a]+'''original=yaml.safe_load((root/'market_decor.yml').read_text(encoding='utf-8'))
p=after/'plugins/LivingNPC/characters/market_decor/character.yml';p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes((root/'market_decor.yml').read_bytes())
newNpc=yaml.safe_load((root/'new-merchant.yml').read_text(encoding='utf-8'))
p=after/'plugins/LivingNPC/characters/market_enchantment_books/character.yml';p.parent.mkdir(parents=True,exist_ok=True);p.write_text(yaml.safe_dump(newNpc,sort_keys=False,allow_unicode=True),encoding='utf-8')
'''+s[b:]
s=s.replace('checker 2.2.0','checker 2.3.0');p.write_text(s,encoding='utf-8')
print('Converted 29 recorded prices with 50-Shard floor; priced 12 additions. New range:',min(b['price'] for b in c['books'].values()),max(b['price'] for b in c['books'].values()))
print('Examples:',{id:c['books'][id]['price'] for id in ['gears','lifesteal','trench','aquatic']})
