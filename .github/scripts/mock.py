"""Faux TMDB pour les essais : listes qui se recoupent, affiches manquantes, pannes, catalogues courts, titres refusés en Kids."""
import json,random,zlib,struct,sys,time,os,threading
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
from urllib.parse import urlparse,parse_qsl
T=json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'titres.json')))
try:
    from PIL import Image,ImageDraw,ImageFont
except ImportError: Image=None
fails={}; lock=threading.Lock(); log=open('/tmp/w/mock.log','w')
def obj(i,kind,kids):
    pool=T['kids'] if kids else T['std']; n=pool[i%len(pool)]; k=i%len(pool)
    if kids and k%3==0: n='REFUSE '+n
    o=dict(id=i,overview='Résumé de test.',vote_average=5+(i%45)/10,vote_count=900,genre_ids=[16,10751] if kids else [18],poster_path=None if i%9==4 else f'/p{i}.jpg',backdrop_path=f'/b{i}.jpg',media_type=kind)
    if i%9==4: o['poster_path']=None; n='SANSAFFICHE '+n
    d=f'{2000+i%26}-05-01'
    o.update(dict(title=n,release_date=d) if kind=='movie' else dict(name=n,first_air_date=d)); return o
def lst(q,kind):
    kids=q.get('certification')=='G' or '10762' in q.get('with_genres','') or q.get('with_networks')=='281|35' or (q.get('with_original_language')=='fr' and '10751' in q.get('with_genres',''))
    pool=T['kids'] if kids else T['std']; page=int(q.get('page','1')); key={k:v for k,v in q.items() if k not in('page','api_key','language')}
    rnd=random.Random(zlib.crc32(json.dumps(key,sort_keys=True).encode())); base=(5000 if kids else 1000)//len(pool)*len(pool)
    ids=list(range(len(pool))); ids.sort(key=lambda i:i*0.5+rnd.random()*70)   # les titres connus reviennent partout
    if q.get('with_keywords')=='10051': ids=ids[-3:]
    if '10402' in q.get('with_genres',''): ids=[]
    return [obj(base+i,kind,kids) for i in ids[(page-1)*20:page*20]]
