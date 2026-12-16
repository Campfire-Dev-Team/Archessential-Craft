"""Generate first-stage alchemy data; reviewed art and guide entries are maintained separately."""
from pathlib import Path
import json, struct, zlib, gzip

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "src/main/resources"
MOD = "archessential"
def write(path, data):
    if path.startswith(("assets/archessential/models/", "assets/archessential/blockstates/")): return
    target = RES / path
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
def png(path, color, icon):
    return  # Art is authored in Aseprite/Blockbench; never overwrite it with draft sprites.

    # Original, intentionally simple 16px draft silhouettes.
    pixels = []
    for y in range(16):
        row = bytearray([0])
        for x in range(16):
            visible = (2 <= x <= 13 and 3 <= y <= 12) if icon == "ingot" else ((5 <= x <= 10 and 1 <= y <= 5) or (3 <= x <= 12 and 5 <= y <= 14))
            edge = x in (3,12) or y in (5,14) or (icon == "ingot" and y in (3,12))
            c = tuple(max(0, min(255, v + (25 if y < 8 else -20))) for v in color)
            row.extend((*((45,40,54) if edge else c), 255) if visible else (0,0,0,0))
        pixels.append(bytes(row))
    raw = b"".join(pixels)
    def chunk(name,data):
        return struct.pack(">I",len(data))+name+data+struct.pack(">I",zlib.crc32(name+data)&0xffffffff)
    data=b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",16,16,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw))+chunk(b"IEND",b"")
    p=RES/path;p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(data)

