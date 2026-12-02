# Генератор иконки SSKey: кленовый лист (левая половина чёрная, правая — красно-оранжевая, золотой контур).
import os
LEAF = ("M-90,2030 l45,-863 a95,95 0 0,0 -111,-98 l-859,151 116,-320 a65,65 0 0,0 -20,-73 l-941,-762 212,-99 "
        "a65,65 0 0,0 34,-79 l-186,-572 542,115 a65,65 0 0,0 73,-38 l105,-247 423,454 a65,65 0 0,0 111,-57 "
        "l-204,-1052 327,189 a65,65 0 0,0 91,-27 l332,-652 332,652 a65,65 0 0,0 91,27 l327,-189 -204,1052 "
        "a65,65 0 0,0 111,57 l423,-454 105,247 a65,65 0 0,0 73,38 l542,-115 -186,572 a65,65 0 0,0 34,79 "
        "l212,99 -941,762 a65,65 0 0,0 -20,73 l116,320 -859,-151 a95,95 0 0,0 -111,98 l45,863 z")
VM = "M0,980 L0,-1700 M0,980 L-1560,-560 M0,980 L1560,-560 M0,980 L-1640,80 M0,980 L1640,80 M0,980 L-860,1130 M0,980 L860,1130"
VS = ("M0,-200 L-560,-1250 M0,-200 L560,-1250 M0,-700 L-380,-1300 M0,-700 L380,-1300 "
      "M-780,250 L-1150,-700 M780,250 L1150,-700 M-1050,370 L-1400,-500 M1050,370 L1400,-500 "
      "M-900,500 L-1300,850 M900,500 L1300,850 M-500,770 L-700,1150 M500,770 L700,1150")
LEFT = "M-2300,-2400 L0,-2400 L0,2400 L-2300,2400 Z"
RIGHT = "M0,-2400 L2300,-2400 L2300,2400 L0,2400 Z"

def grad(x1, y1, x2, y2, stops):
    s = "".join(f'<item android:offset="{o}" android:color="{c}"/>' for o, c in stops)
    return (f'<aapt:attr name="android:fillColor"><gradient android:type="linear" android:startX="{x1}" android:startY="{y1}" '
            f'android:endX="{x2}" android:endY="{y2}">{s}</gradient></aapt:attr>')

def sgrad(x1, y1, x2, y2, stops):
    return grad(x1, y1, x2, y2, stops).replace('android:fillColor', 'android:strokeColor')

DARK = [("0", "#FF55555A"), ("0.5", "#FF222225"), ("1", "#FF0B0B0C")]
WARM = [("0", "#FF9E1B2B"), ("0.45", "#FFE0402A"), ("1", "#FFF58A1F")]
GOLD = [("0", "#FFF3D08A"), ("1", "#FFC0802F")]

def body(color=True):
    if not color:
        return f'<path android:pathData="{LEAF}" android:fillColor="#FFFFFFFF"/>'
    return (
        f'<path android:pathData="{LEAF}" android:strokeColor="#47F5A54A" android:strokeWidth="150" android:strokeLineJoin="round"/>'
        f'<group><clip-path android:pathData="{LEFT}"/><path android:pathData="{LEAF}">{grad(-1800,-1600,0,1600,DARK)}</path></group>'
        f'<group><clip-path android:pathData="{RIGHT}"/><path android:pathData="{LEAF}">{grad(0,-1800,1800,900,WARM)}</path></group>'
        f'<group><clip-path android:pathData="{LEAF}"/>'
        f'<path android:pathData="{VS}" android:strokeColor="#73E9B565" android:strokeWidth="22" android:strokeLineCap="round"/>'
        f'<path android:pathData="{VM}" android:strokeColor="#CCE9B565" android:strokeWidth="40" android:strokeLineCap="round"/></group>'
        f'<path android:pathData="{LEAF}" android:strokeWidth="45" android:strokeLineJoin="round">{sgrad(-1800,-2000,1800,2000,GOLD)}</path>')

def vector(dp, vp, scale, tx, ty, color=True):
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"\n'
            f'    android:width="{dp}dp" android:height="{dp}dp" android:viewportWidth="{vp}" android:viewportHeight="{vp}">\n'
            f'<group android:scaleX="{scale}" android:scaleY="{scale}" android:translateX="{tx}" android:translateY="{ty}">'
            + body(color) + '</group>\n</vector>\n')

D = "app/src/main/res/drawable"
# значок на рабочем столе: 108x108, безопасная зона 66 — лист ~62
s = 0.0146
open(os.path.join(D, "ic_launcher_foreground.xml"), "w").write(vector(108, 108, s, 54, 54 - 15 * s))
open(os.path.join(D, "ic_launcher_monochrome.xml"), "w").write(vector(108, 108, s, 54, 54 - 15 * s, False))
# логотип внутри приложения
k = 48 / 4400
open(os.path.join(D, "logo_leaf.xml"), "w").write(vector(48, 48, round(k, 6), 24, 24 - 15 * k))
# контурная иконка листа (для строк в настройках)
ks = 20.5 / 4100
icon = ('<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">\n'
        f'<group android:scaleX="{ks:.6f}" android:scaleY="{ks:.6f}" android:translateX="12" android:translateY="{12 - 15 * ks:.4f}">'
        f'<path android:pathData="{LEAF}" android:strokeColor="#FFFFFFFF" android:strokeWidth="{1.6 / ks:.0f}" android:strokeLineJoin="round"/>'
        f'<path android:pathData="M0,1100 L0,-1500" android:strokeColor="#FFFFFFFF" android:strokeWidth="{1.4 / ks:.0f}" android:strokeLineCap="round"/>'
        '</group>\n</vector>\n')
open(os.path.join(D, "ic_leaf.xml"), "w").write(icon)
print("ok")
