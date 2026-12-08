import json, os, copy, sys
import sys
# Uzycie: python3 tools/generate_data.py <katalog vanilla data/minecraft> <katalog docelowy src/main/resources/data>
# "Vanilla data" to zrzut oryginalnych plikow Minecrafta 26.3 (galaz vanilla-data w repozytorium).
V=sys.argv[1] if len(sys.argv)>1 else '/home/claude/vd/data/minecraft'
R=sys.argv[2] if len(sys.argv)>2 else '/home/claude/highermountainsmod/src/main/resources/data'
def load(p): return json.load(open(os.path.join(V,p)))
def save(p,d):
    full=os.path.join(R,p); os.makedirs(os.path.dirname(full),exist_ok=True)
    with open(full,'w',encoding='utf-8') as f: json.dump(d,f,indent=2,ensure_ascii=False); f.write('\n')

NEW_HEIGHT=1088   # min_y=-64 -> najwyzszy blok Y=1023 (wielokrotnosc 16)
VANILLA_TOP_ABS=319  # najwyzszy blok generowania w Vanilla (min_y -64 + 384 - 1)

# 1) dimension type: tylko height; logical_height zostaje 384 (zachowanie Vanilla: portale, chorus)
d=load('dimension_type/overworld.json'); assert d['height']==384 and d['min_y']==-64
d['height']=NEW_HEIGHT
# chmury wyzej (na prosbe uzytkownika), zeby nie znikaly w najwyzszych gorach (Vanilla: 192.33)
d['attributes']['minecraft:visual/cloud_height']=500.0
save('minecraft/dimension_type/overworld.json',d)

# 2) noise settings overworld: tylko noise.height (reszta bez zmian)
d=load('worldgen/noise_settings/overworld.json'); assert d['noise']=={'height':384,'min_y':-64}
d['noise']['height']=NEW_HEIGHT
# Gory: wlasna funkcja gestosci terenu oraz "ridges" niosace znacznik biomu pasma.
d['noise_router']['final_density']='highermountains:final_density'
d['noise_router']['ridges']='highermountains:ridges'
d['material_rule']='highermountains:overworld'
save('minecraft/worldgen/noise_settings/overworld.json',d)

# 3) placed features zakotwiczone w gorze swiata (below_top): zamiana na stale absolutne == Vanilla
def fix_below_top(o):
    n=0
    if isinstance(o,dict):
        if set(o.keys())=={'below_top'}:
            return {'absolute': VANILLA_TOP_ABS-o['below_top']},1
        for k,v in list(o.items()):
            o[k],c=fix_below_top(v); n+=c
    elif isinstance(o,list):
        for i,v in enumerate(o):
            o[i],c=fix_below_top(v); n+=c
    return o,n
for name in ['monster_room','fossil_upper','ore_coal_upper','ore_gravel','spring_lava','spring_lava_frozen','lake_lava_underground']:
    d=load(f'worldgen/placed_feature/{name}.json')
    d,n=fix_below_top(d); assert n>=1,name
    save(f'minecraft/worldgen/placed_feature/{name}.json',d)
    print('placed_feature',name,'poprawiono',n)

# 4) cztery biomy (na bazie biomow Vanilla; rozne temperatury => rozny snieg dzieki spadkowi temperatury z wysokoscia)
def biome(base,name,temp,down,sky,extra=None):
    d=load(f'worldgen/biome/{base}.json'); d['temperature']=temp; d['downfall']=down
    d['attributes']['minecraft:visual/sky_color']=sky
    if extra: extra(d)
    save(f'highermountains/worldgen/biome/{name}.json',d)
biome('windswept_hills','low_mountains',0.5,0.5,'#7ca6ff')
biome('windswept_forest','medium_mountains',0.525,0.6,'#86a8ff')
biome('frozen_peaks','high_mountains',-0.5,0.9,'#8ea3ff')
biome('jagged_peaks','highest_mountains',-0.7,0.9,'#9aaaf5')

# 5) funkcje gestosci gor (namespace highermountains)
import copy
HM='highermountains'
save(f'{HM}/worldgen/density_function/range_type.json',{'type':f'{HM}:range_field','field':'type'})
save(f'{HM}/worldgen/density_function/range_lift.json',{'type':f'{HM}:range_field','field':'lift_offset'})
# znacznik biomu: w pasmie ridges = 2 + rodzaj (3..6), poza pasmem dokladnie Vanilla
save(f'{HM}/worldgen/density_function/ridges.json',{
  'type':'minecraft:range_choice','input':f'{HM}:range_type','min_inclusive':0.5,'max_exclusive':4.5,
  'when_in_range':{'type':'minecraft:add','left':f'{HM}:range_type','right':2.0},
  'when_out_of_range':'minecraft:overworld/ridges'})
