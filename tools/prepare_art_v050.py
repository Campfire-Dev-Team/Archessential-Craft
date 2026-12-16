"""Author compact vanilla-style sprites through the configured Aseprite MCP."""
from pathlib import Path
import json, string
from PIL import Image, ImageDraw, ImageColor
ROOT=Path(__file__).resolve().parents[1]
ART=ROOT.parent/'art'/'v050'
ART.mkdir(exist_ok=True,parents=True)
palette={'o':'#242b32','s':'#48525c','m':'#7f8c93','l':'#b7c6c8','h':'#e5ede0',
         'g':'#394956','c':'#759cac','w':'#c7edf3','b':'#593b2c','B':'#957049','H':'#d6ad73',
         'd':'#43303f','p':'#82788e'}
def pattern(rows, colors):
 assert len(rows)==16 and all(len(r)==16 for r in rows), rows
 return [[None if c=='.' else colors[c] for c in r] for r in rows]
ingot=[
"................","................","................","......ooooooo...","....oollllllmo..",
"..oolhhllllmmmo.",".olhhhllllmmmmso.",".ollllllmmmssso.",".ommmmsssssssoo.",".ossssssssoo....",
"..ooooooo.......","................","................","................","................","................"]
# Correct fixed silhouette; shared metal shape follows vanilla isometric proportions.
ingot=[
"................","................",".......oooooo...",".....oolllllmo..","...oolhhlllmmmo.",
".oolhhhhllmmmmo.",".olllllllmmmmsso",".ommmmmmmmsssss o".replace(' ',''),".ossssssssssssoo",
"..osssssssoooo..","...ooooooo......","................","................","................","................","................"]
# Normalize only trailing transparent padding of hand-authored rows.
ingot=[r.ljust(16,'.') for r in ingot]
bottle=[
"......oooo......","......bBHs......",".....olllmo.....","......cwcg......","......cwcg......",
".....ocwcgo.....","....ocwwccgo....","...ocwcccccgo...","...cwPFFFFFgo...",
"...cwPFFFFFFg...","...cwPLFFFFFg...","...ccFFFFFDsg...","...ocFFFDDso....",
"....ogDDDso.....",".....ooooo......","................"]
base_colors=dict(palette)
items={}
metals={
'mithril_ingot':('#42616c','#729eab','#b0d4d6','#e7f6e9'),
'conductive_mithril_ingot':('#285557','#4c9091','#85c6bc','#d7edcf'),
'phase_steel_ingot':('#37354c','#645d7d','#a09bb6','#ddd7df'),
'ember_brass_ingot':('#664b2d','#ac7b43','#ddb86b','#f4df9a')}
for name,cols in metals.items():
 cs={**palette,'s':cols[0],'m':cols[1],'l':cols[2],'h':cols[3]}
 items[name]=pattern(ingot,cs)
raw=[
"................","................",".....ooo........","...ooHhlooo.....","..oHhllmmcmo....",
"..olllmmmccco...",".osmmmllhllmmo..",".ommlhhllllmmso.",".omlllmmcmsssso.",
"..ommcccmsssoo..","..ossmmssso.....","...oossooo......",".....oo.........","................","................","................"]
items['raw_mithril']=pattern([r.ljust(16,'.') for r in raw],palette)
lens=[
"................",".....oooo.......","...oollhloo.....","..omlwwwllmo....",".olwcwwcllmso...",
".olwccccllmso...",".omcgccllmsso...",".omggcclmsso....","..osmmmmsoo.....","...ooooooBHo....",
".........oHBo...","..........oHBo..","...........oBBo.","............oo..","................","................"]
items['magic_lens']=pattern(lens,palette)
notes=[
"................","....oooooooo....","...olhhhhhhlo...","..ollhhhhhhlo...","..olhssslllmo...",
"..olhllhhhhlmo..","..olhssssllmo...","..olhllhhhhlmo..","..olhssslhhmo...",
"..olhlhddddmo...","..olhldPPddmo...","..olhhdPPddmo...","..omlllDDllmo...",
"...ooooooooo....","................","................"]
items['research_notes']=pattern(notes,{**palette,'P':'#ab6d75','D':'#754957'})
slag=[
"................","................","................","................",".....oooo.......",
"...oosmmmo......","..osmmmsmso.....","..osmsmsssso....",".ossmssooosso...",
"..osssssoooso...","...ooossssso....","......ooooo.....","................","................","................","................"]
items['inert_slag']=pattern(slag,palette)
liquids={
'restoration_elixir':('#523c82','#8963b0','#c59adc','#4c326e'),
'spellward_elixir':('#294b78','#527dac','#99c8d4','#24374e'),
'cleansing_elixir':('#3b684a','#6f9e63','#bbd69b','#284337'),
'salamander_elixir':('#973d2c','#d5793c','#f6c568','#682c28'),
'windwalking_elixir':('#357475','#63aba3','#bee5c5','#2c505a'),
'empowerment_elixir':('#7c3656','#b9627e','#e9afaa','#532c45'),
'spirit_sight_elixir':('#4d507e','#858dbc','#d2d6e7','#34374f'),
'alchemical_cocktail':('#526779','#83a89e','#d1d9b3','#354755')}
for name,cols in liquids.items():
 cs={**palette,'P':cols[0],'F':cols[1],'L':cols[2],'D':cols[3]}
 rows=bottle.copy()
 if name=='salamander_elixir':rows[9]="...cwPFLFFFLg..."
 if name=='empowerment_elixir':rows[10]="...cwPLFLFLFg..."
 items[name]=pattern(rows,cs)
