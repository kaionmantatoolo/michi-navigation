import re,sys,pathlib
s=pathlib.Path(sys.argv[1]).read_text()
p=set(re.findall(r"uses-permission(?:-sdk-\d+)?:\s*name='([^']+)'",s))
required={"android.permission.ACCESS_FINE_LOCATION","android.permission.ACCESS_COARSE_LOCATION"}
allowed=required
# AndroidX can add its own signature-protected permission in a merged manifest.
assert required <= p, p
assert p <= allowed, f"Unexpected permissions: {p-allowed}"
assert "android.permission.INTERNET" not in p
print("APK permission allowlist PASS", sorted(p))
