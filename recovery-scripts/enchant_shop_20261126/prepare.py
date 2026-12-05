from pathlib import Path
import yaml,json,random,re,shutil
root=Path('enchant_shop_20261126');after=root/'after';(root/'classes').mkdir(exist_ok=True)
entries=[('telepathy',4,800),('harvest',9,1200),('lifesteal',5,1800),('aquatic',1,120),('sniper',5,1500),('planter',3,400),('armored',4,1400),('autoreel',4,500),('critical',3,1100),('glowing',1,140),('trench',9,3200),('implants',3,650),('veinminer',3,2200),('springs',3,450),('safeguard',2,950),('bait',3,450),('smelting',3,450),('dodge',5,1500),('replanter',1,650),('obsidianshield',1,700),('beastslayer',4,900),('fuddle',3,700),('hook',3,300),('reinforced',4,1000),('potatoplanter',3,400),('inquisitive',4,750),('tank',4,1400),('carrotplanter',3,400),('gears',3,1100),('abiding',1,2500),('experience',5,550),('doublestrike',3,2000),('lucky',3,400),('hardened',3,1)]
# The catalogue has 29 recorded books and the 12 agreed additions, not Hardened.
entries=[x for x in entries if x[0]!='hardened']+[('lavawalker',1,900),('haste',3,650),('decapitation',3,350),('reforged',10,850),('scare',5,800),('timber',3,700),('unbreakable',1,2500),('arrowdeflect',4,1200)]
assert len(entries)==41 and len({x[0] for x in entries})==41
source=yaml.safe_load((root/'enchantments.yml').read_text(encoding='utf-8'))
books={}
for id,level,price in entries:
 e=source[id];assert str(level) in e['levels']
 books[id]={'name':re.sub('%group-color%','',e['display']),'level':level,'price':price,'equipment':e['applies-to'],'description':e['description'].replace('\n',' ')}
random.Random(20261126).shuffle(entries);order=[x[0] for x in entries]
config={'currency':'shard','success-rate':100,'destroy-rate':0,'purchase-cooldown-ms':1000,'books':books,'display-order':order}
(root/'classes/config.yml').write_text(yaml.safe_dump(config,sort_keys=False,allow_unicode=True),encoding='utf-8')
(root/'books.json').write_text(json.dumps(config,indent=2,ensure_ascii=False),encoding='utf-8')
# Preserve unrelated enchantments and settings. Change each selected block only.
text=(root/'enchantments.yml').read_text(encoding='utf-8')
for id in books:
 pattern=re.compile(r'^'+re.escape(id)+r':\s*\n[\s\S]*?(?=^[^\s#]|\Z)',re.M)
 matches=list(pattern.finditer(text));assert len(matches)==1,id
 e=source[id];e.setdefault('settings',{})['disable-in-enchanter']=True
 e['description']=e['description'].rstrip()+'\nShop purchase only. Not obtainable normally.'
 text=pattern.sub(lambda m:yaml.safe_dump({id:e},sort_keys=False,allow_unicode=True),text,count=1)
p=after/'plugins/AdvancedEnchantments/enchantments.yml';p.parent.mkdir(parents=True,exist_ok=True);p.write_text(text,encoding='utf-8')
updated=yaml.safe_load(text)
assert all(updated[k].get('settings',{}).get('disable-in-enchanter') for k in books)
assert sum(x.get('settings',{}).get('disable-in-enchanter',False) for x in updated.values())==41
text=(root/'enchantmentTable.yml').read_text(encoding='utf-8');text=re.sub(r'^enabled: true$', 'enabled: false',text,flags=re.M);text=text.replace('enchantmentBooks:\n  enabled: true','enchantmentBooks:\n  enabled: false')
(after/'plugins/AdvancedEnchantments/enchantmentTable.yml').write_text(text,encoding='utf-8')
text=(root/'config.yml').read_text(encoding='utf-8');text=text.replace('  alchemist:\n    enabled: true','  alchemist:\n    enabled: false',1)
(after/'plugins/AdvancedEnchantments/config.yml').write_text(text,encoding='utf-8')
# New policy plugin manifest.
manifest={'name':'BMSBookShop','version':'1.0.0','main':'bms.bookshop.BMSBookShop','api-version':'26.2','depend':['AdvancedEnchantments','PixelProfiler'],'commands':{'bmsbooks':{'description':'Purchase shop-only enchantment books'}},'permissions':{'bmsbooks.admin':{'default':'op'}}}
(root/'classes/plugin.yml').write_text(yaml.safe_dump(manifest,sort_keys=False),encoding='utf-8')
# Retain the checker and equipment labels, adding the acquisition policy alongside each protected result.
check=root/'checker';check.mkdir(exist_ok=True)
for f in Path('enchant_equipment_20261126').glob('*.java'):shutil.copy2(f,check/f.name)
f=check/'BMSAdvancedEnhancementPluginChecker.java';s=f.read_text(encoding='utf-8')
s=s.replace('      lore.add("&bApplies to:");', '''      if(r.isCustom()){
        var shop=YamlConfiguration.loadConfiguration(new File(getDataFolder().getParentFile(),"BMSBookShop/config.yml"));
        if(shop.isConfigurationSection("books."+r.key().substring(2)))lore.addAll(List.of("&6&lSHOP PURCHASE ONLY","&7Not obtainable normally.","&7Buy from /shop > Enchantment Books."," "));
      }
      lore.add("&bApplies to:");''')
f.write_text(s,encoding='utf-8')
print('Prepared',len(books),'books; prices',min(b['price'] for b in books.values()),'to',max(b['price'] for b in books.values()),'Shards. Native enchanter exclusion checked for all 41.')
