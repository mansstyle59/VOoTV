import json,sys,os,random,importlib.util
sp=importlib.util.spec_from_file_location('m0',os.path.join(os.path.dirname(os.path.abspath(__file__)),'mock.py')); m0=importlib.util.module_from_spec(sp); sp.loader.exec_module(m0)
from http.server import ThreadingHTTPServer
from urllib.parse import urlparse,parse_qsl
# titre, genres, mots-clés, note, durée, année
R=[("Le Dîner de cons",[35],['dinner','friendship','idiot'],7.6,80,1998),("Intouchables",[18,35],['friendship','disability'],8.3,113,2011),("Bad Santa",[18,35,80],['santa claus','thief'],6.4,99,2003),
("La Cité de la peur",[35],['cannes','parody'],7.4,99,1994),("OSS 117 : Le Caire, nid d'espions",[28,35,12],['spy','parody'],7,99,2006),("Very Bad Trip",[35],['las vegas','bachelor party','friendship'],7.3,100,2009),
("Les Visiteurs",[35,14],['time travel','knight'],7,107,1993),("Astérix et Obélix : Mission Cléopâtre",[35,12,14],['egypt','gaul'],7.2,107,2002),("Scary Movie",[35,27],['parody'],6.4,88,2000),("Rasta Rockett",[35,10751],['bobsled','friendship'],7.1,98,1993),
("Conjuring : Les Dossiers Warren",[27,53],['exorcism','haunted house'],7.5,112,2013),("L'Exorciste",[27],['exorcism','possession'],7.7,122,1973),("Shining",[27,53],['hotel','isolation'],8.2,144,1980),("Hérédité",[27,9648],['family secrets','possession'],7.3,127,2018),("Insidious",[27],['haunted house','possession'],6.9,103,2010),
("Harry Potter à l'école des sorciers",[12,14],['wizard','magic','boarding school'],7.9,152,2001),("Le Seigneur des anneaux : La Communauté de l'anneau",[12,14,28],['elves','magic','wizard'],8.4,179,2001),("Toy Story",[16,10751,35,12],['toy','friendship'],8,81,1995),("Le Roi lion",[16,10751,18],['lion'],8.3,89,1994),("La Nuit des masques",[27,53],['slasher'],7.6,91,1978)]
B=9000; KW={}
def kid(n): return KW.setdefault(n,500+len(KW))
def mv(i):
    n,g,k,v,rt,y=R[i%len(R)]; s='' if i<len(R) else f' {i//len(R)+1}'
    return dict(id=B+i,title=n+s,original_title=n,original_language='en',overview=f"Un résumé en français pour {n}, avec assez de texte pour remplir plusieurs lignes sur la carte et vérifier la coupure du texte sur un petit écran de téléphone.",vote_average=v,vote_count=5000,popularity=50,genre_ids=g,poster_path=f'/p{B+i}.jpg',backdrop_path=f'/b{B+i}.jpg',release_date=f'{y}-05-01',adult=False)
