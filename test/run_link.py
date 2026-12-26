"""Page tests of 7.4: the connection comes back by itself, a jump from outside asks first."""
src=open('test/run_new.py',encoding='utf-8').read(); exec(compile(src[:src.index('def go(pg')],'run_new.py','exec'))
import time
SSHN=[0]; real10=handle
def handle(page,m,a):
    if m=="ssh":
        SSHN[0]+=1
        if OFF[0]: raise Exception("timeout")
        return {}
    if m in("ttyIn","ttySize","sshEnd","ttyAck"): return None
    return real10(page,m,a)
def go(pg,ck,W,T,B,D,back,ev,shot,errs):
    login(pg); E=pg.evaluate; off=lambda:pg.get_by_text("NAS не отвечает"); link=lambda:pg.locator("#link"); word=lambda:link().inner_text() if link().count() else ""
    def gone(): OFF[0]=True; st["noset"]=True
    def here(): OFF[0]=False; st["noset"]=False; return time.time()
    pg.locator(".top").first.wait_for(); E("theme()")
    # NAS
    gone(); E("nasLoad()"); off().first.wait_for(timeout=4000); until(pg,lambda:"подключаюсь" in word(),4000); ck("Нет связи с NAS" in word(),"the page says it is reconnecting"); shot("l1"); n=len(PINGS); W(2500); ck(1<=len(PINGS)-n<=3,f"it keeps asking, not too often {len(PINGS)-n}")
    t=here(); until(pg,lambda:off().count()==0,8000); d=time.time()-t; ck(off().count()==0 and d<6.5,f"NAS page is back by itself, {d:.1f} s"); until(pg,lambda:link().count()==0,4000); ck(link().count()==0,"the sign goes away")
    # files, photos, notes, a page over them
    for name,js in (("files","tab('files');void go('/Документы')"),("photos","tab('photos');photosReload()"),("notes","tab('notes');Q.list=null;Q.busy=false;notesLoad()"),("a settings page","tab('nas');dockPage()")):
        W(200); gone(); E(js); until(pg,lambda:link().count()==1,6000); bad=pg.get_by_role("button",name="Повторить"); until(pg,lambda:bad.count()>0,3000); had=bad.count(); t=here(); until(pg,lambda:bad.count()==0 and link().count()==0,12000); d=time.time()-t; ck(had>0 and bad.count()==0 and d<10,f"{name}: back without a tap, {d:.1f} s")
        if name=="a settings page": back()
    # the phone has no network at all, then it has
    E("EV.net(false)"); until(pg,lambda:"Нет сети" in word(),3000) ; ck("Нет сети" in word() or link().count()==0,"no network: "+word()); E("EV.net(true)"); until(pg,lambda:link().count()==0,4000); ck(link().count()==0,"network is back")
    # sign-in page of somebody's Wi-Fi, a NAS that is starting; a refused password is another matter
    ck(E("['cert:AA','redirect:http://x','notdsm','busy','tls','auth:105','quick:none'].every(comes)&&!['auth:400','auth:407','dsm:105','quick:noid','lock'].some(comes)&&denied('auth:400')&&!denied('auth:119')"),"what is worth another try and what is not")
    # terminal
    E("void openTerminal()"); until(pg,lambda:E("T.on"),5000); k=SSHN[0]; gone(); E("ttyEnd('net')"); W(1500); ck("подключаемся снова" in pg.locator(".tnote").inner_text() or SSHN[0]>k,"terminal says so"); here(); until(pg,lambda:E("T.on"),12000); ck(E("T.on") and SSHN[0]>k,"terminal signs in again by itself"); E("ttyEnd('')"); k=SSHN[0]; W(4500); ck(SSHN[0]==k,"but not after exit"); back()
    # another app cannot run a command
    E("mem.set('cmds:'+S.cur,[{id:'a1',n:'Стереть',c:'sudo reboot',ask:false}])")
    E("window.RAN=0;runCmd=async()=>{RAN++;return {code:0,out:''}};0"); E("void jump({k:'cmd',p:'a1',ask:true})"); until(pg,lambda:"Выполнить" in pg.locator(".sh").last.inner_text(),2000); ck(E("RAN")==0 and "sudo reboot" in pg.locator(".sh").last.inner_text(),"a jump from outside shows the command and asks"); back(); W(200); E("void jump({k:'cmd',p:'a1'})"); until(pg,lambda:E("RAN")==1,2000); ck(E("RAN")==1,"our own shortcut runs at once")
    ck(not errs,f"no script errors {errs[:3]}")
main(go)
