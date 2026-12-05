from pathlib import Path
import yaml,json,re,shutil,zipfile,subprocess,os
root=Path('enchant_shop_20261126');after=root/'after';c=json.loads((root/'books.json').read_text(encoding='utf-8'));base=Path('shop_comparison_20261126/live/plugins/PixelProfiler/shops')
# Three shuffled pages with a blank row before supplies.
slots=[10,11,12,13,14,15,16,19,20,21,22,23,24,25,28,29,30,31,32,33,34]
for page in range(3):
 name='enchantment_books'+('_'+str(page+1) if page else '');items={
 'filler':{'slots':['0-53'],'material':'BLACK_STAINED_GLASS_PANE','display_name':' '},
 'border':{'slots':['0-8','45-53'],'material':'PURPLE_STAINED_GLASS_PANE','display_name':' '},
 'info':{'slot':4,'material':'ENCHANTING_TABLE','display_name':'&d&lBMS Arcane Library','lore':['&7Choose a guaranteed enchantment book.','&7Books above; runes and trackers below.','&7Balance: &b%pixelprofiler_currency_shard_formatted% Shards','&a100% success &8| &a0% destruction']},
 'back':{'slot':49,'material':'ARROW','display_name':'&bBack to The Market','click_commands':['[openmenu] market']},
 }
 if page>0:items['previous']={'slot':45,'material':'ARROW','display_name':'&bPrevious page','click_commands':['[openmenu] market/enchantment_books'+('_2' if page==2 else '')]}
 if page<2:items['next']={'slot':53,'material':'ARROW','display_name':'&bNext page','click_commands':['[openmenu] market/enchantment_books_'+str(page+2)]}
 for slot,id in zip(slots[:14],c['display-order'][page*14:(page+1)*14]):
  b=c['books'][id];items['book_'+id]={'slot':slot,'material':'ENCHANTED_BOOK','display_name':'&d&l'+b['name']+' '+str(b['level']),'lore':['&8BMS Arcane Library','&7Applies to: &f'+b['equipment'],'&7'+b['description'],' ','&7Price: &b'+format(b['price'],',')+' Shards','&aSuccess: 100% &8| &aDestruction: 0%',' ','&eClick to buy one book.'],'click_commands':['[player] bmsbooks buy '+id]}
 for slot,(id,u) in zip(range(36,44),c['utilities'].items()):
  items['utility_'+id]={'slot':slot,'material':u['material'],'display_name':'&b&l'+u['name'],'lore':['&8Runes & Trackers','&7'+u['description'],'&7Needed: &f'+u['count-needed'],' ','&7Price: &b'+format(u['price'],',')+' Shards','&7Quantity per purchase: &f1','&eClick to buy.'],'click_commands':['[player] bmsbooks buyitem '+id]}
 path=after/f'plugins/PixelProfiler/shops/market/{name}.yml';path.parent.mkdir(parents=True,exist_ok=True);path.write_text(yaml.safe_dump({'menu_title':':offset_-16::bms_interfaces:shop_gui_6row::offset_16:|ab_node||ab_foam|Arcane Library ('+str(page+1)+'/3)','size':54,'items':items},sort_keys=False,allow_unicode=True,width=110),encoding='utf-8')
text=(base/'market.yml').read_text(encoding='utf-8');assert 'enchantment_books' not in text
text+='\n  enchantment_books:\n    slot: 38\n    material: ENCHANTED_BOOK\n    display_name: "|ab_glow|&lEnchantment Books"\n    lore:\n    - "|ab_slate|41 enchantment books and 8 supplies"\n    - "|ab_slate|100% success and 0% destruction"\n    - "|ab_slate|Currency: Shards"\n    - " "\n    - "|ab_click|"\n    click_commands:\n    - "[openmenu] market/enchantment_books"\n'
p=after/'plugins/PixelProfiler/shops/market.yml';p.write_text(text,encoding='utf-8')
original=yaml.safe_load((root/'market_decor.yml').read_text(encoding='utf-8'))
p=after/'plugins/LivingNPC/characters/market_decor/character.yml';p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes((root/'market_decor.yml').read_bytes())
newNpc=yaml.safe_load((root/'new-merchant.yml').read_text(encoding='utf-8'))
p=after/'plugins/LivingNPC/characters/market_enchantment_books/character.yml';p.parent.mkdir(parents=True,exist_ok=True);p.write_text(yaml.safe_dump(newNpc,sort_keys=False,allow_unicode=True),encoding='utf-8')
# Package source plugin without test classes.
p=after/'plugins/BMSBookShop.jar'
with zipfile.ZipFile(p,'w',zipfile.ZIP_DEFLATED) as z:
 for f in (root/'classes').rglob('*'):
  if f.is_file() and not f.name.startswith('CheckoutTest'):z.write(f,f.relative_to(root/'classes').as_posix())
check=root/'checker'
(check/'classes').mkdir(exist_ok=True)
with zipfile.ZipFile('enchant_equipment_20261126/after/plugins/BMS Advanced Enhancement Plugin Checker.jar') as z:
 for name in ['plugin.yml','config.yml']:
  data=z.read(name)
  if name=='plugin.yml':data=re.sub(rb'(?m)^version: [^\r\n]+',b'version: 2.3.0',data)
  (check/'classes'/name).write_bytes(data)
libs=list(Path('test_server/libraries').rglob('*.jar'))+[Path('ae_inspect_20261126/AdvancedEnchantments.jar')]
r=subprocess.run(['C:/Program Files/Java/jdk-25.0.2/bin/javac.exe','-proc:none','-encoding','UTF-8','-cp',os.pathsep.join(map(str,libs)),'-d',str(check/'classes')]+[str(f) for f in check.glob('*.java')],capture_output=True,text=True);print(r.stderr);assert r.returncode==0
with zipfile.ZipFile(after/'plugins/BMS Advanced Enhancement Plugin Checker.jar','w',zipfile.ZIP_DEFLATED) as z:
 for f in (check/'classes').rglob('*'):
  if f.is_file() and not f.name.endswith('Test.class'):z.write(f,f.relative_to(check/'classes').as_posix())
# Verify exact agreed set, all menus and an unchanged native enchantment count.
recorded=json.loads(Path('E:/Thesis/cmd_cache/temp/bms-video-review/catalog.json').read_text())['shops'];names={re.sub('[^a-z]','',re.sub(r' [IVX]+$','',v['item']).lower()) for v in recorded if v['category']=='Enchantment books'}
additional={'lifesteal','critical','doublestrike','beastslayer','armored','tank','dodge','safeguard','arrowdeflect','sniper','reinforced','implants'}
assert set(c['books'])==names|additional
assert len(yaml.safe_load((after/'plugins/AdvancedEnchantments/enchantments.yml').read_text(encoding='utf-8')))==182
print('Built 41-book shop, three shuffled pages, main-market category, NPC conversion and checker 2.3.0. Exact 29+12 set verified.')
