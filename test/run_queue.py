"""Page tests of 7.3: pause, speed, virtual machines, VLC, version of an old Arc."""
src=open('test/run_new.py',encoding='utf-8').read(); exec(compile(src[:src.index('def go(pg')],'run_new.py','exec'))
real9=handle; LIM={"kb":0,"away":True}; st["vlc"]=True
def handle(page,m,a):
    if m in("pause","resume"): st["calls"].append((m,a)); return None
    if m=="limit": LIM.update(a); return LIM
    return real9(page,m,a)
def go(pg,ck,W,T,B,D,back,ev,shot,errs):
    login(pg); E=pg.evaluate; txt=lambda s:pg.locator(s).first.inner_text(); last=lambda:[c for c in st["calls"] if c[0] in("pause","resume","cancel","play")][-1]
    tr=[dict(id=1,kind="up",name="Отпуск.mkv",path="/Видео",size=4e9,done=1e9,state="run",error=""),dict(id=2,kind="up",name="b.jpg",path="/photo",size=5e6,done=0,state="wait",error=""),dict(id=3,kind="down",name="c.zip",path="/x",size=1e9,done=4e8,state="hold",error=""),dict(id=4,kind="down",name="d.txt",path="/x",size=9,done=9,state="ok",error="")]
    E("tab('transfers')"); ev("transfers",dict(list=tr,active=2,held=1,total=4)); until(pg,lambda:pg.locator("#list .row").count()==4,2000); shot("q1"); row=lambda n:pg.locator("#list .row",has_text=n)
    ck("Пауза, 381 МБ из 954 МБ" in row("c.zip").inner_text() and row("c.zip").locator(".bar").count()==1,"a paused one says how much is there"); ck([x.split(".")[0] for x in pg.locator("#list .nm").all_inner_texts()][:3]==["Отпуск","b","c"],"order: running, waiting, paused")
    pg.get_by_label("Приостановить: Отпуск.mkv").click(); ck(last()==("pause",{"id":1}),"pause one"); pg.get_by_label("Продолжить: c.zip").click(); ck(last()==("resume",{"id":3}),"go on with one"); pg.get_by_label("Приостановить все").click(); ck(last()==("pause",{"id":-1}),"pause all"); ck(pg.get_by_label("Убрать завершённые").count()==0,"nothing to clear while there is work")
    for t in tr[:2]: t["state"]="hold"
    ev("transfers",dict(list=tr,active=0,held=3,total=4)); pg.get_by_label("Продолжить все").wait_for(); ck(pg.locator("[data-t=transfers] em").count()==0,"no counter on the bar when all is paused"); pg.get_by_label("Продолжить все").click(); ck(last()==("resume",{"id":-1}),"go on with all"); pg.get_by_label("Отменить все").click(); ck("Осталось: 3 файла" in txt(".sh"),"cancelling counts the paused too"); back()
    ck("без ограничения" in txt("#list .chip"),"speed is on the page"); pg.locator("#list .chip").click(); pg.locator(".sh .opt").nth(4).click(); until(pg,lambda:LIM["kb"]==5120,1500); ck(LIM=={"kb":5120,"away":True},"limit is set"); shot("q2"); pg.locator(".sh input").click(); until(pg,lambda:not LIM["away"],1500); ck(LIM["away"] is False,"at home too"); back(); ck("Не быстрее 5 МБ/с" in txt("#list .chip"),"and shown: "+txt("#list .chip"))
    # virtual machines
    E("vmPage()"); pg.locator(".spage .row",has_text="Debian").wait_for(); ck("Работает, ядер: 4, память 8,0 ГБ" in txt(".spage .row >> nth=1"),"machines: "+txt(".spage .row >> nth=1").replace("\n"," ")); shot("q3")
    pg.locator(".spage .row",has_text="Debian").click(); pg.locator(".sh .opt",has_text="Запустить").click(); until(pg,lambda:M.ACTS[-1:]==[("poweron","g2")],2000); ck(M.ACTS[-1]==("poweron","g2"),"machine started")
    pg.locator(".spage .row",has_text="Windows").click(); pg.locator(".sh .opt",has_text="Обесточить").click(); until(pg,lambda:"вилку" in pg.locator(".sh").last.inner_text(),1500); ck("вилку" in pg.locator(".sh").last.inner_text() and M.ACTS[-1]==("poweron","g2"),"cutting the power asks first"); pg.locator(".sh .btn.del").click(); until(pg,lambda:M.ACTS[-1]==("poweroff","g1"),2000); ck(M.ACTS[-1]==("poweroff","g1"),"power is cut"); back()
    E("dockPage()"); pg.locator(".spage .row",has_text="Virtual Machine Manager").wait_for(); ck("из 2" in pg.locator(".spage .row",has_text="Virtual Machine Manager").inner_text(),"a way in from the containers"); shot("q4"); back()
    M.VMON[0]=False; E("vmPage()"); T("не установлен").wait_for(); ck(True,"no such package"); back(); M.VMON[0]=True
    # VLC
    E("play({path:'/Видео/a.mkv',name:'a.mkv'})"); until(pg,lambda:last()[0]=="play",1500); ck(last()[1]["vlc"] is True,"video goes to VLC"); E("settings()"); pg.locator(".sh .sw",has_text="Видео сразу в VLC").locator("input").click(); back(); E("play({path:'/Видео/a.mkv',name:'a.mkv'})"); until(pg,lambda:last()[1].get("vlc") is False,1500); ck(last()[1]["vlc"] is False,"or stays in Polka")
    ck(E("arcRead('HAS=arc\\nLVERSION=1.5.10\\nHAS=redpill').v")=="1.5.10","version of an old Arc is read")
    for w,hh in((320,640),(360,792),(792,360),(860,945)): pg.set_viewport_size(dict(width=w,height=hh)); E("tab('transfers')"); W(120); r=E("[...document.querySelectorAll('.top *,#list *')].filter(e=>e.getBoundingClientRect().right>innerWidth+1&&!e.closest('svg,.chips')).length"); ck(r==0,f"fits {w}"); shot(f"q5_{w}")
    ck(not errs,f"no script errors {errs[:3]}")
main(go)