def img(path):
    i=int(''.join(c for c in path.rsplit('/',1)[1] if c.isdigit()) or 0); b='/b' in path; w,h=(480,270) if b else (240,360); rnd=random.Random(i); c=tuple(rnd.randint(30,170) for _ in 'rgb')
    if Image:
        import io
        im=Image.new('RGB',(w,h),c); d=ImageDraw.Draw(im); d.rectangle((0,h*2//3,w,h),fill=tuple(x//2 for x in c)); kids=i>=4000; pool=T['kids'] if kids else T['std']
        try: f=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',22)
        except OSError: f=None
        n=pool[i%len(pool)]; y=h*2//3+8; line=''
        for word in n.split()+['']:
            if not word or len(line)+len(word)>15: d.text((10,y),line,fill='white',font=f); y+=26; line=''
            line=(line+' '+word).strip()
        o=io.BytesIO(); im.save(o,'PNG'); return o.getvalue()
    ch=lambda t,x:struct.pack('>I',len(x))+t+x+struct.pack('>I',zlib.crc32(t+x)); raw=(b'\0'+bytes(c)*w)*h
    return b'\x89PNG\r\n\x1a\n'+ch(b'IHDR',struct.pack('>IIBBBBB',w,h,8,2,0,0,0))+ch(b'IDAT',zlib.compress(raw))+ch(b'IEND',b'')
def sp(i,kind,name,orig=None,lang='en',ov='Résumé.',g=(18,),y=2024,votes=5000,adult=False):
    o=dict(id=i,overview=ov,vote_average=8,vote_count=votes,popularity=50,genre_ids=list(g),original_language=lang,poster_path=f'/p{i}.jpg',backdrop_path=f'/b{i}.jpg',media_type=kind,adult=adult); d=f'{y}-05-01'
    o.update(dict(title=name,original_title=orig or name,release_date=d) if kind=='movie' else dict(name=name,original_name=orig or name,first_air_date=d)); return o
M=[sp(7001,'movie','Le Pôle express','The Polar Express'),sp(7002,'movie','La Fête','X',ov='Un film de Noël en famille',g=(10751,)),sp(7003,'movie','Bentornati al Sud',lang='it',ov='',votes=3),sp(7004,'movie','Werwulf : la bête maudite','Werwulf'),
 sp(7005,'movie','Spider-Man','Spider-Man'),sp(7006,'movie','Le Parrain','The Godfather',y=1972)]+[sp(7010+i,'movie',n,y=2001+i) for i,n in enumerate(["Harry Potter à l'école des sorciers","Harry Potter et la Chambre des secrets","Harry Potter et le Prisonnier d'Azkaban","Harry Potter et la Coupe de feu"])]
V=[sp(7101,'tv','Nukitashi the Animation','ぬきたし',lang='ja',g=(16,),ov='Une aventure érotique'),sp(7102,'tv','Harry Potter',y=2026),sp(7103,'tv','New York, unité spéciale','Law & Order: SVU',y=1999),sp(7104,'tv','Joyeux Noël Charlie Brown','A Charlie Brown Christmas',g=(16,10751)),sp(7105,'tv','La casa de papel',lang='es',votes=9000,y=2017),sp(7106,'tv','ドラマ',lang='ja')]
SP={o['id']:o for o in M+V}
ADDON=dict(id='fs',name='French Stream',version='1.2.0',description='Films et séries en français, avec une description un peu longue pour voir.',types=['movie','series'],resources=['catalog','stream'],catalogs=[dict(type=t,id=f'{t}{i}',name=n) for t in('movie','series') for i,n in enumerate(['Derniers ajouts','Polars','Action','Comédie','Drame'])])
def metas(c):
    if c.startswith('series'): L=[('fs:n','Nukitashi the Animation')]+[(f'fs:s{i}',f'New York Unité Spéciale - Saison {i}') for i in(1,2,3)]+[('fs:hp','Harry Potter')]
    else: L=[('tt0145487','Le Parrain'),('fs:w','Werwulf'),('fs:b','Bentornati al Sud'),('fs:p','Le Pôle express')]
    return [dict(id=i,type=c[:-1],name=n,poster=f'https://image.tmdb.org/t/p/w342/p{k+50}.jpg') for k,(i,n) in enumerate(L+[(f'fs:{c}{j}',f'{"ABCDEFGH"[j]*4} {c}') for j in range(8)])]
class H(BaseHTTPRequestHandler):
    def log_message(self,*a): pass
    def out(self,c,b,t='application/json'):
        self.send_response(c); self.send_header('Content-Type',t); self.send_header('Access-Control-Allow-Origin','*'); self.send_header('Access-Control-Allow-Headers','*'); self.send_header('Content-Length',str(len(b))); self.end_headers(); self.wfile.write(b)
    def do_OPTIONS(self): self.out(200,b'')
    def do_GET(self):
        u=urlparse(self.path); p=u.path; q=dict(parse_qsl(u.query)); log.write(self.path+'\n'); log.flush()
        if '/t/p/' in p: return self.out(200,img(p),'image/png')
        if p=='/catalogs.json': return self.out(200,open(os.environ['CATS'],'rb').read())
        p=p.replace('/3/','/',1); s=p.strip('/').split('/'); kind='tv' if 'tv' in s else 'movie'
        if s[0]=='addon':
            if s[1]=='manifest.json': return self.out(200,json.dumps(ADDON).encode())
            return self.out(200,json.dumps(dict(metas=metas(s[3].replace('.json','')) if s[1]=='catalog' else [])).encode())
        if s[0]=='find': return self.out(200,json.dumps(dict(movie_results=[SP[7005]],tv_results=[])).encode())
        if s[0]=='search':
            import re, unicodedata
            w=lambda t:re.sub(r'\W','',unicodedata.normalize('NFD',(t or '').lower()).encode('ascii','ignore').decode()); a=w(q.get('query',''))
            if a=='zpanne': return self.out(500,b'{}')
            if a.startswith('harr'): time.sleep(.3 if s[1]=='movie' else .9)
            if s[1]=='person': r=[dict(id=1,name=n,profile_path=f'/p{900+k}.jpg',popularity=9,known_for=[dict(title='Harry Potter')]) for k,n in enumerate(['Harry Melling','Harrison Ford','Woody Harrelson','Daniel Radcliffe','Emma Watson']) if a in w(n)]
            elif s[1]=='collection': r=[dict(id=1241+k,name=n,poster_path=f'/p{800+k}.jpg',backdrop_path=f'/b{800+k}.jpg') for k,n in enumerate(['Harry Potter - Saga','Le Parrain - Saga','Toy Story - Saga']) if a in w(n)]
            else:
                P=[obj(4000+i,kind,True) for i in range(len(T['kids']))]
                r=[o for o in (M if kind=='movie' else V)+P if a and (a in w(o.get('title') or o.get('name')) or a in w(o.get('original_title') or o.get('original_name')))]
            return self.out(200,json.dumps(dict(results=r[:20])).encode())
        if len(s)==2 and s[1].isdigit() and int(s[1]) in SP: return self.out(200,json.dumps(SP[int(s[1])]).encode())
        kw=q.get('with_keywords')
        if kw=='12565': return self.out(500,b'{}')                       # toujours en panne
        if kw=='4379':
            with lock: fails['t']=fails.get('t',0)+1; n=fails['t']
            if n<=3: return self.out(500,b'{}')                         # en panne au premier essai, puis répond
        if q.get('sort_by')=='revenue.desc': time.sleep(1.5)             # lent
        if s[0]=='discover': r=(M if kind=='movie' else V)[:]+lst(q,kind) if q.get('page','1')=='1' else lst(q,kind)
        elif s[0]=='trending': r=[obj(1000//len(T['std'])*len(T['std'])+i,'movie' if s[1]=='all' else s[1],False) for i in range(20)]; r=(V[:2] if s[1]!='movie' else M[:3]+M[6:8])+r
        elif s[0] in('movie','tv') and len(s)==2 and s[1].isdigit():
            i=int(s[1]); kids=i>=4000; o=obj(i,kind,kids); o['genres']=[dict(id=g,name='x') for g in o.pop('genre_ids')]; ok=not kids or not (o.get('title') or o.get('name')).replace('SANSAFFICHE ','').startswith('REFUSE')
            o['release_dates']={'results':[{'iso_3166_1':'US','release_dates':[{'certification':'G' if ok else 'PG-13'}]}]}; o['content_ratings']={'results':[{'iso_3166_1':'US','rating':'TV-Y' if ok else 'TV-14'}]}
            return self.out(200,json.dumps(o).encode())
        elif s[0]=='configuration': return self.out(200,b'{"images":{}}')
        elif s[0] in('movie','tv') and len(s)==2: r=lst({**q,'x':s[1]},kind)
        else: r=[]
        self.out(200,json.dumps(dict(page=1,results=r,total_results=len(r),total_pages=9)).encode())
if __name__=='__main__': ThreadingHTTPServer(('0.0.0.0',int(sys.argv[1])),H).serve_forever()
