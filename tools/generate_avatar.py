import trimesh, numpy as np
from collections import defaultdict
from pathlib import Path

OUT = Path("app/src/main/assets/assiliano.glb")
OUT.parent.mkdir(parents=True, exist_ok=True)
scene = trimesh.Scene()

def material(color, metallic=0.0, roughness=0.5):
    return trimesh.visual.material.PBRMaterial(baseColorFactor=list(color), metallicFactor=metallic, roughnessFactor=roughness)

SKIN=material([0.78,0.56,0.43,1]); LIGHT=material([0.88,0.68,0.55,1])
RED=material([0.72,0.025,0.055,1],0.05,0.35); BLACK=material([0.035,0.025,0.04,1],0.15,0.3)
HAIR=material([0.12,0.045,0.025,1],0.05,0.3); HAIR2=material([0.22,0.085,0.035,1],0.08,0.3)
WHITE=material([0.96,0.92,0.88,1]); IRIS=material([0.16,0.075,0.035,1])
LIP=material([0.48,0.055,0.09,1]); GOLD=material([0.78,0.48,0.08,1],0.75,0.22)

def add(mesh,name,mat):
    mesh.visual.material=mat
    scene.add_geometry(mesh,node_name=name,geom_name=name)

def ball(name,center,scale,mat):
    m=trimesh.creation.icosphere(subdivisions=2,radius=1)
    m.apply_scale(scale);m.apply_translation(center);add(m,name,mat)

def rod(name,a,b,r1,r2,mat,sections=20):
    a=np.array(a,float);b=np.array(b,float);d=b-a;h=np.linalg.norm(d)
    m=trimesh.creation.cylinder(radius=r1,height=h,sections=sections)
    z=m.vertices[:,2];t=(z-z.min())/(z.max()-z.min()+1e-9)
    m.vertices[:,:2]*=(r1+(r2-r1)*t)[:,None]
    m.apply_transform(trimesh.geometry.align_vectors([0,0,1],d));m.apply_translation((a+b)/2)
    add(m,name,mat)

def line(name,points,r,mat):
    p=np.array(points,float)
    for i in range(len(p)-1): rod(name+str(i),p[i],p[i+1],r,r,mat,12)
    for i,q in enumerate(p): ball(name+"joint"+str(i),q,[r]*3,mat)

# Shoes and legs
for x in [-.16,.16]:
    ball("foot",[x,.12,-.12],[.13,.25,.29],SKIN)
    ball("shoe",[x,.10,-.14],[.14,.10,.30],BLACK)
    rod("heel",[x,.02,.02],[x,.20,.02],.035,.025,BLACK,12)
    ball("thigh",[x,.60,.015],[.16,.48,.17],SKIN)
    ball("knee",[x,.36,-.005],[.125,.15,.13],LIGHT)
    ball("calf",[x,.23,.02],[.105,.24,.12],SKIN)
# Skirt, belt, waist, red top
ball("hips",[0,1.02,.015],[.34,.24,.20],SKIN)
rod("skirt",[0,1.15,0],[0,.91,0],.25,.39,BLACK,48)
rod("belt",[0,1.16,0],[0,1.12,0],.265,.265,GOLD,48)
ball("buckle",[0,1.14,-.255],[.055,.045,.025],GOLD)
ball("waist",[0,1.31,.005],[.235,.20,.16],SKIN)
ball("top_body",[0,1.55,0],[.32,.29,.19],RED)
ball("top_left",[-.14,1.62,-.005],[.18,.16,.18],RED)
ball("top_right",[.14,1.62,-.005],[.18,.16,.18],RED)
rod("neck",[0,1.72,0],[0,1.91,0],.09,.105,SKIN,24)
# Face
ball("head",[0,2.08,0],[.235,.30,.205],LIGHT)
for x in [-.235,.235]:
    ball("ear",[x,2.07,0],[.055,.085,.045],SKIN)
    ball("earring",[x*1.08,1.98,-.01],[.025,.06,.025],GOLD)
for x in [-.085,.085]:
    ball("eye_white",[x,2.13,-.178],[.052,.032,.018],WHITE)
    ball("iris",[x,2.13,-.196],[.022,.025,.012],IRIS)
    ball("pupil",[x,2.13,-.205],[.010,.014,.006],BLACK)
    line("brow",[[x-.045,2.19,-.18],[x,2.205,-.19],[x+.045,2.19,-.18]],.012,HAIR)
ball("nose_bridge",[0,2.075,-.185],[.035,.07,.035],SKIN)
ball("nose_tip",[0,2.035,-.215],[.045,.028,.035],LIGHT)
ball("upper_lip",[0,1.995,-.192],[.065,.018,.018],LIP)
ball("lower_lip",[0,1.975,-.19],[.055,.018,.018],LIP)
# Long brown hair and loose curls
ball("hair_cap",[0,2.20,.025],[.25,.24,.225],HAIR)
ball("hair_back",[0,1.99,.16],[.245,.42,.14],HAIR)
for x in [-.20,.20]:
    ball("side_hair",[x,2.04,.015],[.075,.30,.09],HAIR2)
    for j in range(3):
        xx=x+(j-1)*.035
        line("curl",[[xx,2.20,-.02],[xx+x*.12,2.08,-.035],[xx-x*.06,1.92,-.04],[xx+x*.10,1.78,-.035],[xx,1.62,-.02]],.026,HAIR2 if j==1 else HAIR)
# Arms and hands
for side,sgn in [("L",-1),("R",1)]:
    shoulder=[sgn*.28,1.65,0];elbow=[sgn*.40,1.42,-.015];wrist=[sgn*.43,1.20,-.06]
    ball(side+"_shoulder",shoulder,[.12,.13,.13],RED)
    rod(side+"_upperarm",shoulder,elbow,.09,.07,SKIN)
    ball(side+"_elbow",elbow,[.075]*3,SKIN)
    rod(side+"_forearm",elbow,wrist,.07,.045,SKIN)
    ball(side+"_hand",wrist,[.075,.10,.045],LIGHT)
    for k in range(4):
        xx=sgn*.43+(k-1.5)*.033
        line(side+"_finger",[[xx,1.18,-.065],[xx+sgn*.008,1.12,-.075],[xx+sgn*.012,1.08,-.08]],.014,SKIN)
line("necklace",[[-.10,1.82,-.08],[-.06,1.76,-.12],[0,1.73,-.13],[.06,1.76,-.12],[.10,1.82,-.08]],.009,GOLD)
ball("pendant",[0,1.73,-.145],[.035,.045,.018],GOLD)
base=trimesh.creation.cylinder(radius=.48,height=.035,sections=48);base.apply_translation([0,.0,0]);add(base,"stage_base",material([.24,.17,.30,1],.25,.4))

# Batch geometry by material to keep the mobile GLB lightweight; keep shirt separately editable.
groups=defaultdict(list)
for name,mesh in list(scene.geometry.items()):
    color=tuple(int(v) for v in mesh.visual.material.baseColorFactor)
    group="top_parts" if name in ("top_body","top_left","top_right") else ("lips" if name in ("upper_lip","lower_lip") else "material_"+str(color))
    groups[group].append(mesh)
compact=trimesh.Scene()
for name,meshes in groups.items():
    merged=trimesh.util.concatenate(meshes)
    merged.visual.material=meshes[0].visual.material
    compact.add_geometry(merged,node_name=name,geom_name=name)
compact.export(OUT)
print(f"Generated {OUT} ({OUT.stat().st_size} bytes)")