ALL=[mv(i) for i in range(len(R)*4)]
TV=dict(id=9500,name='Harry Potter',original_name='Harry Potter',original_language='en',overview='Série.',vote_average=8,vote_count=900,genre_ids=[10765,18],poster_path='/p9500.jpg',backdrop_path='/b9500.jpg',first_air_date='2026-12-01',number_of_seasons=1)
TVS=[dict(TV,id=9501,name='Le Seigneur des anneaux : Les Anneaux de pouvoir',genre_ids=[10759,10765,18]),dict(TV,id=9502,name='The Witcher',genre_ids=[18,10759,10765]),dict(TV,id=9503,name='Stranger Things',genre_ids=[18,10765,9648]),dict(TV,id=9504,name='Star Trek',genre_ids=[10765,18]),{**mv(16),'media_type':'movie'}]
KTV={9500:['wizard','magic','boarding school','witch'],9501:['elves','magic','wizard'],9502:['magic','witch','monster'],9503:['small town','monster'],9504:['spacecraft','space']}
CR=dict(cast=[dict(id=1,name='Emma Thompson',character='Elinor',profile_path='/f1.jpg'),dict(id=2,name='Sans Photo',character='Marianne',profile_path=None),dict(id=3,name='Photo Cassée',character='Edward',profile_path='/broken.jpg'),dict(id=4,name='Recadrage Cassé',character='John',profile_path='/noface4.jpg')],crew=[dict(id=9,name='Georgia Oakley',job='Director',gender=1,profile_path=None)])
class H(m0.H):
    def do_GET(self):
        u=urlparse(self.path); p=u.path; q=dict(parse_qsl(u.query))
        if 'broken' in p or ('noface' in p and '_face' in p): return self.out(404,b'x')
        if '/t/p/' in p and p.rsplit('/',1)[1][0]=='p' and 9000<=int(''.join(c for c in p.rsplit('/',1)[1] if c.isdigit()) or 0)<9100:
            m0.T['kids'],k=[R[i%len(R)][0] for i in range(9000,9100)],m0.T['kids']
            i=int(''.join(c for c in p.rsplit('/',1)[1] if c.isdigit()))-9000; m0.T['kids']=[R[i%len(R)][0]]
            b=m0.img(p); m0.T['kids']=k; return self.out(200,b,'image/png')
        s=p.replace('/3/','/',1).strip('/').split('/'); J=lambda d:self.out(200,json.dumps(d).encode())
        if s[0]=='discover' and s[1]=='movie' and 'with_genres' in q:
            if q.get('with_runtime.lte')=='60': return J(dict(results=[],total_pages=1))
            g=[int(x) for x in q['with_genres'].split(',')]
            l=[o for o in ALL if set(g)&set(o['genre_ids'])]   # exprès : l'appli doit retrier elle-même
            pg=int(q.get('page','1')); return J(dict(results=l[(pg-1)*20:pg*20],total_pages=max(1,-(-len(l)//20))))
        if s[0] in('movie','tv') and len(s)>1 and s[1].isdigit():
            i=int(s[1])
            if s[0]=='movie' and B<=i<B+len(ALL):
                o=ALL[i-B]; base=R[(i-B)%len(R)]
                if len(s)==2:
                    d={**o,'genres':[dict(id=g,name='x') for g in o['genre_ids']],'runtime':base[4],'credits':CR,'release_dates':{'results':[{'iso_3166_1':'US','release_dates':[{'certification':'G' if 10751 in o['genre_ids'] else 'R'}]}]}}; d.pop('genre_ids'); return J(d)
                if s[2]=='keywords': return J(dict(keywords=[dict(id=kid(k),name=k) for k in base[2]]))
                if s[2]=='credits': return J(CR)
                if s[2] in('recommendations','similar'): return J(dict(results=[x for x in ALL if x['id']!=i] if q.get('page','1')=='1' else []))
                if s[2]=='videos': return J(dict(results=[dict(key='abc',site='YouTube',type='Trailer',iso_639_1='fr',name='Bande-annonce VF',official=True,published_at='2020')] if (i-B)%len(R)!=5 else []))
            if s[0]=='tv' and 9500<=i<9510:
                o=([TV]+TVS)[i-9500]
                if len(s)==2: d={**o,'genres':[dict(id=g,name='x') for g in o['genre_ids']],'credits':CR,'created_by':[dict(id=8,name='Francesca Gardiner',gender=1,profile_path='/f8.jpg')],'seasons':[]}; d.pop('genre_ids'); return J(d)
                if s[2]=='keywords': return J(dict(results=[dict(id=kid(k),name=k) for k in KTV[i]]))
                if s[2] in('recommendations','similar'): return J(dict(results=TVS if q.get('page','1')=='1' else []))
                if s[2] in('credits','aggregate_credits'): return J(CR)
        if s[0]=='person' and s[1]=='popular': return J(dict(results=[dict(id=1+k,name=n,profile_path=f'/f{k+1}.jpg',popularity=9) for k,n in enumerate(['Emma Thompson','Omar Sy','Léa Seydoux','Jean Dujardin'])]))
        if s[0]=='person': return J(dict(id=int(s[1]),name='Emma Thompson',gender=1,known_for_department='Acting',birthday='1959-04-15',place_of_birth='Londres',biography='Biographie en français. '*12,profile_path={'1':'/f1.jpg','3':'/broken.jpg'}.get(s[1]),combined_credits=dict(cast=[dict(o,media_type='movie',character='Rôle',credit_id=str(o['id'])) for o in ALL[:40]],crew=[]),images=dict(profiles=[]),external_ids={}))
        return super().do_GET()
ThreadingHTTPServer(('0.0.0.0',int(sys.argv[1])),H).serve_forever()
