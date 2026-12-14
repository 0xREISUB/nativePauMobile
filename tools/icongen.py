# Uygulama, tek renk ve bildirim ikonlarını üretir. Kullanım: python3 tools/icongen.py <önizleme_klasörü> (app/src/main içinden)
import sys
S=sys.argv[1]
def cup(cx,y,rx=13.5,depth=8.6,rimry=3.7,k=1.0,ox=0.0,oy=0.0,mono=False):
    T=lambda x,yy:f"{(x*k+ox):.2f},{(yy*k+oy):.2f}"
    R=lambda v:f"{v*k:.2f}"
    x0=cx-rx; x1=cx+rx
    # Çanak: üstte havuz kenarı (elipsin üst yarısı), altta yuvarlak gövde. Saat yönünde.
    body=(f"M{T(x0,y)} A{R(rx)},{R(rimry)} 0 0 1 {T(x1,y)} "
          f"A{R(rx)},{R(depth)} 0 0 1 {T(x0,y)} Z")
    prx=rx-2.2; pry=rimry-1.3; py=y+0.4
    sw=0 if mono else 1
    pool=(f"M{T(cx-prx,py)} A{R(prx)},{R(pry)} 0 1 {sw} {T(cx+prx,py)} "
          f"A{R(prx)},{R(pry)} 0 1 {sw} {T(cx-prx,py)} Z")
    return body,pool
W=21.0
rows=[(39.5,[54]),(51.5,[54-W/2,54+W/2]),(63.5,[54-W,54,54+W])]
def vec(size,vp,body):
    return ('<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="{size}dp" android:height="{size}dp"\n    android:viewportWidth="{vp}" android:viewportHeight="{vp}">\n'+body+'</vector>\n')
fg=mono=svg=""
order=[(y,cx) for y,cxs in rows for cx in cxs]  # üstten alta: öndeki çanak arkadakini örter
for y,cx in order:
    b,p=cup(cx,y); sb,_=cup(cx+1.0,y+1.6)
    fg+=f'    <path android:fillColor="#063F46" android:fillAlpha="0.30" android:pathData="{sb}" />\n'
    fg+=f'    <path android:fillColor="#F4FAFA" android:pathData="{b}" />\n'
    fg+=f'    <path android:fillColor="#6FD3DC" android:pathData="{p}" />\n'
    svg+=f'<path fill="#063F46" fill-opacity=".30" d="{sb}"/><path fill="#F4FAFA" d="{b}"/><path fill="#6FD3DC" d="{p}"/>'
    mb,mp=cup(cx,y,mono=True); mono+=f'    <path android:fillColor="#FFFFFF" android:pathData="{mb} {mp}" />\n'
G='    <group android:pivotX="54" android:pivotY="54" android:scaleX="0.86" android:scaleY="0.86">\n'; open('res/drawable/ic_launcher_foreground.xml','w').write(vec(108,108,G+fg+'    </group>\n'))
open('res/drawable/ic_launcher_monochrome.xml','w').write(vec(108,108,G+mono+'    </group>\n'))
# 24'lük: x 22.5..85.5, y 32.9..74 -> 1.5..22.5
k=21.5/69; ox=12-54*k; oy=12-(35.8+72.1)/2*k
small=[" ".join(cup(cx,y,mono=True,k=k,ox=ox,oy=oy)) for y,cx in order]
open('res/drawable/ic_notification.xml','w').write(vec(24,24,"".join(f'    <path android:fillColor="#FFFFFF" android:pathData="{p}" />\n' for p in small)))
open(S+'/terrace24.txt','w').write(" ".join(small))
bg='<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#34B9C4"/><stop offset=".5" stop-color="#138A95"/><stop offset="1" stop-color="#0A5F69"/></linearGradient></defs>'
for name,clip in [("c",'<circle cx="54" cy="54" r="40"/>'),("s",'<rect x="6" y="6" width="96" height="96" rx="26"/>')]:
    open(f'{S}/icon_{name}.svg','w').write(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108">{bg}<clipPath id="k">{clip}</clipPath><g clip-path="url(#k)"><rect width="108" height="108" fill="url(#g)"/><g transform="translate(54 54) scale(.86) translate(-54 -54)">{svg}</g></g></svg>')
open(f'{S}/notif.svg','w').write('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><rect width="24" height="24" fill="#0B6E78"/>'+"".join(f'<path fill="#fff" d="{p}"/>' for p in small)+'</svg>')
