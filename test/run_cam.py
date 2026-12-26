"""Page tests of 8.9: cameras."""
src=open('test/run_six.py',encoding='utf-8').read(); exec(compile(src[:src.index('\ndef go(pg')+1],'run_six.py','exec'))
import re, mock_cam as K
M.cams_on(); real=handle; CL=dict(n=0,mute=[],blind=False,moves=[],spots=[],saves=[],peek=[],how="stream",bad="",live=0,play=[],sound=[],do=[],snd=dict(st="off",why=""))
AWAY=[True]
def handle(page,m,a):
    if m=="cams":
        if K.C["deny"]: raise Exception("dsm:105")
        return dict(list=[] if not K.C["on"] or K.C["none"] else [dict(id=i+1,name=x,st=3 if i==2 else 1,model="") for i,x in enumerate(K.NAMES)],mute=CL["mute"],blind=CL["blind"])
    if m=="camCan": return dict(move=a["id"]==1,zoom=a["id"]==1,spots=[dict(id=4,name="Калитка"),dict(id=7,name="Стоянка")] if a["id"]==1 else [])
    if m=="camMove": CL["moves"].append((a["way"],a["on"])); return None
    if m=="camSpot": CL["spots"].append(a["spot"]); return None
    if m=="camLive": return dict(how=CL["how"],rate=812000,bad=CL["bad"],sound=CL["snd"])
    if m=="camSound":
        CL["sound"].append(a["on"]); CL["snd"]=dict(st="wait" if a["on"] else "off",why="") if not (a["on"] and AWAY[0]) else dict(st="off",why="cam:away"); return None
    if m=="camRecs": l=[r for r in K.recs(a["id"]) if a["from"]<=int(r["filePath"].rsplit("-",1)[1][:-4])<a["to"]]; return dict(total=len(l),list=[dict(id=r["id"],at=int(r["filePath"].rsplit("-",1)[1][:-4]),len=95,size=r["sizeByte"],mount=0,saw=i%2==0,old=False) for i,r in enumerate(l)])
    if m=="camMute": CL["mute"][:]=[x for x in CL["mute"] if x!=str(a["id"])]+([str(a["id"])] if a["off"] else []); return None
    if m=="camSave": CL["saves"].append(a); return None
    if m=="peek":
        CL["peek"].append(a)
        if "cam" in a["item"] and AWAY[0]: raise Exception("cam:away")
        return ""
    if m=="play": CL["play"].append(a); return None
    if m=="peekDo": CL["do"].append(a); return None
    if m=="battery": return None
    return real(page,m,a)
