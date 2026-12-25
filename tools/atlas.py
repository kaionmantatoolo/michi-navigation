"""Offline HK preview atlas. OSM contributors / ODbL. See DATA_LICENSE.md."""
import osmium, struct, sys, pathlib, hashlib, math
src=pathlib.Path(sys.argv[1])
dest=pathlib.Path('auto/src/main/assets/atlas.bin')
dest.parent.mkdir(parents=True,exist_ok=True)
labels,shapes,roads,rules={},[],[],[]
nodes={}
classes='motorway trunk primary secondary tertiary residential unclassified living_street service'.split()
def title(t):
    return ' · '.join(dict.fromkeys(filter(None,[t.get('name:zh-Hant') or t.get('name:zh') or t.get('name'),t.get('name:en')])))[:150]
def label(name,x,y,rank):
    if name and 113.8<x<114.52 and 22.14<y<22.58:
        labels.setdefault((name,round(x,2),round(y,2)),(rank,x,y,name))
class Extract(osmium.SimpleHandler):
    def node(self,n):
        t=n.tags
        if any(k in t for k in ('place','amenity','shop','tourism','railway','leisure','office','building')):
            label(title(t),n.location.lon,n.location.lat,0 if t.get('place') in ('city','town','suburb') else 3)
    def relation(self,r):
        t=r.tags
        if t.get('type')!='restriction':return
        kind=t.get('restriction:motorcar') or t.get('restriction','')
        if not kind.startswith(('no_','only_')):return
        via=[m.ref for m in r.members if m.role=='via' and m.type=='n']
        for a in r.members:
            if a.role!='from':continue
            for b in r.members:
                if b.role=='to' and len(via)==1 and a.ref!=b.ref:rules.append((via[0],a.ref,b.ref,kind.startswith('only_')))
    def way(self,w):
        t=w.tags
        h=t.get('highway','').replace('_link','')
        kind=1 if t.get('natural')=='coastline' else 2 if t.get('natural')=='water' else 3 if t.get('leisure') in ('park','garden') or t.get('natural')=='wood' else 4 if 'building' in t else 0
        name=title(t)
        if not kind and h not in classes and not name:return
        if len(w.nodes)<2 or any(not n.location.valid() for n in w.nodes):return
        pts=[(n.lon,n.lat) for n in w.nodes]
        x,y=pts[len(pts)//2]
        if name:
            if h in classes:label(name,x,y,1 if classes.index(h)<4 else 2)
            elif kind==4 or 'amenity' in t or 'shop' in t or 'tourism' in t or kind==3:label(name,x,y,3)
        if kind and (kind==1 or w.is_closed()) and len(pts)<5000:
            shapes.append((kind,pts))
        if h not in classes or not (113.8<x<114.52 and 22.14<y<22.58):return
        access=next((t[k] for k in ('motorcar','motor_vehicle','vehicle','access') if k in t),'yes')
        if access not in ('yes','permissive','designated') or 'access:conditional' in t or 'motor_vehicle:conditional' in t:return
        one=t.get('oneway','yes' if h=='motorway' or t.get('junction')=='roundabout' else 'no')
        if one not in ('yes','1','true','-1','no','0','false'):return
        ids=[nodes.setdefault(n.ref,(len(nodes),p))[0] for n,p in zip(w.nodes,pts)]
        if one=='-1':ids.reverse()
        roads.append((w.id,one in ('no','0','false'),ids,name))
Extract().apply_file(str(src),locations=True,idx='flex_mem')
active=[r for r in rules if r[0] in nodes]
assert len(nodes)>10000 and len(labels)>3000 and len(roads)>10000
with dest.open('wb') as f:
    def put(fmt,*args):f.write(struct.pack('>'+fmt,*args))
    def string(s):
        b=s.encode();put('H',len(b));f.write(b)
    put('6I',0x4d434805,len(labels),len(shapes),len(nodes),len(roads),len(active))
    for rank,x,y,name in sorted(labels.values()):put('Bff',rank,x,y);string(name)
    for kind,pts in sorted(shapes,key=lambda s:-s[0]):
        put('BH',kind,len(pts))
        for p in pts:put('ff',*p)
    for i,p in nodes.values():put('ff',*p)
    for way,both,ids,name in roads:
        put('Q?I',way,both,len(ids));put(str(len(ids))+'I',*ids);string(name)
    for via,a,b,only in active:put('IQQ?',nodes[via][0],a,b,only)
print('atlas counts',len(labels),len(shapes),len(nodes),len(roads),len(active),dest.stat().st_size)
print('source SHA-256',hashlib.sha256(src.read_bytes()).hexdigest())
