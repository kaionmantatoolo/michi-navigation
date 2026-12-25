"""Binary read-only drawing fixture: MCH1 + count, tier byte, vertex count, float lon/lat.
The HK derived database is ODbL; see DATA_LICENSE.md.
"""
import json, pathlib, struct, gzip
root=pathlib.Path(__file__).resolve().parents[1]
a=root/'app/src/main/assets'
data=root/'data'
for source,dest,synthetic in [('hk-roads.geojson','hk-roads.bin',False),('night.json','demo-roads.bin',True)]:
    src=data/source
    j=json.loads(src.read_text() if src.exists() else gzip.decompress((data/(source+'.gz')).read_bytes()))
    fs=j['sources']['fixture']['data']['features'] if synthetic else j['features']
    tiers={'minor':0,'secondary':1,'major':2,'route':3,'marker':4,'land':5,'water':6,'park':7}
    records=[]
    for f in fs:
        g=f['geometry']; t=tiers[f['properties']['kind' if synthetic else 'tier']]
        points=g['coordinates'] if g['type']=='LineString' else [g['coordinates']] if g['type']=='Point' else g['coordinates'][0]
        records.append((t,points))
    with (a/dest).open('wb') as f:
        f.write(b'MCH1'+struct.pack('>I',len(records)))
        for t,points in records:
            f.write(struct.pack('>BI',t,len(points)))
            for x,y in points: f.write(struct.pack('>ff',x,y))
    print(dest,len(records),(a/dest).stat().st_size)
