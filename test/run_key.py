"""Page test of 8.14: the key for SSH, a password for once, the switch for root, the warning about the file window."""
src=open('test/run_new.py',encoding='utf-8').read(); exec(compile(src[:src.index('def go(pg')],'run_new.py','exec'))
real8=handle; KEY=dict(on=False,pub=None,saved=False); PASSED=[]
def handle(page,m,a):
    if m in("ssh","exec","sshOwn","ttyIn","copy","unmark"): st["calls"].append((m,a))
    if m=="sshOwn":
        if a["op"]=="state": return dict(on=KEY["on"],pub=KEY["pub"]) if KEY["pub"] else dict(on=False)
        if a["op"]=="drop": KEY.update(on=False,pub=None); return dict(on=False,left=False)
        if not a["trust"] and not SSHK[0]: return {"need":"key","fp":"SHA256:abc","type":"ecdsa"}
        SSHK[0]=True
        if a["op"]=="add" and not KEY["saved"] and a["pass"]!="secret1": KEY["pub"]="ecdsa-sha2-nistp256 AAAA polka-android"; return {"need":"pass","wrong":a["pass"] is not None}
        if st.get("nohome"): return dict(on=False,pub=KEY["pub"],fail=11,out="")
        if st.get("refuse"): return dict(on=False,pub=KEY["pub"],refused=True)
        KEY.update(on=True,pub="ecdsa-sha2-nistp256 AAAA polka-android"); return dict(on=True,pub=KEY["pub"])
    if m=="ssh":
        if not a["trust"] and not SSHK[0]: return {"need":"key","fp":"SHA256:abc"}
        SSHK[0]=True
        if a["pass"]!="secret1": return {"need":"pass","wrong":a["pass"] is not None}
        return {}
    if m=="exec":
        if a["root"] and a["pass"]!="secret1": return {"need":"pass","wrong":a["pass"] is not None}
        return dict(code=0,cut=False,out="ok\n")
    return real8(page,m,a)