# glebokosc terenu w gorach: ta sama prosta co w Vanilla (Y=-64..320), przedluzona do Y=1024, plus podniesienie offsetu
save(f'{HM}/worldgen/density_function/depth_m.json',{
  'type':'minecraft:add',
  'left':{'type':'minecraft:gradient','axis':'y','from_coordinate':-64,'from_value':1.5,'to_coordinate':1024,'to_value':-7.0},
  'right':{'type':'minecraft:add','left':'minecraft:overworld/offset','right':f'{HM}:range_lift'}})
def subst(o,old,new):
    if isinstance(o,str): return new if o==old else o
    if isinstance(o,dict): return {k:subst(v,old,new) for k,v in o.items()}
    if isinstance(o,list): return [subst(v,old,new) for v in o]
    return o
sc=subst(load('worldgen/density_function/overworld/sloped_cheese.json'),'minecraft:overworld/depth',f'{HM}:depth_m')
save(f'{HM}/worldgen/density_function/sloped_cheese_m.json',sc)
fd=load('worldgen/density_function/overworld/final_density.json')
inner=fd['left']['left']['input']['input']
def mountain(o):
    if isinstance(o,str): return f'{HM}:sloped_cheese_m' if o=='minecraft:overworld/sloped_cheese' else o
    if isinstance(o,list): return [mountain(v) for v in o]
    if isinstance(o,dict):
        # usuwamy "gorny slizg" Vanilla (wymuszajacy powietrze powyzej Y=256)
        if o.get('type')=='minecraft:lerp' and o.get('first')==-0.078125:
            return mountain(o['second'])
        return {k:mountain(v) for k,v in o.items()}
    return o
m_inner=mountain(copy.deepcopy(inner))
assert m_inner!=inner
fd2=copy.deepcopy(fd)
fd2['left']['left']['input']['input']={
  'type':'minecraft:range_choice','input':f'{HM}:range_lift','min_inclusive':-1000000.0,'max_exclusive':1.0e-6,
  'when_in_range':inner,'when_out_of_range':m_inner}
save(f'{HM}/worldgen/density_function/final_density.json',fd2)

# 5b) powierzchnia gor: skala (i sniezne bloki) powyzej granicy roslinnosci; ponizej - zwykla powierzchnia Vanilla
VEG={'low_mountains':190,'medium_mountains':390,'high_mountains':590,'highest_mountains':300}
BLOCK=lambda n:{'type':'minecraft:block','result_state':n}
def above_line(name,y):
    # "powyzej linii" z losowo postrzepionym pasmem +-24 bloki (nieregularna granica lasu/skaly)
    return {'type':'minecraft:not','invert':{'type':'minecraft:vertical_gradient','random_name':f'{HM}:{name}_line',
        'true_at_and_below':{'absolute':y-24},'false_at_and_above':{'absolute':y+24}}}
def cond(c,then): return {'type':'minecraft:condition','if_true':c,'then_run':then}
rules=[]
for name,y in VEG.items():
    inner=[]
    if name=='highest_mountains':
        # najwyzsze gory: cala wierzchnia warstwa to sniegowe bloki (od ok. Y300), pod spodem kamien
        inner.append(cond('minecraft:on_floor',BLOCK('minecraft:snow_block')))
    elif name=='high_mountains':
        inner.append(cond('minecraft:on_floor',cond({'type':'minecraft:noise_threshold','noise':'minecraft:surface','min_threshold':-0.15,'max_threshold':1.0e9},BLOCK('minecraft:snow_block'))))
    inner.append(BLOCK('minecraft:stone'))
    rules.append(cond({'type':'minecraft:biome','biome_is':f'{HM}:{name}'},cond(above_line(name,y),{'type':'minecraft:sequence','sequence':inner})))
mr=load('worldgen/material_rule/overworld.json')
done=False
for i,e in enumerate(mr['sequence']):
    if isinstance(e,dict) and e.get('then_run')=='minecraft:overworld/surface':
        e['then_run']={'type':'minecraft:sequence','sequence':rules+['minecraft:overworld/surface']}; done=True
assert done
save(f'{HM}/worldgen/material_rule/overworld.json',mr)

# 6) preset swiata 'normal': zrodlo biomow z nakladka gor
wp=load('worldgen/world_preset/normal.json')
ov=wp['dimensions']['minecraft:overworld']['generator']
ov['biome_source']={'type':f'{HM}:ranges','fallback':ov['biome_source'],
  'low':f'{HM}:low_mountains','medium':f'{HM}:medium_mountains','high':f'{HM}:high_mountains','highest':f'{HM}:highest_mountains'}
save('minecraft/worldgen/world_preset/normal.json',wp)
print('OK')
