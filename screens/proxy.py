"""Lets the phone reach GitHub's downloads and nothing else, so the test never touches the live server."""
import socket,threading,re
OK=re.compile(r'^(github\.com|[\w.-]+\.githubusercontent\.com):443$')
def pipe(a,b):
    try:
        while d:=a.recv(65536): b.sendall(d)
    except OSError: pass
    for s in(a,b):
        try: s.shutdown(2)
        except OSError: pass
def one(c):
    h=b''
    while b'\r\n\r\n' not in h:
        d=c.recv(4096)
        if not d: return
        h+=d
    m,t=h.split(b' ')[:2]; t=t.decode(); ok=m==b'CONNECT' and OK.match(t); print('PROXY','open' if ok else 'refused',t if ok else re.sub(r'^[\w-]+(?=\.supabase)','***',t)[:80],flush=True)
    if not ok: c.sendall(b'HTTP/1.1 403 Forbidden\r\n\r\n'); c.close(); return
    s=socket.create_connection(tuple(t.split(':'))); c.sendall(b'HTTP/1.1 200 OK\r\n\r\n'); threading.Thread(target=pipe,args=(c,s),daemon=True).start(); pipe(s,c)
l=socket.create_server(('127.0.0.1',8899))
while True: threading.Thread(target=one,args=(l.accept()[0],),daemon=True).start()
