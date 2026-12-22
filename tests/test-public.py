from collections import Counter
from html.parser import HTMLParser
from pathlib import Path
import json, re
root = Path(__file__).resolve().parents[1]
s = (root/'app/src/main/assets/index.html').read_text()
class IDs(HTMLParser):
    def __init__(self):
        super().__init__(); self.ids = []
    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        if 'id' in a: self.ids.append(a['id'])
p = IDs(); p.feed(s)
assert not [k for k,v in Counter(p.ids).items() if v > 1], 'IDs duplicados'
assert 'const DEFAULT_POINTS=[];' in s
data = json.loads(re.search(r'const BUILTIN_MAP=(.*);\nfunction fieldState',s)[1])
assert data['satellite'] is None
assert len(data['boundaries'][0]['data']['features']) >= 27
assert len(data['boundaries'][1]['data']['features']) >= 5500
assert 'height:clamp(360px,58vh,720px)' in s and 'height:clamp(420px,78vh,1100px)' in s
assert 'id="expandMap"' in s and 'id="fieldMapSlot"' in s
assert 'Ativar Esri online?' in s and 'Não é distribuída imagem específica' in (root/'FONTES_MAPAS.txt').read_text()
assert 'android:allowBackup="false"' in (root/'app/src/main/AndroidManifest.xml').read_text()
for f in root.rglob('*'):
    if f.is_file():
        assert f.suffix.lower() not in {'.apk','.aab','.pem','.jks','.p12','.mbtiles','.tif'}, f
print('OK: edição pública sem talhão ou imagem pessoal, mapa ampliado, consentimento Esri, sem chaves ou binários.')