def go(pg,ck,W,T,B,D,back,ev,shot,errs):
    login(pg); E=pg.evaluate; sh=lambda:pg.locator(".sh").last; page=lambda:pg.locator(".spage").last; S=lambda n:pg.screenshot(path="/tmp/s/%s.png"%n); last=lambda m:[c[1] for c in st["calls"] if c[0]==m][-1]; pg.set_viewport_size({"width":360,"height":790}); E("mem.set('skin','flow');theme()")
    pw=lambda v:(sh().locator("input[type=password]").fill(v),sh().locator(".btn.go").click(),W(400))
    E("void openTerminal()"); W(900); sh().locator(".btn.go").click(); W(500); ck("не сохранён" in sh().inner_text(),"no password kept: it is asked for"); S("k1"); pw("wrong"); ck("не принял" in sh().inner_text(),"a wrong one: asked again"); pw("secret1"); W(300); ck(E("T.on") and pg.locator(".sh").count()==0,"and the terminal opens"); ck("secret1" not in E("JSON.stringify(localStorage)"),"the password is written nowhere")
    ev("ttyEnd","net"); W(200); E("T.on=false;void openTerminal()"); W(600); ck(E("T.on") and last("ssh")["pass"]=="secret1","a dropped session comes back without asking"); E("T.close()"); ck(E("T.pass")==None,"closed: forgotten")
    E("void openTerminal(null,'secret1')"); W(700); ev("tty","".join("line %d\r\n"%i for i in range(200))); W(500); pos=lambda:E("[T.term.buffer.active.viewportY,T.term.buffer.active.baseY]"); c=pg.context.new_cdp_session(pg); bx=pg.locator(".tbox").bounding_box(); X,Y=bx["x"]+120,bx["y"]+60
    def swipe(d,rest=0):
        t=lambda k,p:c.send("Input.dispatchTouchEvent",{"type":k,"touchPoints":p}); y0=Y if d>0 else Y+240; t("touchStart",[{"x":X,"y":y0}])
        for i in range(1,13): t("touchMove",[{"x":X,"y":y0+d*i*18}]); W(16)
        W(rest) if rest else None; t("touchEnd",[])
    a0,b0=pos(); ck(a0==b0>50 and not pg.locator(".tdown").is_visible(),"long output: the end is shown"); swipe(1,150); W(200); a1=pos()[0]; ck(5<a0-a1<20,"a finger scrolls it line for line: %d"%(a0-a1)); ck(pg.locator(".tdown").is_visible(),"and a way back appears"); S("k6"); swipe(1); W(1500); a2=pos()[0]; ck(a1-a2>14,"a flick goes on by itself: %d"%(a1-a2))
    ev("tty","more\r\n"); W(200); ck(pos()[0]==a2,"new output does not take the place away"); swipe(-1,150); W(200); ck(pos()[0]>a2,"and down again"); pg.locator(".tdown").click(); W(200); ck(pos()[0]==pos()[1] and not pg.locator(".tdown").is_visible(),"back to the last line")
    tch=lambda k,p:c.send("Input.dispatchTouchEvent",{"type":k,"touchPoints":p}); ev("tty","alpha beta gamma\r\n"); W(300); sc=pg.locator(".xterm-screen").bounding_box(); ch=sc["height"]/E("T.term.rows"); cw=sc["width"]/E("T.term.cols"); ry=E("(()=>{const b=T.term.buffer.active;for(let i=b.length-1;i>=0;i--){const l=b.getLine(i);if(l&&l.translateToString().startsWith('alpha'))return i-b.viewportY}})()"); P=lambda col:[{"x":sc["x"]+cw*(col+.5),"y":sc["y"]+ch*(ry+.5)}]
    tch("touchStart",P(7)); W(650); ck(E("T.term.getSelection()")=="beta","a long press marks a word: "+E("T.term.getSelection()")); tch("touchMove",P(12)); W(80); ck(E("T.term.getSelection()")=="beta gamma","moving on takes in more: "+E("T.term.getSelection()")); tch("touchEnd",[]); W(250); ck(pg.locator(".tsel").is_visible() and E("T.term.getSelection()")=="beta gamma","the bar of our own stays with it"); S("k7")
    pg.locator(".tsel button",has_text="Копировать").click(); W(200); ck([q[1]["text"] for q in st["calls"] if q[0]=="copy"][-1]=="beta gamma" and not pg.locator(".tsel").is_visible(),"copied, and the mark is off"); tch("touchStart",P(1)); W(650); tch("touchEnd",[]); W(200); ck(pg.locator(".tsel").is_visible(),"marked again"); tch("touchStart",P(20)); W(50); tch("touchEnd",[]); W(200); ck(not pg.locator(".tsel").is_visible(),"a tap takes it off"); E("S.marked=true"); n=len(st["calls"]); E("T.close()"); W(200); ck(any(q[0]=="unmark" for q in st["calls"][n:]) and not E("S.marked") and not E("T.term.hasSelection()"),"leaving the terminal takes the bar of Android off"); E("S.marked=true;tab('files')"); W(300); ck(not E("S.marked"),"and so does another section"); E("tab('nas')"); W(200)
    E("LINK.down=true;linkSay('Нет связи с NAS, подключаюсь');offlineSheet()"); W(400); lb=pg.locator("#link").bounding_box(); sb=sh().bounding_box(); S("k8"); ck(lb["y"]+lb["height"]<sb["y"],"the notice does not cover the sheet"); E("closeAll()"); W(400); ck(pg.locator("#link").bounding_box()["y"]>400,"and goes back down"); E("linkSay('');LINK.down=false"); E("void openTerminal(null,'secret1')"); W(700)
    n=len([1 for q in st["calls"] if q[0]=="ttyIn"]); ev("tty","\x1b[?1049h"); W(200); swipe(1,150); W(200); k=[q[1]["s"] for q in st["calls"] if q[0]=="ttyIn"][n:]; ck(k and all(set(x.split("\x1b[")[1:])=={"A"} for x in k),"a full-screen program gets the arrows"); ev("tty","\x1b[?1049l"); E("T.close()")
    E("void sshKeySheet()"); W(500); S("k2"); st["nohome"]=True; sh().locator(".btn.go").click(); W(400); pw("secret1"); ck("нет домашней папки" in sh().inner_text(),"no home folder is explained"); st["nohome"]=False; st["refuse"]=True; sh().locator(".btn.go").click(); W(400); pw("secret1"); ck("chmod 755 ~" in sh().inner_text(),"a refused key is explained"); S("k3"); st["refuse"]=False
    sh().locator(".opt",has_text="Проверить").click(); W(500); ck("Включён" in sh().inner_text() and last("sshOwn")["op"]=="test" and last("sshOwn")["pass"] is None,"the key works, without a password"); S("k4"); sh().locator(".opt",has_text="Удалить ключ").click(); W(300); sh().locator(".btn.del").click(); W(500); ck(KEY["pub"] is None and "Создать и включить" in sh().inner_text(),"the key is gone"); E("closeAll()")
    E("mem.set('cmds:'+S.cur,[{id:'a',n:'Старая',c:'sudo reboot'},{id:'b',n:'Слово',c:'echo pseudo'}]);cmdsPage()"); W(500); ck(E("cmds().map(c=>c.su).join()")=="true,false","commands kept from before: root is told by the word")
    page().locator("[aria-label='Действия: Старая']").click(); W(300); sh().locator(".opt",has_text="Изменить").click(); W(400); S("k5"); f=pg.locator(".sh,.dlg,.spage").last; sw=pg.locator(".sw",has_text="От имени root").locator("input"); ck(sw.is_checked(),"the switch is on"); sw.click(); pg.get_by_role("button",name="Сохранить",exact=True).last.click(); W(300); ck(pg.get_by_text("Включите «От имени root»").count()>0,"sudo without the switch is noticed"); sw.click(); pg.get_by_role("button",name="Сохранить",exact=True).last.click(); W(500); ck(E("mem.get('cmds:'+S.cur)[0].su")==True,"kept")
    E("void cmdRun({n:'x',c:'grep \"sudo \" /etc/x',su:false,ask:false})"); W(500); ck(last("exec")["root"]==False,"a mere word does not make root"); E("closeAll()"); E("void cmdRun({n:'x',c:'reboot',su:true,ask:false})"); W(500); pw("secret1"); ck(last("exec")["root"]==True and last("exec")["pass"]=="secret1","root by the switch, password for once"); E("closeAll()")
    E("S.app.docs=true;S.app.lock=true;docsSheet()"); W(400); ck("не действует" in sh().locator(".warn").inner_text(),"the file window has no fingerprint: said"); E("closeAll();settings()"); W(400); ck("Включено, без отпечатка" in sh().inner_text(),"and in the settings"); E("closeAll()"); ck("Пароль не отправлен" in E("err('qb:away')"),"qBittorrent away from home"); ck(not errs,"no script errors "+str(errs[:3]))
main(go)
