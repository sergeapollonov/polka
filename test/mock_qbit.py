"""qBittorrent's Web API as documented, in two shapes: 4.6 (Ok., SID, pause/resume) and 5.2 (204, QBT_SID_port, stop/start)."""
import json,threading,secrets
from http.server import ThreadingHTTPServer,BaseHTTPRequestHandler
from urllib.parse import parse_qs,urlsplit
def fresh(): return [dict(hash="a"*40,name="Ubuntu 24.04.iso",size=6000000000,completed=2400000000,progress=.4,dlspeed=12000000,upspeed=100000,eta=300,state="downloading",save_path="/downloads",ratio=.02,added_on=2,tracker="http://secret/passkey"),dict(hash="b"*40,name="Debian.iso",size=700000000,completed=700000000,progress=1,dlspeed=0,upspeed=250000,eta=8640000,state="stalledUP",save_path="/downloads/iso",ratio=1.5,added_on=1)]
def serve(port,new):
    st=dict(sid=None,l=fresh(),bad=0,log=[],new=new)
    class H(BaseHTTPRequestHandler):
        def log_message(s,*a): pass
        def out(s,c,b=b"",**h):
            if new and c==200 and not b: c=204
            s.send_response(c); [s.send_header(k.replace("_","-"),v) for k,v in h.items()]; s.send_header("Content-Length",str(len(b))) if c!=204 else None; s.end_headers(); s.wfile.write(b)
        def do_GET(s): s.go(b"")
        def do_POST(s): s.go(s.rfile.read(int(s.headers.get("Content-Length") or 0)))
        def go(s,b):
            u=urlsplit(s.path); p=u.path.replace("/api/v2/",""); post=s.command=="POST"; multi="multipart" in (s.headers.get("Content-Type") or ""); q={} if multi else {k:v[0] for k,v in parse_qs(b.decode("utf-8","replace"),keep_blank_values=True).items()}; st["log"].append((s.command,p,q))
            if urlsplit(s.headers.get("Referer") or "").netloc!=s.headers["Host"]: return s.out(401,b"Unauthorized")
            name="QBT_SID_%d"%port if new else "SID"
            if p=="auth/login":
                if st["bad"]>=3: return s.out(403,b"Your IP address has been banned after too many failed authentication attempts.")
                if q.get("username")!="admin" or q.get("password")!="p&ss=ё": st["bad"]+=1; return s.out(401) if new else s.out(200,b"Fails.")
                st["sid"]=secrets.token_hex(8); return s.out(204 if new else 200,b"" if new else b"Ok.",Set_Cookie="%s=%s; HttpOnly; path=/"%(name,st["sid"]))
            if not st["sid"] or "%s=%s"%(name,st["sid"]) not in (s.headers.get("Cookie") or ""): return s.out(403,b"Forbidden")
            if p=="app/webapiVersion": return s.out(200,b"2.15.1" if new else b"2.9.3")
            if p=="torrents/info": return s.out(200,json.dumps(st["l"]).encode())
            if not post: return s.out(405)
            f=[t for t in st["l"] if t["hash"] in q.get("hashes","").split("|")]
            if p==("torrents/stop" if new else "torrents/pause"):
                for t in f: t["state"]=("stopped" if new else "paused")+("UP" if t["progress"]==1 else "DL")
                return s.out(200)
            if p==("torrents/start" if new else "torrents/resume"):
                for t in f: t["state"]="uploading" if t["progress"]==1 else "downloading"
                return s.out(200)
            if p=="torrents/delete": st["files"]=q["deleteFiles"]; st["l"]=[t for t in st["l"] if t not in f]; return s.out(200)
            if p=="torrents/add":
                st["add"]=b; ok=b"magnet:" in b or b"http" in b or b"d8:announce" in b
                if b"twice" in b: return s.out(409,b"") if new else s.out(200,b"Fails.")
                if not ok: return s.out(415,b"not a valid torrent file")
                return s.out(200,b'{"added_torrent_ids":["c"],"failure_count":0,"pending_count":0,"success_count":1}' if new else b"Ok.")
            s.out(404)
    threading.Thread(target=ThreadingHTTPServer(("127.0.0.1",port),H).serve_forever,daemon=True).start(); return st
