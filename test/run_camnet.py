"""Cameras: the native side against a mock of Surveillance Station."""
import subprocess,sys,threading,http.server; sys.path.insert(0,'test'); import mock_dsm as M, mock_cam as K; from urllib.parse import parse_qsl
M.cams_on(); M.serve(5971); K.rtsp(5973)
S="-f lavfi -i sine=frequency=440:sample_rate=%d:duration=1 -ac 1"; ff=lambda a:subprocess.run("ffmpeg -v error "+a,shell=True,check=True,capture_output=True).stdout; RAW={}
for n,c,r in (("PCMU","pcm_mulaw",8000),("PCMA","pcm_alaw",16000)): f={"PCMU":"mulaw","PCMA":"alaw"}[n]; RAW[n]=ff(S%r+f" -c:a {c} -f {f} -"); open("/tmp/x."+f,"wb").write(RAW[n]); open(f"/tmp/want_{n}","wb").write(ff(f"-f {f} -ar {r} -ac 1 -i /tmp/x.{f} -f s16le -"))
d=ff(S%16000+" -c:a aac -f adts -"); A=[]
while d: z=(d[3]&3)<<11|d[4]<<3|d[5]>>5; A.append(d[7:z]); d=d[z:]
K.R["aus"]=A; open("/tmp/want_AAC","wb").write(b"".join(A))
class Ctl(http.server.BaseHTTPRequestHandler):
    def log_message(s,*a): pass
    def do_GET(s):
        r=""
        for k,v in parse_qsl(s.path.split('?')[1]):
            if k=="log": r=",".join(" ".join(str(x) for x in (m,(q.get("direction") or q.get("control")).strip('"'),q["moveType"].strip('"'))) for n,m,q in K.C["log"] if n==v and "moveType" in q)
            elif k=="open": r=str(K.C["open"])
            elif k=="clear": K.C["log"].clear()
            elif k=="seen": K.SEEN[1]=int(v)
            elif k=="frames": K.C[k]=int(v)
            elif k=="codec": K.R[k]=v; K.R["raw"]=RAW.get(v,b"")
            elif k=="auth": K.R[k]=v
            elif k in("audio","drop","live","strict","nofilm"): K.R[k]=v=="1"
            elif k in("cut","chan","alone"): K.R[k]=int(v)
            elif k=="rr": r=str(K.R["rr"])
            elif k=="rtsp": r=" ".join("%s:%s"%(a,b) for a,b,_,_ in K.R["log"]); K.R["log"].clear()
            else: K.C[k]=v if k=="age" else v=="1"
        s.send_response(200); s.send_header("Content-Length",str(len(r))); s.end_headers(); s.wfile.write(r.encode())
threading.Thread(target=http.server.HTTPServer(('127.0.0.1',5972),Ctl).serve_forever,daemon=True).start()
j="/usr/share/java/json-android.jar"; x=subprocess.run(f"rm -rf /tmp/tk; mkdir /tmp/tk; javac -nowarn -encoding UTF-8 -cp {j} -d /tmp/tk "+" ".join("src/ru/polka/nas/"+k+".java" for k in "Cams Rtsp Syno Quick Throttle Errors".split())+f" test/ru/polka/nas/CamsTest.java && JAVA_TOOL_OPTIONS= timeout 90 java -Dstdout.encoding=UTF-8 -Dhttp.nonProxyHosts='127.0.0.1|localhost' -cp {j}:/tmp/tk ru.polka.nas.CamsTest http://127.0.0.1:5971 http://127.0.0.1:5972",shell=True,capture_output=True,text=True)
print(x.stdout,"\n".join(l for l in x.stderr.splitlines() if "Picked" not in l and "Note" not in l))

import os
v="-f lavfi -i testsrc=size=160x90:rate=10:duration=12 -f lavfi -i anoisesrc=sample_rate=%d:duration=12:seed=7"
for n,r in (("ulaw",8000),("alaw",16000),("s16le",8000),("s16be",8000)): c={"ulaw":"pcm_mulaw","alaw":"pcm_alaw"}.get(n,"pcm_"+n); ff("-y "+v%r+f" -ac 1 -c:v mpeg4 -c:a {c} {'-movflags faststart' if n=='alaw' else ''} /tmp/rec_{n}.mov"); open(f"/tmp/rec_{n}.pcm","wb").write(ff(f"-i /tmp/rec_{n}.mov -vn -f s16le -"))
ff("-y "+v%8000+" -ac 1 -c:v rawvideo -c:a pcm_mulaw /tmp/rec_big.mov"); ff("-y "+v%16000+" -ac 1 -c:v mpeg4 -c:a aac /tmp/rec_aac.mp4"); ff("-y "+v%16000+" -map 0:v -c:v mpeg4 /tmp/rec_mute.mp4")
S="src/ru/polka/nas/"; x=subprocess.run(f"rm -rf /tmp/tv; mkdir /tmp/tv; sed 's/!at.isSiteLocalAddress()/false/' {S}Cams.java > /tmp/tv/Cams.java; sed -i 's/m.group(2) == null ? \"554\" : m.group(2)/\"5973\"/' /tmp/tv/Cams.java; javac -nowarn -encoding UTF-8 -cp {j} -d /tmp/tv $(find test/fakesound -name '*.java') /tmp/tv/Cams.java "+" ".join(S+k+".java" for k in "Heard Voice Feed Mp4a Rtsp Syno Quick Throttle Errors".split())+f" test/ru/polka/nas/SoundTest.java && JAVA_TOOL_OPTIONS= timeout 100 java -Dstdout.encoding=UTF-8 -Dhttp.nonProxyHosts='127.0.0.1|localhost' -cp /tmp/tv:{j} ru.polka.nas.SoundTest http://127.0.0.1:5971 http://127.0.0.1:5972",shell=True,capture_output=True,text=True)
print(x.stdout,"\n".join(l for l in x.stderr.splitlines() if "Picked" not in l and "Note" not in l))
