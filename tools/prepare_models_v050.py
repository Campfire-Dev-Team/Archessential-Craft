from pathlib import Path
import json
ROOT=Path(__file__).resolve().parents[1]
ART=ROOT.parent/'art/v050'
RES=ROOT/'src/main/resources/assets/archessential'
def cube(name,a,b,texture,face=None):
 return {'name':name,'from':a,'to':b,'texture':texture,'face':face}
models={}
c=[]
c.append(cube('basin_floor',[2,2,2],[14,4,14],'crucible_iron'))
for x in (2,11):
 for z in (2,11): c.append(cube('foot',[x,0,z],[x+3,2,z+3],'crucible_iron'))
for a,b in [([1,4,1],[3,12,15]),([13,4,1],[15,12,15]),([3,4,1],[13,12,3]),([3,4,13],[13,12,15])]:c.append(cube('iron_wall',a,b,'crucible_iron'))
for a,b in [([1,12,1],[3,13,15]),([13,12,1],[15,13,15]),([3,12,1],[13,13,3]),([3,12,13],[13,13,15])]:c.append(cube('brass_lip',a,b,'crucible_rim'))
for a,b in [([0,7,5],[1,10,11]),([15,7,5],[16,10,11])]:c.append(cube('handle',a,b,'crucible_rim'))
models['alchemical_crucible']=c
models['alchemical_crucible_filled']=c+[cube('liquid',[3,9.5,3],[13,9.51,13],'crucible_liquid')]
models['essence_distiller']=[
 cube('steel_body',[1,4,1],[13,13,15],'machine_vent'),
 cube('heated_base',[1,0,1],[13,4,15],'machine_front','north'),
 cube('lid',[1,13,1],[13,15,15],'machine_top'),
 cube('condenser_tube',[13,6,5],[15,12,7],'machine_copper'),
 cube('condenser_neck',[10,12,5],[15,14,7],'machine_copper'),
 cube('drain',[13,4,5],[16,6,7],'machine_copper')]
models['transmutation_furnace']=[
 cube('frame',[0,0,0],[16,16,16],'machine_vent'),
 cube('door',[2,3,-.1],[14,13,0],'machine_front'),
 cube('top_plate',[1,16,1],[15,16.1,15],'machine_top')]
models['potion_mixer']=[
 cube('base',[1,0,1],[15,3,15],'machine_top'),
 cube('mixing_bowl',[3,3,3],[13,5,13],'machine_copper'),
 cube('column',[2,8,11],[4,13,13],'machine_vent'),
 cube('arm',[2,13,6],[10,15,13],'machine_copper'),
 cube('stirrer',[7,5,7],[9,13,9],'crucible_iron'),
 cube('bowl_west',[2,4,2],[4,8,14],'crucible_rim'),
 cube('bowl_east',[12,4,2],[14,8,14],'crucible_rim'),
 cube('bowl_front',[4,4,2],[12,8,4],'crucible_rim'),
 cube('bowl_back',[4,4,12],[12,8,14],'crucible_rim'),
 cube('potion',[4,5.2,4],[12,5.21,12],'crucible_liquid')]
# New active textures use the same geometry, distinct emission-like colored front.
models['essence_distiller_active']=[dict(p,texture='machine_active' if p['texture']=='machine_front' else p['texture']) for p in models['essence_distiller']]
models['transmutation_furnace_active']=[dict(p,texture='machine_active' if p['texture']=='machine_front' else p['texture']) for p in models['transmutation_furnace']]
code="""
const textures={};
for(const name of [...new Set(params.cubes.map(c=>c.texture))]){
 const tex=new Texture({name:name+'.png',namespace:'archessential',folder:'block'}).fromPath(params.textureDir+'/'+name+'.png').add(false);
 tex.namespace='archessential'; tex.folder='block'; textures[name]=tex;
}
Undo.initEdit({elements:[],textures:Object.values(textures)});
for(const spec of params.cubes){
 const cube=new Cube({name:spec.name,from:spec.from,to:spec.to,box_uv:false,autouv:0}).init();
 for(const [direction,face] of Object.entries(cube.faces)){
  face.texture=textures[spec.texture].uuid;
  const size=cube.to.map((v,i)=>v-cube.from[i]);
  const w=(direction==='east'||direction==='west')?size[2]:size[0];
  const h=(direction==='up'||direction==='down')?size[2]:size[1];
  face.uv=spec.texture==='crucible_rim'||spec.texture==='machine_copper'?[2,2,Math.min(16,2+w),Math.min(16,2+h)]:[0,0,Math.min(16,w),Math.min(16,h)];
  if(spec.face && direction!==spec.face)face.texture=textures['machine_vent']?.uuid||textures[spec.texture].uuid;
 }
}
Project.parent='minecraft:block/block'; Undo.finishEdit('Build alchemy machine');
Canvas.updateAll();
return {cubes:Cube.all.length,textures:Texture.all.length};
"""
calls=[]
for name,cubes in models.items():
 calls += [
 {'name':'new_project','arguments':{'format':'java_block','name':name,'texture_width':16,'texture_height':16}},
 {'name':'execute_script','arguments':{'code':code,'params':{'cubes':cubes,'textureDir':str(RES/'textures/block').replace('\\','/')}}},
 {'name':'save_project','arguments':{'path':str(ART/(name+'.bbmodel')).replace('\\','/')}},
 {'name':'export_model','arguments':{'path':str(RES/'models/block'/(name+'.json')).replace('\\','/'),'codec':'java_block'}},
 {'name':'check_model','arguments':{}}
 ]
 if name in ('alchemical_crucible_filled','essence_distiller','potion_mixer'):
  calls.append({'name':'screenshot','arguments':{'view':'front_right','width':720,'height':600},'output':str(ART/(name+'_preview.json'))})
(ART/'model_calls.json').write_text(json.dumps(calls),encoding='utf-8')
print('Prepared',len(models),'Blockbench models')
