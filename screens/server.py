"""A stand-in for the auth server, on this machine only. The first account it hands out is a Google one."""
import http.server,json,time,uuid,threading
S=dict(mode='ok',google=True,anon=0,refresh=0,refused=0,log=[])
G='11111111-1111-4111-8111-111111111111'; NOW='2026-12-01T00:00:00Z'
def user(uid,google):
    i=[dict(identity_id=uid,id=uid,user_id=uid,identity_data={},provider='google',last_sign_in_at=NOW,created_at=NOW,updated_at=NOW)] if google else []
    return dict(id=uid,aud='authenticated',role='authenticated',email='test.person@example.com' if google else '',app_metadata=dict(provider='google',providers=['google']) if google else {},user_metadata=dict(full_name='Test Person') if google else {},identities=i,created_at=NOW,updated_at=NOW,is_anonymous=not google)
def session(uid,google): return dict(access_token='a.'+uuid.uuid4().hex+'.c',token_type='bearer',expires_in=3600,refresh_token=('g' if google else 'x')+uuid.uuid4().hex[:11],user=user(uid,google))
class H(http.server.BaseHTTPRequestHandler):
    def log_message(self,*a): pass
    def out(self,c,b):
        b=json.dumps(b).encode(); self.send_response(c); self.send_header('Content-Type','application/json'); self.send_header('Content-Length',str(len(b))); self.end_headers(); self.wfile.write(b)
    def do(self):
        n=int(self.headers.get('Content-Length') or 0); body=self.rfile.read(n)
        if self.path.startswith('/ctl'):
            if 'reset' in self.path: S.update(google=True,anon=0,mode='ok')
            elif '=' in self.path: S['mode']=self.path.split('=')[1]
            return self.out(200,{k:v for k,v in S.items() if k!='log'})
        S['log'].append((time.strftime('%T'),S['mode'],self.command,self.path[:80]))
        if S['mode']=='down': self.connection.close(); return
        if '/token' in self.path:
            if S['mode']=='blip': S['refused']+=1; self.connection.close(); return
            if S['mode']=='busy': S['refused']+=1; return self.out(429,dict(code=429,error_code='over_request_rate_limit',msg='Request rate limit reached'))
            if S['mode']=='revoked': S['refused']+=1; return self.out(400,dict(code=400,error_code='refresh_token_not_found',msg='Invalid Refresh Token: Refresh Token Not Found'))
            S['refresh']+=1; g=json.loads(body)['refresh_token'][0]=='g'
            return self.out(200,session(G if g else str(uuid.uuid4()),g))
        if '/signup' in self.path:
            if S['google']: S['google']=False; return self.out(200,session(G,True))
            S['anon']+=1; return self.out(200,session(str(uuid.uuid4()),False))
        if '/auth/v1/user' in self.path: return self.out(200,user(G,True))
        self.out(200,[])
    do_GET=do_POST=do_PATCH=do_PUT=do_DELETE=do
class T(http.server.ThreadingHTTPServer): daemon_threads=True
T(('127.0.0.1',54321),H).serve_forever()
