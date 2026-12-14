#!/usr/bin/env python3
"""index.html 을 사람·AI가 읽기 쉬운 여러 파일로 쪼갠다 (읽기용 사본 — 앱 빌드에는 쓰지 않음).
사용: python3 tools/split-src.py [출력폴더]"""
import re,sys,os,shutil
out=sys.argv[1] if len(sys.argv)>1 else 'readable'
s=open('index.html',encoding='utf8').read()
shutil.rmtree(out,ignore_errors=True);os.makedirs(out+'/js');os.makedirs(out+'/css')
CH=110000  # 파일 하나 최대 글자 수(대략)
def w(p,t):open(os.path.join(out,p),'w',encoding='utf8').write(t)
head=lambda t,n=7:[l.strip()[:110] for l in t.split('\n') if re.match(r'\s*/\*+\s*\S',l)][:n]
toc=[]
# 본문 HTML (스크립트·스타일·주석 뺌)
b=s[s.find('<body'):]
b=re.sub(r'<script[^>]*>.*?</script>','<!-- script -->',b,flags=re.S);b=re.sub(r'<style[^>]*>.*?</style>','',b,flags=re.S)
b=re.sub(r'<!--(?! script).*?-->','',b,flags=re.S);b=re.sub(r'data:[a-z/+.-]+;base64,[A-Za-z0-9+/=]{200,}','data:…',b)
w('20_body.html',b);toc.append(('20_body.html','화면 뼈대(HTML)',len(b),[]))
# 스타일
n=0
for m in re.finditer(r'<style([^>]*)>(.*?)</style>',s,re.S):
    css=m.group(2)
    if 'base64' in css[:300]:continue          # 글꼴 데이터는 제외
    n+=1;i=m.group(1).strip()
    for k in range(0,len(css),CH*2):
        # 줄 경계에서 자르기
        e=min(len(css),k+CH*2)
        if e<len(css):e=css.rfind('}',k,e)+1
        part=css[k:e]
        if not part.strip():continue
    # 단순화: 줄 단위로 묶기
    lines=css.split('\n');cur=[];sz=0;pi=1
    def flush():
        global cur,sz,pi
        if cur:
            name=f'css/{n:02d}_{(re.sub(chr(34),"",i).replace("id=","") or "main")}_{pi}.css';w(name,'\n'.join(cur));toc.append((name,'스타일',sz,head('\n'.join(cur),4)));pi+=1
        cur=[];sz=0
    for l in lines:
        if sz+len(l)>CH and cur:flush()
        cur.append(l);sz+=len(l)+1
    flush()
# 스크립트
main=None;pat=[]
for m in re.finditer(r'<script([^>]*)>(.*?)</script>',s,re.S):
    a,j=m.group(1).strip(),m.group(2)
    if 'src=' in a or not j.strip():continue
    if len(j)>1.5e6:main=j
    else:
        mid=re.search(r'id="([^"]+)"',a);pat.append(((mid.group(1) if mid else 'inline'),j))
lines=main.split('\n');cur=[];sz=0;pi=1;start=1
def fm():
    global cur,sz,pi,start
    if cur:
        name=f'js/main_{pi:02d}.js';t='\n'.join(cur);w(name,t);toc.append((name,f'앱 본체 코드 {pi}부 (원본 {start}~{start+len(cur)-1}줄)',len(t),head(t)));pi+=1;start+=len(cur)
    cur=[];sz=0
for l in lines:
    if sz+len(l)>CH and cur and not l.startswith(' '):fm()
    cur.append(l);sz+=len(l)+1
fm()
for k,(i,j) in enumerate(pat,1):
    name=f'js/patch_{k:02d}_{i}.js';w(name,j);toc.append((name,'덧붙임 기능 블록',len(j),head(j,3)))
# 목차
T=['# 파일 목차\n']
for p,d,n,h in sorted(toc):
    T.append(f'- `{p}` — {d} ({n//1000}KB)')
    for x in h:T.append(f'    - {x}')
open(os.path.join(out,'01_INDEX.md'),'w',encoding='utf8').write('\n'.join(T)+'\n')
print(len(toc),'files',sum(t[2] for t in toc)//1000,'KB')
