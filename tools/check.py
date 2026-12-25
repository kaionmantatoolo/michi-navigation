import pathlib, json, struct, xml.etree.ElementTree as ET
root=pathlib.Path(__file__).resolve().parents[1]
ns="{http://schemas.android.com/apk/res/android}"
manifest=ET.parse(root/'app/src/main/AndroidManifest.xml').getroot()
perms={p.attrib[ns+'name'] for p in manifest.findall('uses-permission')}
assert perms == {'android.permission.ACCESS_FINE_LOCATION','android.permission.ACCESS_COARSE_LOCATION'}, perms
assert not manifest.findall('.//service') and not manifest.findall('.//provider') and not manifest.findall('.//receiver')
for p in (root/'app/src/main/assets').glob('*.bin'):
    data=p.read_bytes(); assert data[:4]==b'MCH1'
    count=struct.unpack_from('>I',data,4)[0]; pos=8
    assert 0<count<100000
    for _ in range(count):
        tier,n=struct.unpack_from('>BI',data,pos);pos+=5
        assert tier in range(8) and 0<n<=20000
        for x,y in struct.iter_unpack('>ff',data[pos:pos+8*n]):
            assert 113.0<x<115.0 and 21.5<y<23.0
        pos+=8*n
    assert pos==len(data)
    print(p.name,count,'features: PASS')
for p in (root/'app/src/main/java').rglob('*.kt'):
    code=p.read_text()
    for token in ('Runtime.getRuntime','ProcessBuilder','CarPropertyManager','android.car.Car','Presentation(', 'SYSTEM_ALERT_WINDOW','transact('):
        assert token not in code,(p,token)
    assert 'package io.github.kaionmantatoolo.michi' in code
code=(root/'app/src/main/java/io/github/kaionmantatoolo/michi/MainActivity.kt').read_text()
assert 'removeUpdates(listener)' in code and 'onPause()' in code and '非真實道路' in code
assert '© OpenStreetMap contributors' in code
print('Manifest and source invariants: PASS (not runtime verification)')
