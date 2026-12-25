# Hong Kong road-layer data

© OpenStreetMap contributors, Open Database License (ODbL) 1.0. [Copyright and license](https://www.openstreetmap.org/copyright); [ODbL text](https://opendatacommons.org/licenses/odbl/1-0/).

Source: [Geofabrik Hong Kong extract](https://download.geofabrik.de/asia/china/hong-kong.html), fetched 2026-12-26 (HK user date); source PBF SHA256: `094c4eacd379b29c76af84ff8bc58f3bc3f2d683dc80161604b98e4a8b2ec1bb`.

The included `data/hk-roads.geojson.gz` derived database is made available under ODbL 1.0, separately from the app code. It contains selected highway geometries and source way IDs, grouped into road tiers and rounded to five decimal places. No names, routing graph, turn restrictions, lane data, land, water, traffic or complete map are included. It is an offline rendering test dataset, NOT suitable for navigation. The packed hk-roads.bin is the same derived database in a compact drawing format under ODbL. The generate script is included for reproducibility. The synthetic demo fixtures are independent invented data, not OSM derived.

## Auto atlas v0.0.5
The separate atlas.bin derived database (© OpenStreetMap contributors, ODbL 1.0) uses the same Geofabrik extract hash above. The release includes the generated database, including names, selected scenery, road nodes, directed ways and partial restrictions. See tools/atlas.py to regenerate it. The limitations above concerning missing names and routing refer to hk-roads.bin alone.