# NBT-based essence: neutral glass base plus a separate, white tint layer.
essence=[
"................","......oooo......",".....omllmo.....","......clcg......","......clcg......",
".....oclcgo.....","....ocwlccgo....","....cwllllcg....","....cwllllcg....",
"....ccllllsg....","....cgllsssg....","....ocsssgo.....",".....ooooo......",
"................","................","................"]
items['essence_bottle']=pattern(essence,palette)
overlay=[[None]*16 for _ in range(16)]
for y in range(8,11):
 for x in range(6,10): overlay[y][x]='#ffffff' if y==8 else '#b4b4b4' if x==9 else '#dfdfdf'
items['essence_bottle_content']=overlay
residue=[
"................","................",".......oo.......","......olmo......",".....olhlmo.....",
"....olhhlmso....","...olhhllmso....","...olhllmmso....","...omlmmmsoo....",
"....ommmsoo.....",".....osso.......","......oo........","................","................","................","................"]
items['essence_residue']=pattern(residue,palette)
# Machine surfaces: restrained steel panels, copper seals and legible inset details.
def tile(kind):
 p=[['#6e7b80' for x in range(16)] for y in range(16)]
 for y in range(16):
  for x in range(16):
   if x in (0,15) or y in (0,15):p[y][x]='#2c343b'
   elif x in (1,14) or y in (1,14):p[y][x]='#a3afb0' if x==1 or y==1 else '#48565f'
   elif (x+y*3)%19==0:p[y][x]='#74858a'
 for x,y in [(3,3),(12,3),(3,12),(12,12)]:p[y][x]='#c0c6bf';p[y+1][x]='#434e57'
 if kind=='top':
  for y in range(4,12):
   for x in range(4,12):p[y][x]='#3c4850'
  for x in range(5,11):p[5][x]='#a38051';p[10][x]='#5d4935'
  for y in range(5,11):p[y][5]='#a38051';p[y][10]='#5d4935'
 elif kind in ('front','active'):
  for y in range(5,12):
   for x in range(3,13):p[y][x]='#293239'
  for x in range(4,12):
   p[6][x]='#9baaa7'
   p[8][x]='#d9aa5b' if kind=='active' else '#566970'
   p[10][x]='#855c38' if kind=='active' else '#3e4c56'
  p[3][8]='#b8dabe'
 elif kind=='vent':
  for y in [5,7,9,11]:
   for x in range(5,11):p[y][x]='#34424d'
 elif kind=='copper':
  for y in range(2,14):
   for x in range(2,14):p[y][x]='#886944' if (x+y)%13 else '#a48555'
 return p
for k in ['front','active','top','vent','copper']: items['machine_'+k]=tile(k)
# Dark iron crucible, warm brass reinforcement, quiet liquid.
items['crucible_iron']=tile('vent')
items['crucible_rim']=tile('copper')
items['crucible_liquid']=[['#60536f' if (x+2*y)%11 else '#b29dac' for x in range(16)] for y in range(16)]
# Ore shares vanilla deepslate grammar and silver-cyan clusters (not ore dots).
import zipfile
with zipfile.ZipFile(ROOT/'.gradle-home/caches/forge_gradle/minecraft_repo/versions/1.20.1/client-extra.jar') as z:
 import io
 ore=Image.open(io.BytesIO(z.read('assets/minecraft/textures/block/deepslate.png'))).convert('RGBA')
greys=['#242b32','#394956','#48525c','#6e7b80','#7f8c93']
for y in range(16):
 for x in range(16):
  original=ore.getpixel((x,y))[0]
  ore.putpixel((x,y),ImageColor.getrgb(greys[min(4,max(0,(original-25)//18))])+(255,))
for positions in [[(3,3),(4,3),(4,4),(5,4),(5,5)],[(10,7),(11,7),(11,8),(12,8)],[(5,11),(6,11),(6,12),(7,12)]]:
 for n,pt in enumerate(positions):ore.putpixel(pt,ImageColor.getrgb(('#476871','#7ca4ad','#c1dddb','#688c9a','#9dbcc2')[n%5])+(255,))
items['deepslate_mithril_ore']=[[ '#%02x%02x%02x'%ore.getpixel((x,y))[:3] for x in range(16)] for y in range(16)]
# Build one editable atlas via MCP. Convert exact colors to one-byte symbols.
symbols=''.join(chr(i) for i in range(33,127) if chr(i)!='.')
colors=list(dict.fromkeys(c for pixels in items.values() for row in pixels for c in row if c))
# Ore adds grayscale shades: reduce visually identical colors if needed.
assert len(colors)<=len(symbols),(len(colors),len(symbols))
legend={symbols[i]:c for i,c in enumerate(colors)}
indices={c:s for s,c in legend.items()}
width,height=128,((len(items)+7)//8)*16
grid=[['.']*width for _ in range(height)]
manifest={}
for i,(name,pix) in enumerate(items.items()):
 ox,oy=(i%8)*16,(i//8)*16
 manifest[name]={'x':ox,'y':oy}
 for y,row in enumerate(pix):
  for x,c in enumerate(row):
   if c:grid[oy+y][ox+x]=indices[c]
calls=[
 {'name':'create_sprite','arguments':{'filename':'v050/material_atlas.aseprite','width':width,'height':height,'overwrite':True}},
 {'name':'draw_pixel_map','arguments':{'filename':'v050/material_atlas.aseprite','rows':[''.join(r) for r in grid],'legend':legend}},
 {'name':'export_png','arguments':{'filename':'v050/material_atlas.aseprite','output':'v050/material_atlas.png','overwrite':True}}]
(ART/'atlas_calls.json').write_text(json.dumps(calls),encoding='utf-8')
(ART/'atlas_manifest.json').write_text(json.dumps(manifest,indent=2),encoding='utf-8')
print('Prepared',len(items),'hand-shaped sprites;',len(colors),'palette colors.')