def go(pg,ck,W,T,B,D,back,ev,shot,errs):
    def cam(r):
        q=dict(U.parse_qsl(U.urlsplit(r.request.url).query)); p=U.urlsplit(r.request.url).path; i=int(q["id"]); CL["n"]+=1
        if p=="/live": CL["live"]+=1
        if CL["bad"]: return r.fulfill(status=404)
        r.fulfill(body=K.pic(i,CL["n"],320 if q.get("s")=="small" else 640),content_type="image/jpeg")
    pg.context.route("https://polka.local/cam?**",cam); pg.context.route("https://polka.local/live?**",cam); u=lambda f,ms=4000: until(pg,f,ms); E=pg.evaluate; sh=lambda:pg.locator(".sh").last; top=lambda:pg.locator(".spage").last
    K.C["none"]=True; login(pg); W(900); ck(pg.locator(".camc").count()==0,"no cameras, no card"); K.C["none"]=False
    for k in ("flow","ice","home","panel","dusk"): E(f"mem.set('skin','{k}');theme();draw()"); E("camsLoad()"); ck(u(lambda:pg.locator(".camc img").count()==2),f"{k}: a card with two pictures"); pg.locator(".camc").scroll_into_view_if_needed(); shot("cam_"+k)
    ck("Работают 2 из 3" in pg.locator(".camc").inner_text(),"a dead camera is seen on the card"); n=CL["n"]; E("draw();draw();draw()"); W(400); ck(pg.locator(".camc img").count()==2 and CL["n"]==n,"drawing the page anew does not ask for pictures")
    pg.locator(".camc").click(); ck(u(lambda:pg.locator(".cam_ img").count()==2),"all cameras"); ck("нет связи" in pg.locator(".cam_").nth(2).inner_text(),"why a camera is silent"); shot("cam_all"); a=pg.locator(".cam_ img").first.get_attribute("src"); ck(u(lambda:pg.locator(".cam_ img").first.get_attribute("src")!=a,6500),"pictures renew themselves")
    b=pg.locator(".cam_").nth(0).bounding_box(); c=pg.locator(".cam_").nth(1).bounding_box(); ck(b["width"]>c["width"]*1.8,"an odd one takes the whole row")
    pg.locator(".cam_").first.click(); ck(u(lambda:pg.locator(".cface canvas").evaluate("c=>c.width")==640),"live picture"); n=CL["live"]; W(700); ck(CL["live"]-n>5,"it goes on: %d pictures"%(CL["live"]-n)); ck(u(lambda:"без звука" in top().inner_text() and "КБ/с" in top().inner_text()),"says that there is no sound and what it costs"); ck(u(lambda:top().locator(".row").count()>0),"recordings below"); shot("cam_one")
    ck(errs==[],f"no script errors {errs[:2]}")
    # turning
    B("Поворот").click(); W(150); shot("cam_pad"); l=pg.get_by_role("button",name="Влево").bounding_box(); pg.mouse.move(l["x"]+20,l["y"]+20); pg.mouse.down(); W(400); ck(CL["moves"]==[("left",True)],"a held button turns"); pg.mouse.up(); ck(u(lambda:CL["moves"]==[("left",True),("left",False)]),"let go: it stops"); W(300); ck(len(CL["moves"])==2,"one stop is enough")
    CL["moves"].clear(); pg.mouse.down(); W(200); E("layers[layers.length-1].close()"); ck(u(lambda:CL["moves"]==[("left",True),("left",False)]),"leaving the page stops the camera"); pg.mouse.up(); n=CL["live"]; W(600); ck(CL["live"]-n<=1,"and the live picture")
    pg.locator(".cam_").first.click(); u(lambda:pg.locator(".cface canvas").count()==1 and top().locator(".cbar button").count()>0); B("Поворот").click(); B("Калитка").click(); ck(u(lambda:CL["spots"]==[4]),"a remembered place"); B("Поворот").click()
    # picture, whole screen
    B("Снимок").click(); ck(u(lambda:len(CL["saves"])==1) and CL["saves"][0]["what"]=={"cam":1} and re.match(r"Ворота \d{4}-\d\d-\d\d \d\d-\d\d-\d\d\.jpg$",CL["saves"][0]["name"]),"a picture is saved: "+CL["saves"][0]["name"]); B("Весь экран").click(); W(500); shot("cam_full"); b=pg.locator(".cfull canvas").bounding_box(); ck(b["height"]>880 and b["width"]>400 and abs(b["x"])<2 and abs(b["y"])<2,"whole screen, turned on a tall phone"); n=CL["live"]; W(500); ck(CL["live"]>n,"still live"); back(); W(200); ck(pg.locator(".cface canvas").count()==1 and pg.locator(".cfull").count()==0,"back")
    # sound
    B("Звук").click(); ck(u(lambda:T("не шифруется").count()>0) and pg.locator(".cface canvas").is_visible(),"away from home: no sound, the picture stays"); ck(u(lambda:"on" not in (B("Звук").get_attribute("class") or "")),"the button is off again"); AWAY[0]=False; n=CL["live"]; B("Звук").click(); ck(u(lambda:"подключаем звук" in top().inner_text()),"says that it is trying"); CL["snd"]["st"]="on"; ck(u(lambda:"со звуком" in top().inner_text()),"with sound"); ck(CL["live"]-n>10,"the picture goes on all the while"); shot("cam_loud")
    CL["snd"]=dict(st="off",why="cam:silent"); ck(u(lambda:T("не передаёт звук").count()>0),"a camera without a microphone: said in words"); B("Звук").click(); W(200); CL["snd"]=dict(st="off",why="cam:codec g726-32"); ck(u(lambda:T("G726-32").count()>0),"an unknown format is named"); B("Звук").click(); u(lambda:"подключаем звук" in top().inner_text()); CL["snd"]["st"]="on"; W(300); B("Звук").click(); ck(u(lambda:CL["sound"][-1] is False),"off by hand"); W(200)
    # recordings
    r=top().locator(".row").first; ck("движение" in r.inner_text() and "1:35" in r.inner_text(),"a recording in words: "+r.inner_text().replace("\n"," | ")); r.click(); W(400); shot("cam_rec"); p=CL["peek"][-1]; ck(p["item"]["rec"]=={"id":100,"mount":0},"it plays in the sheet"); n=CL["live"]; W(500); ck(CL["live"]-n<=1,"live rests under it"); h=pg.locator(".sh .pkc .ib").last; ck(h.get_attribute("aria-label")=="Выключить звук","a button for the sound of a recording"); h.click(); W(150); ck(h.get_attribute("aria-label")=="Включить звук" and (CL["do"][-1]["do"],CL["do"][-1]["to"])==("mute",1),"off"); h.click(); W(150); ck(CL["do"][-1]["to"]==0,"and on again"); B("Скачать").click(); ck(u(lambda:len(CL["saves"])==2) and CL["saves"][1]["what"]["id"]==100 and CL["saves"][1]["name"].endswith(".mp4"),"it can be kept"); B("На весь экран").click(); ck(u(lambda:len(CL["play"])==1) and CL["play"][0]["item"]["rec"]["id"]==100,"or watched on the whole screen"); W(200)
    B("Вчера").click(); W(500); y=top().inner_text(); pg.get_by_label("Другой день").fill("2026-01-05"); ck(u(lambda:"записей нет" in top().inner_text()),"another day, empty"); 
    # favourites, alerts
    pg.locator(".opt",has_text="В избранное").last.click(); W(200); E("closeAll();tab('nas')"); W(300); ck(pg.locator(".fav",has_text="Ворота").count()==1,"a camera among the favourites"); pg.locator(".fav",has_text="Ворота").click(); ck(u(lambda:pg.locator(".cface canvas").count()==1),"opens from there")
    pg.locator(".opt",has_text="Уведомления о движении").last.click(); sw=lambda n:sh().locator(".sw",has_text=n).locator("input"); u(lambda:sw("Сообщать").count()==1); ck("раз в 15 минут" in sh().inner_text() and not sw("Сообщать").is_checked(),"alerts are off, the delay is said"); sw("Сообщать").click(); ck(u(lambda:WT.get("cams") and WT["on"]) and u(lambda:sw("Гараж").count()==1),"on, with a choice of cameras"); sw("Гараж").click(); ck(u(lambda:CL["mute"]==["3"]) and u(lambda:not sw("Гараж").is_checked()),"one stays silent"); sw("каждую минуту").click(); ck(u(lambda:WT.get("camsOften")),"every minute"); shot("cam_bell"); back()
    E("closeAll()"); ev("jump",{"k":"cam","p":"2","n":"Двор","nas":pg.evaluate("S.cur")}); ck(u(lambda:"Двор" in top().inner_text() and pg.locator(".cface canvas").count()==1) and u(lambda:pg.locator(".cbar button").count()==3),"a notification opens its camera; a fixed one has no turning"); CL["bad"]="dsm:105"; ck(u(lambda:"не дали доступ" in pg.locator(".cbad").inner_text(),5000),"no rights: said in words"); shot("cam_bad"); CL["bad"]=""; ck(u(lambda:pg.locator(".cbad").inner_text()=="",6000),"and it comes back by itself")
    E("closeAll()"); ev("jump",{"k":"cams","p":"","n":"","nas":pg.evaluate("S.cur")}); ck(u(lambda:pg.locator(".cam_").count()==3),"several cameras: all of them"); K.C["deny"]=True; pg.locator('.spage .top [aria-label="Обновить"]').last.click(); ck(u(lambda:"не дали доступ" in top().inner_text()),"no rights to the list"); K.C["deny"]=False
    # diagnostics: several at once, how far it is, closing stops it
    E("closeAll()"); E("window.asked=0;window.most=0;window.nowN=0;window.keep=polkaNative.call;polkaNative.call=(i,m,a)=>{asked++;nowN++;most=Math.max(most,nowN);setTimeout(()=>{nowN--;keep.call(polkaNative,i,m,a)},m==='sshProbe'?1500:120)};void diagnose()"); ck(u(lambda:re.search(r"Готово [1-9]\d* из \d+\. Сейчас: ",sh().inner_text())),"diagnostics says how far it is: "+sh().inner_text().replace("\n"," | ")); shot("cam_dg"); ck(E("most")>=4,"several checks at once"); ck(u(lambda:"Polka 8.12" in pg.locator(".fp").last.inner_text(),15000),"and ends"); l=pg.locator(".fp").last.inner_text().split("\n"); ck(l[1].startswith("Система") and l[2].startswith("Связь") and l[3].startswith("Нагрузка") and l[-1].startswith("Экран") and all(" мс)" in x for x in l[1:-1]) and "Камеры: ok, 3 шт." in "\n".join(l),"in the usual order, cameras included"); back(); E("asked=0;void diagnose()"); W(300); back(); W(500); n=E("asked"); W(900); ck(E("asked")-n<=1,"closed: it stops asking"); E("polkaNative.call=keep")
    E("closeAll()"); pg.set_viewport_size({"width":892,"height":412}); W(500); E("camsPage()"); u(lambda:pg.locator(".cam_ img").count()==2); shot("cam_low"); pg.locator(".cam_").first.click(); W(700); shot("cam_low1"); pg.set_viewport_size({"width":1100,"height":800}); W(500); shot("cam_tab"); ck(E("document.documentElement.scrollWidth<=innerWidth"),"nothing sticks out"); bad=[e for e in errs if "404" not in e]; ck(bad==[],f"no script errors {bad[:2]}")
main(go)
