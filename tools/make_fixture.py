"""Generate LOCAL synthetic geometry, deliberately not a real road network."""
import json, pathlib
OUT=pathlib.Path(__file__).resolve().parents[1]/'data'
OUT.mkdir(exist_ok=True,parents=True)
def f(geom, coords, **props):
    return {"type":"Feature","properties":props,"geometry":{"type":geom,"coordinates":coords}}
def point(x,y): return [114.15+x*.001,22.30+y*.001]
def line(ps,**props): return f("LineString",[point(*p) for p in ps],**props)
def poly(ps,**props): return f("Polygon",[[point(*p) for p in ps]],**props)
features=[
 poly([(-28,-20),(28,-20),(28,20),(-28,20),(-28,-20)],kind="land"),
 poly([(-28,3),(-12,5),(-4,2),(8,6),(28,5),(28,20),(-28,20),(-28,3)],kind="water"),
 poly([(-24,-15),(-14,-15),(-10,-7),(-18,-3),(-24,-15)],kind="park"),
 poly([(10,-17),(25,-15),(24,-5),(12,-8),(10,-17)],kind="park"),
]
for i in range(-24,25,4):
    features.append(line([(i,-18),(i+2,-8),(i-1,2)],kind="minor"))
for i in range(-16,3,4):
    features.append(line([(-27,i),(-10,i+1),(2,i),(12,i-1),(27,i)],kind="minor"))
features += [line([(-27,-10),(-15,-8),(-6,-4),(3,-3),(10,0),(26,2)],kind="major"),
 line([(-24,0),(-15,-8),(-10,-18)],kind="major"),
 line([(3,-19),(3,-3),(8,5),(8,18)],kind="major"),
 line([(-15,-8),(-6,-4),(3,-3),(8,5),(8,17)],kind="route"),
 f("Point",point(-8,-5),kind="marker")]
for mode,colors in {
 "night":dict(bg="#142029",land="#25343D",water="#182A39",park="#29483E",minor="#54636C",major="#85949A",route="#63C8FF",marker="#FFFFFF"),
 "day":dict(bg="#E9F0F1",land="#F4F1E9",water="#B7DAEA",park="#D3E7D1",minor="#C5C6C1",major="#8E9AA0",route="#176BC4",marker="#FFFFFF")
}.items():
 layers=[{"id":"background","type":"background","paint":{"background-color":colors["bg"]}}]
 for k in ("land","water","park"):
    layers.append({"id":k,"type":"fill","source":"fixture","filter":["==","kind",k],"paint":{"fill-color":colors[k]}})
 for k,w in [("minor",2),("major",4),("route",6)]:
    layers.append({"id":k,"type":"line","source":"fixture","filter":["==","kind",k],"layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":colors[k],"line-width":w}})
 layers.append({"id":"marker","type":"circle","source":"fixture","filter":["==","kind","marker"],"paint":{"circle-radius":8,"circle-color":colors["marker"],"circle-stroke-color":colors["route"],"circle-stroke-width":4}})
 style={"version":8,"name":"Michi-Drive synthetic "+mode,"sources":{"fixture":{"type":"geojson","data":{"type":"FeatureCollection","features":features}}},"layers":layers}
 (OUT/f"{mode}.json").write_text(json.dumps(style,indent=2))