names = {
"alchemical_crucible":("炼金坩埚","Alchemical Crucible"),
"essence_distiller":("密封元质蒸馏器","Essence Distiller"),
"transmutation_furnace":("炼金转化炉","Transmutation Furnace"),
"potion_mixer":("调和台","Potion Mixer")}
for name in names:
    write(f"assets/{MOD}/blockstates/{name}.json",{"variants":{"":{"model":f"{MOD}:block/{name}"}}})
    model={"parent":"minecraft:block/cube","textures":{"down":"minecraft:block/iron_block","up":"minecraft:block/cauldron_top","north":"minecraft:block/furnace_front","south":"minecraft:block/copper_block","east":"minecraft:block/copper_block","west":"minecraft:block/copper_block","particle":"minecraft:block/copper_block"}}
    if name=="alchemical_crucible":
        model={"parent":"minecraft:block/cauldron"}
    if name=="potion_mixer":
        model={"parent":"minecraft:block/cube_all","textures":{"all":"minecraft:block/lodestone_side"}}
    if name=="essence_distiller":
        model["textures"]["north"]="minecraft:block/blast_furnace_front"
    write(f"assets/{MOD}/models/block/{name}.json",model)
    write(f"assets/{MOD}/models/item/{name}.json",{"parent":f"{MOD}:block/{name}"})
    write(f"data/{MOD}/loot_tables/blocks/{name}.json",{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":f"{MOD}:{name}"}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
# Tag entries append to originals.
for tag in ["minecraft/tags/blocks/mineable/pickaxe","minecraft/tags/blocks/needs_stone_tool"]:
    path=f"data/{tag}.json"; full=RES/path
    data=json.loads(full.read_text(encoding="utf-8-sig")) if full.exists() else {"replace":False,"values":[]}
    for name in names:
        if f"{MOD}:{name}" not in data["values"]:data["values"].append(f"{MOD}:{name}")
    write(path,data)
write(f"data/{MOD}/tags/blocks/alchemical_heat_sources.json",{"replace":False,"values":["minecraft:campfire","minecraft:soul_campfire","minecraft:fire","minecraft:soul_fire","minecraft:lava","minecraft:magma_block"]})
write(f"data/{MOD}/tags/damage_type/spell.json",{"replace":False,"values":["minecraft:magic","minecraft:indirect_magic","minecraft:dragon_breath"]})

def shaped(name,pattern,key,result):
    write(f"data/{MOD}/recipes/{name}.json",{"type":"minecraft:crafting_shaped","pattern":pattern,"key":{k:{"item":v} for k,v in key.items()},"result":{"item":result}})
shaped("alchemical_crucible",["I I","ICI","III"],{"I":"minecraft:iron_ingot","C":"minecraft:cauldron"},f"{MOD}:alchemical_crucible")
shaped("essence_distiller",[" G ","ICI","FFF"],{"G":"minecraft:glass","I":"minecraft:iron_ingot","C":f"{MOD}:alchemical_crucible","F":"minecraft:copper_ingot"},f"{MOD}:essence_distiller")
shaped("transmutation_furnace",["ICI","MFM","III"],{"I":"minecraft:iron_ingot","C":"minecraft:amethyst_shard","M":f"{MOD}:mithril_ingot","F":"minecraft:furnace"},f"{MOD}:transmutation_furnace")
shaped("potion_mixer",["G G","ABA","SSS"],{"G":"minecraft:glass_bottle","A":"minecraft:amethyst_shard","B":"minecraft:brewing_stand","S":"minecraft:stone"},f"{MOD}:potion_mixer")

materials={
"conductive_mithril_ingot":("导魔秘银锭","Conductive Mithril Ingot",(104,204,210)),
"phase_steel_ingot":("镇相钢锭","Phase Steel Ingot",(107,123,160)),
"ember_brass_ingot":("熔心黄铜锭","Ember Brass Ingot",(216,150,52)),
"inert_slag":("惰性渣","Inert Slag",(91,82,95))}
elixirs={
"restoration":("回灵剂","Restoration Elixir",(145,85,207)),
"spellward":("护脉剂","Spellward Elixir",(92,135,217)),
"cleansing":("净化酊剂","Cleansing Tincture",(143,196,162)),
"salamander":("火蜥蜴药","Salamander Elixir",(241,149,52)),
"windwalking":("风行药","Windwalking Elixir",(127,207,169)),
"empowerment":("强化灵药","Empowerment Elixir",(209,71,146)),
"spirit_sight":("灵视剂","Spirit Sight Elixir",(190,169,232))}
all_items={**materials,**{name+"_elixir":v for name,v in elixirs.items()},
"essence_bottle":("瓶装元质","Bottled Essence",(154,172,235)),
"essence_residue":("凝结元质","Condensed Essence",(148,162,184)),
"alchemical_cocktail":("复方炼金药剂","Alchemical Cocktail",(217,125,190))}
for name,(_,_,color) in all_items.items():
    write(f"assets/{MOD}/models/item/{name}.json",{"parent":"minecraft:item/generated","textures":{"layer0":f"{MOD}:item/{name}"}})
    png(f"assets/{MOD}/textures/item/{name}.png",color,"ingot" if name in materials else "bottle")

aspects={
"apple":({"water":2,"earth":1},{"vital":3,"flowing":1}),
"coal":({"fire":3,"earth":1},{"stable":2}),
"charcoal":({"fire":3,"earth":1},{"stable":2}),
"stone":({"earth":3},{"stable":2}),
"feather":({"air":3},{"flowing":2,"vital":1}),
"blaze_powder":({"fire":4,"air":1},{"flowing":1}),
"redstone":({"earth":1,"air":1},{"flowing":3}),
"glow_berries":({"water":2,"air":1},{"vital":2,"flowing":1}),
"sugar_cane":({"water":3},{"flowing":2,"vital":1}),
"amethyst_shard":({"earth":2,"air":1},{"stable":3}),
"clay_ball":({"earth":2,"water":2},{"stable":1}),
"wheat_seeds":({"earth":1},{"vital":2}),
"rotten_flesh":({"water":1},{"vital":2}),
"quartz":({"earth":2},{"stable":4}),
"snowball":({"water":4},{}),
"sand":({"earth":2},{"stable":1}),
"kelp":({"water":2},{"vital":1}),
"gunpowder":({"fire":2,"air":2},{"flowing":1})}
for name,(elements,qualities) in aspects.items():
    write(f"data/{MOD}/item_aspects/{name}.json",{"item":f"minecraft:{name}","aspects":{"elements":elements,"qualities":qualities}})

def recipe(name, inputs, aspects, mana, duration, outputs, station="furnace", power=0):
    write(f"data/{MOD}/recipes/{name}.json",{"type":f"{MOD}:alchemy","station":station,
        "ingredients":[{"ingredient":{"item":item},"count":n} for item,n in inputs]+[{"essence":key,"count":n} for key,n in aspects.items()],
        "mana_cost":mana,"power_per_tick":power,"duration":duration,
        "results":[{"item":item,"count":n} for item,n in outputs]})
recipe("conductive_mithril",[(f"{MOD}:mithril_ingot",1),("minecraft:copper_ingot",1)],{"air":4,"flowing":6,"stable":2},24,160,[(f"{MOD}:conductive_mithril_ingot",1)])
recipe("phase_steel",[("minecraft:iron_ingot",2),("minecraft:obsidian",1)],{"earth":8,"stable":8,"water":2},32,240,[(f"{MOD}:phase_steel_ingot",2),(f"{MOD}:inert_slag",1)])
recipe("ember_brass",[("minecraft:copper_ingot",2),("minecraft:gold_nugget",2)],{"fire":6,"earth":4,"stable":4},24,180,[(f"{MOD}:ember_brass_ingot",2)])
reagents={
"restoration":([("minecraft:glow_berries",2),("minecraft:glistering_melon_slice",1)],{"water":4,"vital":6,"flowing":4}),
"spellward":([("minecraft:amethyst_shard",1),("minecraft:iron_nugget",3)],{"earth":4,"stable":6}),
"cleansing":([("minecraft:honey_bottle",1),("minecraft:sugar",1)],{"water":4,"vital":4}),
"salamander":([("minecraft:magma_cream",1),("minecraft:blaze_powder",1)],{"fire":6,"stable":4}),
"windwalking":([("minecraft:rabbit_foot",1),("minecraft:feather",2)],{"air":6,"flowing":6}),
"empowerment":([("minecraft:blaze_powder",1),("minecraft:redstone",2)],{"fire":4,"vital":4,"flowing":6}),
"spirit_sight":([("minecraft:golden_carrot",1),("minecraft:amethyst_shard",1)],{"air":4,"stable":4,"flowing":2})}
for name,(ingredients,a) in reagents.items():
    ingredients=[*ingredients,("minecraft:glass_bottle",1),("minecraft:water_bucket",1)]
    outputs=[(f"{MOD}:{name}_elixir",1),("minecraft:bucket",1)]
    if name=="cleansing":outputs.append(("minecraft:glass_bottle",1)) # Honey bottle's container.
    recipe(name+"_elixir",ingredients,a,20,120,outputs,station="furnace")

# Practical, server-owned discovery progression; these entries are awarded by actual observation/use.
advnames={"observation":("元质初见","Observe the Essentials","archessential:magic_lens"),
"crucible":("第一缕元质","First Essences","archessential:alchemical_crucible"),
"distillation":("受控蒸馏","Controlled Distillation","archessential:essence_distiller"),
"transmutation":("定向转化","Directed Transmutation","archessential:transmutation_furnace"),
"mixing":("调和之艺","The Art of Blending","archessential:potion_mixer")}
for name,(_,_,icon) in advnames.items():
    parent={"crucible":"observation","distillation":"crucible","transmutation":"distillation","mixing":"distillation"}.get(name)
    a={"criteria":{"learn":{"trigger":"minecraft:impossible"}},"display":{"icon":{"item":icon},"title":{"translate":f"research.{MOD}.{name}"},"description":{"translate":f"research.{MOD}.{name}.description"},"frame":"task","show_toast":True,"announce_to_chat":False,"hidden":False}}
    if parent:a["parent"]=f"{MOD}:alchemy/{parent}"
    else:a["display"]["background"]="minecraft:textures/block/deepslate.png"
    write(f"data/{MOD}/advancements/alchemy/{name}.json",a)

zh={
"gui.archessential.materials":"材料","gui.archessential.catalyst":"催化剂","gui.archessential.bottle":"装瓶",
"gui.archessential.drain":"卸载","gui.archessential.charge":"注魔","gui.archessential.toggle":"启停",
"gui.archessential.cancel":"取消","gui.archessential.auto":"自动","gui.archessential.selection":"导出：%s",
"item.archessential.essence_contents":"%s元质（%s点）",
"tooltip.archessential.essence":"像普通原料一样放入转化炉；剩余元质与空瓶返还。",
"message.archessential.remedy_cooldown":"回灵药效尚未消退，请稍候。",
"message.archessential.research_required":"需要先掌握：%s"}
zh.update({"gui.archessential.draining":"自动中", "gui.archessential.fuel":"蒸馏器燃料", "gui.archessential.empty_bottle":"装瓶用玻璃瓶", "gui.archessential.output":"仅输出", "attribute.archessential.spell_power":"法强倍率", "attribute.archessential.spell_cooldown":"法术冷却倍率"})
en={
"gui.archessential.materials":"Inputs","gui.archessential.catalyst":"Catalyst","gui.archessential.bottle":"Bottle",
"gui.archessential.drain":"Unload","gui.archessential.charge":"Charge","gui.archessential.toggle":"Run",
"gui.archessential.cancel":"Cancel","gui.archessential.auto":"Auto","gui.archessential.selection":"Export: %s",
"item.archessential.essence_contents":"%s Essence (%s)",
"tooltip.archessential.essence":"Place with ordinary ingredients; unused essence and bottles are returned.",
"message.archessential.remedy_cooldown":"The restoration elixir is still on cooldown.",
"message.archessential.research_required":"First learn: %s"}
en.update({"gui.archessential.draining":"Auto", "gui.archessential.fuel":"Distiller fuel", "gui.archessential.empty_bottle":"Empty bottles", "gui.archessential.essence_input":"Bottled or condensed essence input", "gui.archessential.output":"Output only", "attribute.archessential.spell_power":"Spell power multiplier", "attribute.archessential.spell_cooldown":"Spell cooldown multiplier"})
for name,(cn,english) in names.items():
    zh[f"block.{MOD}.{name}"]=cn;en[f"block.{MOD}.{name}"]=english
for name,(cn,english,_) in all_items.items():
    zh[f"item.{MOD}.{name}"]=cn;en[f"item.{MOD}.{name}"]=english
for i,(cn,eng) in enumerate(zip(["水","火","土","风","活素","流素","定素"],["Water","Fire","Earth","Air","Vital","Flowing","Stable"])):
    name=["water","fire","earth","air","vital","flowing","stable"][i]
    zh[f"aspect.{MOD}.{name}"]=cn;en[f"aspect.{MOD}.{name}"]=eng
for key,cn,eng in [
("mana_restoration","回灵","Mana Restoration"),("cleansing","净化","Cleansing"),
("spell_ward","护脉","Spell Ward"),("salamander","火蜥蜴","Salamander"),
("windwalking","风行","Windwalking"),("empowerment","强化灵药","Empowerment"),("spirit_sight","灵视","Spirit Sight")]:
    zh[f"effect.{MOD}.{key}"]=cn;en[f"effect.{MOD}.{key}"]=eng
for i,(cn,eng) in enumerate(zip(
["待机","红石/手动暂停","运行","等待有效材料","输出/库存已满","需要热源/燃料","魔力或元质不足","就绪","尚未完成研究","坩埚喷溅","配方变更已退款"],
["Idle","Redstone/manual pause","Running","Waiting for inputs","Output/storage full","Needs heat/fuel","Needs mana/aspects","Ready","Research required","Crucible splash","Recipe changed: refunded"])):
    zh[f"gui.{MOD}.status.{i}"]=cn;en[f"gui.{MOD}.status.{i}"]=eng
for name,(cn,eng,_) in advnames.items():
    zh[f"research.{MOD}.{name}"]=cn;en[f"research.{MOD}.{name}"]=eng
    zh[f"research.{MOD}.{name}.description"]="亲手观察并使用炼金设备，记录获得的知识。"
    en[f"research.{MOD}.{name}.description"]="Observe and use alchemical equipment to record your knowledge."
for name,(cn,eng,_) in elixirs.items():
    for form in ["potion","splash_potion","lingering_potion"]:
        zh[f"item.minecraft.{form}.effect.{name}"]=cn
        en[f"item.minecraft.{form}.effect.{name}"]=eng
for lang,add in [("zh_cn",zh),("en_us",en)]:
    path=f"assets/{MOD}/lang/{lang}.json";full=RES/path
    data=json.loads(full.read_text(encoding="utf-8-sig"));data.update(add);write(path,data)
# Small test structure independent of external mods/templates.
def nstring(s):
    raw=s.encode();return struct.pack(">H",len(raw))+raw
def tag(kind,name,payload):return bytes([kind])+nstring(name)+payload
size=tag(9,"size",bytes([3])+struct.pack(">i",3)+struct.pack(">iii",5,5,5))
palette=tag(9,"palette",bytes([10])+struct.pack(">i",1)+tag(8,"Name",nstring("minecraft:air"))+b"\0")
blocks=tag(9,"blocks",bytes([10])+struct.pack(">i",0))
entities=tag(9,"entities",bytes([10])+struct.pack(">i",0))
data=b"\x0a\0\0"+tag(3,"DataVersion",struct.pack(">i",3465))+size+palette+blocks+entities+b"\0"
p=RES/f"data/{MOD}/structures/alchemy_test.nbt";p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(gzip.compress(data))
print("Generated alchemy recipes, progression, localization and test structure; reviewed art preserved.")

# Patchouli entries are authored separately; never regenerate reviewed guide controls.
