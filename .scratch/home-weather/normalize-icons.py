from pathlib import Path
import re, json, math, io, base64, xml.etree.ElementTree as ET
from PIL import Image
from playwright.sync_api import sync_playwright
ROOT = Path('/Users/lucle/code/01-personal/coon')
OUT = ROOT / '.scratch/home-weather'
A = '{http://schemas.android.com/apk/res/android}'

def vector_svg(text):
    root = ET.fromstring(text)
    def convert(e):
        a = {k.removeprefix(A): v for k,v in e.attrib.items()}
        if e.tag == 'group':
            tr = f"translate({a.get('translateX',0)} {a.get('translateY',0)}) rotate({a.get('rotation',0)}) scale({a.get('scaleX',1)} {a.get('scaleY',1)})"
            return '<g transform="'+tr+'">'+''.join(convert(c) for c in e)+'</g>'
        if e.tag == 'path':
            attrs = {'d':a['pathData'], 'fill':'none'}
            for src,dst in [('fillColor','fill'),('strokeColor','stroke'),('strokeWidth','stroke-width'),('strokeLineCap','stroke-linecap'),('strokeLineJoin','stroke-linejoin')]:
                if src in a:
                    v=a[src]
                    if src.endswith('Color') and len(v)==9: v='#'+v[3:]
                    attrs[dst]=v
            return '<path '+' '.join(f'{k}="{v}"' for k,v in attrs.items())+'/>'
        raise AssertionError(e.tag)
    return '<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64" viewBox="0 0 64 64">'+''.join(convert(c) for c in root)+'</svg>'

def bounds(page, svg):
    svg = re.sub(r'<\?xml[^>]*>', '', svg)
    svg = re.sub(r'filter="[^"]*"', '', svg)
    svg = re.sub(r'viewbox="[^"]*"', 'viewBox="0 0 64 64"', svg)
    page.set_content(svg)
    bbox = page.eval_on_selector('svg','e=>{let b=e.getBBox();return [b.x,b.y,b.width,b.height]}')
    data = page.eval_on_selector('svg', '''async e=>{
      e.setAttribute('viewBox','0 0 64 64');e.setAttribute('width',2048);e.setAttribute('height',2048);
      let blob=new Blob([new XMLSerializer().serializeToString(e)],{type:'image/svg+xml'});
      let im=new Image();im.src=URL.createObjectURL(blob);await im.decode();
      let c=document.createElement('canvas');c.width=c.height=2048;c.getContext('2d').drawImage(im,0,0);return c.toDataURL();
    }''')
    alpha=Image.open(io.BytesIO(base64.b64decode(data.split(',')[1]))).getchannel('A')
    b=alpha.getbbox()
    assert b and min(b)>0 and max(b)<2048
    return [b[0]/32,b[1]/32,b[2]/32,b[3]/32],bbox

def fmt(n): return f'{n:.4f}'.rstrip('0').rstrip('.')

with sync_playwright() as pw:
    browser=pw.chromium.launch(headless=True, executable_path='/Applications/Chromium.app/Contents/MacOS/Chromium')
    page=browser.new_page(viewport={'width':1200,'height':1100})
    result=[]
    svgs=sorted((ROOT/'prototype/src/assets/weather-icons').glob('*.svg'))
    assert len(svgs)==18
    for path in svgs:
        text=path.read_text()
        vp=ROOT/'src/main/res/drawable'/('ic_wx_'+path.stem.replace('-','_')+'.xml')
        vtext=vp.read_text()
        b,g=bounds(page,text)
        vb,vg=bounds(page,vector_svg(vtext))
        assert max(abs(x-y) for x,y in zip(b,vb)) <= .065, (path,b,vb)
        crop=[min(b[0],vb[0])-1.5,min(b[1],vb[1])-1.5,max(b[2],vb[2])+1.5,max(b[3],vb[3])+1.5]
        x,y,right,bottom=crop; w,h=right-x,bottom-y
        text=re.sub(r'viewbox="[^"]*"',f'viewBox="{fmt(x)} {fmt(y)} {fmt(w)} {fmt(h)}"',text)
        vtext=vtext.replace('android:viewportWidth="64"',f'android:viewportWidth="{fmt(w)}"').replace('android:viewportHeight="64"',f'android:viewportHeight="{fmt(h)}"')
        vtext=vtext.replace('android:width="64dp"',f'android:width="{fmt(64*w/max(w,h))}dp"').replace('android:height="64dp"',f'android:height="{fmt(64*h/max(w,h))}dp"')
        i=vtext.index('>')+1
        wrapper=f'\n    <group android:translateX="{fmt(-x)}" android:translateY="{fmt(-y)}">'
        vtext=vtext[:i]+wrapper+vtext[i:]
        vtext=vtext.replace('</vector>','    </group>\n</vector>')
        path.write_text(text);vp.write_text(vtext)
        result.append({'icon':path.stem,'svg':str(path),'vector':str(vp),'paintedBounds':b,'getBBox':g,'crop':[x,y,w,h]})
    (OUT/'icon-crop-bounds.json').write_text(json.dumps(result,indent=2)+'\n')
    browser.close()
print(json.dumps(result,indent=2))
