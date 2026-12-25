"""Produce a limited, non-routing road-layer sample from a Geofabrik HK PBF.
Data licensed ODbL, visible attribution required; original extract URL in DATA_LICENSE.md.
Usage: pip install osmium ; python tools/make_hk_roads.py /path/to/hong-kong.osm.pbf
"""
import hashlib, json, pathlib, sys, osmium
root=pathlib.Path(__file__).resolve().parents[1]
out=root/'data'
p=pathlib.Path(sys.argv[1])
classes={'motorway','motorway_link','trunk','trunk_link','primary','primary_link','secondary','secondary_link','tertiary','tertiary_link','residential','living_street','unclassified'}
class W(osmium.SimpleHandler):
    def __init__(self):
        super().__init__(); self.features=[]
    def way(self,w):
        h=w.tags.get('highway','')
        if h not in classes: return
        points=[]
        try:
            for n in w.nodes:
                if not n.location.valid(): return
                pt=[round(n.lon,5),round(n.lat,5)]
                if not points or pt!=points[-1]: points.append(pt)
        except osmium.InvalidLocationError: return
        if len(points)<2: return
        tier='major' if h in ('motorway','motorway_link','trunk','trunk_link','primary','primary_link') else 'secondary' if h.startswith(('secondary','tertiary')) else 'minor'
        self.features.append({'type':'Feature','properties':{'tier':tier,'osmWay':str(w.id)},'geometry':{'type':'LineString','coordinates':points}})
w=W(); w.apply_file(str(p),locations=True,idx='flex_mem')
with (out/'hk-roads.geojson').open('w') as f: json.dump({'type':'FeatureCollection','features':w.features},f,separators=(',',':'))
for mode,col in {'night':{'bg':'#182630','major':'#91AAB7','secondary':'#617B89','minor':'#3F5660'},'day':{'bg':'#EDF0EF','major':'#526E80','secondary':'#899DA4','minor':'#B5C3C4'}}.items():
    layers=[{'id':'background','type':'background','paint':{'background-color':col['bg']}}]
    for tier,z,width in [('minor',12,1.2),('secondary',9,2.0),('major',5,3.4)]:
        layers.append({'id':tier,'type':'line','source':'roads','minzoom':z,'filter':['==','tier',tier],'layout':{'line-cap':'round','line-join':'round'},'paint':{'line-color':col[tier],'line-width':width}})
    (out/f'hk-{mode}.style.json').write_text(json.dumps({'version':8,'name':'Michi HK road preview','sources':{'roads':{'type':'geojson','data':'@@DATA@@'}},'layers':layers},separators=(',',':')))
digest=hashlib.sha256(p.read_bytes()).hexdigest()
(root/'DATA_LICENSE.md').write_text(f"""# Hong Kong road-layer data\n\n© OpenStreetMap contributors, Open Database License (ODbL) 1.0. [Copyright and license](https://www.openstreetmap.org/copyright); [ODbL text](https://opendatacommons.org/licenses/odbl/1-0/).\n\nSource: [Geofabrik Hong Kong extract](https://download.geofabrik.de/asia/china/hong-kong.html), fetched 2026-12-26 (HK user date); source PBF SHA256: `{digest}`.\n\nThe included `data/hk-roads.geojson` derived database is made available under ODbL 1.0, separately from the app code. It contains selected highway geometries and source way IDs, grouped into road tiers and rounded to five decimal places. No names, routing graph, turn restrictions, lane data, land, water, traffic or complete map are included. It is an offline rendering test dataset, NOT suitable for navigation. The generate script is included for reproducibility. The synthetic demo fixtures are independent invented data, not OSM derived.\n""")
print('Road features:',len(w.features),'size:',(out/'hk-roads.geojson').stat().st_size,'PBF SHA256:',digest)
