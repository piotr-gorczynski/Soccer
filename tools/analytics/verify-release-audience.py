"""Check freshly generated merged manifests; run after process*MainManifest tasks.

No credentials or API access. Both markets, all three environments are required.
"""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
ANDROID = '{http://schemas.android.com/apk/res/android}'
PREFIX = 'com.google.android.play.largest_release_audience.'

for environment in ('dev', 'test', 'prod'):
    for market in ('Global', 'Bangladesh'):
        variant = f'_{environment}{market}Release'
        path = (ROOT / 'mobile/app/build/intermediates/merged_manifest' / variant
                / f'process{variant}MainManifest/AndroidManifest.xml')
        root = ET.parse(path).getroot()
        restrictions = [(node.get(ANDROID + 'name'), node.get(ANDROID + 'value'))
                        for node in root.findall('application/meta-data')
                        if node.get(ANDROID + 'name', '').startswith(PREFIX)]
        expected = [] if environment == 'prod' else [(PREFIX + 'INTERNAL_TESTING', '')]
        if restrictions != expected:
            raise SystemExit(f'{variant}: incorrect release audience restriction')
        print(f'{variant}: PASS ({"unrestricted" if environment == "prod" else "INTERNAL_TESTING"})')
