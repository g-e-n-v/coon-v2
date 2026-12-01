from pathlib import Path
import re, json, io, base64, xml.etree.ElementTree as ET
from PIL import Image
from playwright.sync_api import sync_playwright
ROOT=Path('/Users/lucle/code/01-personal/coon')
OUT=ROOT/'.scratch/home-weather'
namespace={}
exec((OUT/'normalize-icons.py').read_text().split('with sync_playwright() as pw:')[0],namespace)
vector_svg=namespace['vector_svg']
A=namespace['A']
rows=json.loads((OUT/'icon-crop-bounds.json').read_text())
report=[]
cards=[]
with sync_playwright() as pw:
    browser=pw.chromium.launch(headless=True,executable_path='/Applications/Chromium.app/Contents/MacOS/Chromium')
    page=browser.new_page(viewport={'width':1440,'height':1100},device_scale_factor=2)
    for row in rows:
        svg=Path(row['svg']).read_text(); vector=Path(row['vector']).read_text()
        root=ET.fromstring(svg); vr=ET.fromstring(vector)
        assert 'viewbox' not in root.attrib
        x,y,w,h=map(float,root.attrib['viewBox'].split())
        assert [x,y,w,h]==row['crop']
        assert float(vr.attrib[A+'viewportWidth'])==w and float(vr.attrib[A+'viewportHeight'])==h
        assert abs(float(vr.attrib[A+'width'][:-2])/float(vr.attrib[A+'height'][:-2])-w/h)<.00001
        assert float(vr[0].attrib[A+'translateX'])==-x and float(vr[0].attrib[A+'translateY'])==-y
        for kind,source in [('svg',svg),('vector',vector_svg(vector))]:
            source=re.sub(r'<\?xml[^>]*>','',source)
            source=re.sub(r'filter="[^"]*"','',source)
            page.set_content(source)
            view=f'{x} {y} {w} {h}' if kind=='svg' else f'0 0 {w} {h}'
            data=page.eval_on_selector('svg','''async (e,v)=>{e.setAttribute('viewBox',v);e.setAttribute('width',2048);e.setAttribute('height',2048);e.setAttribute('preserveAspectRatio','none');let im=new Image();im.src=URL.createObjectURL(new Blob([new XMLSerializer().serializeToString(e)],{type:'image/svg+xml'}));await im.decode();let c=document.createElement('canvas');c.width=c.height=2048;c.getContext('2d').drawImage(im,0,0);return c.toDataURL()}''',view)
            b=Image.open(io.BytesIO(base64.b64decode(data.split(',')[1]))).getchannel('A').getbbox()
            margins=[b[0]*w/2048,b[1]*h/2048,(2048-b[2])*w/2048,(2048-b[3])*h/2048]
            assert all(1.4<m<1.6 for m in margins),(row['icon'],kind,margins)
            report.append({'icon':row['icon'],'kind':kind,'margins':margins,'pass':True})
        def image(source,size):
            url='data:image/svg+xml;base64,'+base64.b64encode(source.encode()).decode()
            return f'<img width="{size}" height="{size}" src="{url}">'
        converted=vector_svg(vector).replace('viewBox="0 0 64 64"',f'viewBox="0 0 {w} {h}"')
        cards.append('<article><b>'+row['icon']+'</b><div class="day">'+image(svg,48)+image(svg,32)+image(converted,48)+image(converted,32)+'</div><div class="night">'+image(svg,48)+image(svg,32)+image(converted,48)+image(converted,32)+'</div><small>SVG 48 / 32 · vector 48 / 32</small></article>')
    html='<!doctype html><style>body{margin:24px;background:#e6edf6;font:16px system-ui;color:#182839}h1{font-size:24px}main{display:grid;grid-template-columns:repeat(6,1fr);gap:12px}article{background:white;padding:12px;border-radius:10px}b{display:block;margin-bottom:10px}.day,.night{height:62px;display:flex;align-items:center;justify-content:space-around}.day{background:#dce6f1}.night{background:#102238}small{font-size:11px;display:block;margin-top:10px}</style><h1>Weather icons — tight source bounds — Home 48 / status 32</h1><p>18 icons · source geometry unchanged · 1.5-unit margin including strokes · filter shadows excluded from crop measurement</p><main>'+''.join(cards)+'</main>'
    (OUT/'icon-contact-sheet.html').write_text(html)
    page.set_content(html);page.screenshot(path=str(OUT/'icon-contact-sheet.png'),full_page=True)
    browser.close()
(OUT/'icon-bounds-regression.json').write_text(json.dumps(report,indent=2)+'\n')
print('PASS: 36 SVG/vector bounds, all four painted margins 1.4–1.6 source units; matching crop, translation and intrinsic vector aspect ratio.')
