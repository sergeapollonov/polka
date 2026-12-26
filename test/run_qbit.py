"""Downloads: Download Station or qBittorrent."""
src=open('test/run_six.py',encoding='utf-8').read(); exec(compile(src[:src.index('\ndef go(pg')+1],'run_six.py','exec'))
import mock_qbit as Q
real=handle; QB={"l":Q.fresh(),"err":None,"log":[]}
def handle(page,m,a):
    if m=="qbSet":
        QB["log"].append((m,a)); me=[n for n in NAS if n["id"]==CUR[0]][0]
        if a["url"] is None: me["qb"]=None; return state()
        if a["url"].startswith("https") and not a["pin"]: raise Exception("cert:AA:BB")
        if a["pass"]!="right": raise Exception("qb:auth")
        me["qb"]=dict(url=a["url"],user=a["user"]); return state()
    if m=="qb":
        QB["log"].append((m,a))
        if QB["err"]: raise Exception(QB["err"])
        f=[t for t in QB["l"] if t["hash"]==a.get("hash")]
        if a["m"]=="list": return [dict(t) for t in QB["l"]]
        if a["m"]=="stop": f[0]["state"]="stoppedDL"
        if a["m"]=="start": f[0]["state"]="downloading"
        if a["m"]=="delete": QB["l"].remove(f[0])
        return None
    return real(page,m,a)
def go(pg,ck,W,T,B,D,back,ev,shot,errs):
    login(pg); E=pg.evaluate; E("mem.set('skin','ice');mem.set('theme','dark');theme();draw()"); pgt=lambda:pg.locator(".spage").last.inner_text(); O=lambda s:pg.locator(".sh .opt",has_text=s).first; last=lambda m:[a for n,a in QB["log"] if n==m][-1]; row=lambda s:pg.locator(".spage .row",has_text=s).first
    E("loadsPage()"); W(500); ck("Download Station" in pgt() and pg.locator(".spage .seg .on").inner_text()=="Download Station" and pg.locator(".spage .row").count()>0,"Download Station stays the first choice"); shot("q1")
    B("qBittorrent").click(); W(400); ck("не подключён" in pgt() and not any(n=="qb" for n,_ in QB["log"]),"not connected yet, says how"); shot("q2"); B("Подключить",exact=True).click(); W(300); ck(pg.get_by_label("Адрес").last.input_value()=="http://192.168.1.10:8080","usual address is offered: "+pg.get_by_label("Адрес").last.input_value()); shot("q3")
    send=lambda pw:(pg.locator(".sh input[type=password]").last.fill(pw),pg.locator(".sh .btn.go").last.click(),W(300),pg.locator(".sh .btn.del").last.click(),W(400)); send("wrong"); ck("не принял логин или пароль" in pg.locator(".sh").last.inner_text(),"wrong password explained"); send("right"); ck(last("qbSet")["url"]=="http://192.168.1.10:8080" and "Ubuntu" in pgt(),"connected after a warning about http"); W(200); shot("q4")
    t=row("Ubuntu").inner_text(); ck("Скачивается" in t and "МБ/с" in t and "ещё 5 мин" in t and " из " in t,"a download in words: "+t.replace("\n"," | ")); ck("раздача ждёт" in row("Debian").inner_text() and "МБ/с" not in row("Debian").inner_text(),"a finished one")
    row("Ubuntu").click(); W(250); shot("q5"); O("Пауза").click(); W(500); ck(last("qb")["m"]=="list" and "На паузе" in row("Ubuntu").inner_text(),"paused"); row("Ubuntu").click(); W(200); O("Продолжить").click(); W(500); ck("Скачивается" in row("Ubuntu").inner_text(),"goes on")
    QB["err"]="timeout"; W(3600); ck("Ubuntu" in pgt(),"one lost answer does not wipe the list"); pg.locator('.spage .top [aria-label="Обновить"]').last.click() if pg.locator('.spage .top [aria-label="Обновить"]').count() else E("layers.find(l=>l.ds).reload()"); W(500); ck("не отвечает по адресу 192.168.1.10:8080" in pgt(),"no answer explained"); shot("q6"); QB["err"]=None; B("Повторить").click(); W(500); ck("Ubuntu" in pgt(),"again")
    row("Debian").click(); W(200); O("Удалить вместе с файлами").click(); W(250); ck("Вернуть его можно" in pg.locator(".sh").last.inner_text() and len(QB["l"])==2,"files are deleted only after a question"); pg.locator(".sh .btn.del").last.click(); W(500); ck(len(QB["l"])==1 and [a for n,a in QB["log"] if n=="qb" and a["m"]=="delete"][-1]["files"] is True,"deleted with files"); row("Ubuntu").click(); W(200); O("Убрать из списка").click(); W(500); ck([a for n,a in QB["log"] if n=="qb" and a["m"]=="delete"][-1]["files"] is False and "Загрузок нет" in pgt(),"removed, files stay")
    B("Новая загрузка").click(); W(200); ck(O("Подписки RSS").count()==0 and O("Отключить qBittorrent").count()==1,"its own menu"); O("По ссылке").click(); W(200); pg.get_by_label("Ссылка или magnet").fill("magnet:?xt=urn:btih:abc"); pg.get_by_label("Папка").last.fill("/downloads/Кино"); B("Скачать",exact=True).click(); W(400); x=[a for n,a in QB["log"] if n=="qb" and a["m"]=="link"][-1]; ck(x["url"].startswith("magnet:") and x["dir"]=="/downloads/Кино","added by a link")
    E("closeAll();clipped({text:'magnet:?xt=urn:btih:zz'})"); W(250); t=pg.locator(".sh").last.inner_text(); ck(t.index("Через qBittorrent")<t.index("Через Download Station"),"a shared link may go either way, the chosen one first"); shot("q7"); back(); W(200)
    E("loadsPage()"); W(400); B("Download Station",exact=True).click(); W(500); ck(pg.locator(".spage .row").count()>0 and E("loadBy()")=="ds","back to Download Station"); B("qBittorrent",exact=True).click(); W(400); B("Новая загрузка").click(); W(200); O("Отключить").click(); W(500); ck(last("qbSet")["url"] is None and E("loadBy()")=="ds","switched off"); ck(E("['192.168.1.5:8080','nas:8080','qb.example.org','https://x.org/qbt/','http://1.2.3.4','a b'].map(qbUrl).join()")=="http://192.168.1.5:8080,http://nas:8080,https://qb.example.org,https://x.org/qbt,http://1.2.3.4,","addresses as people type them: "+E("['192.168.1.5:8080','nas:8080','qb.example.org','https://x.org/qbt/','http://1.2.3.4','a b'].map(qbUrl).join()"))
    E("closeAll();qbSetup()"); W(200); pg.get_by_label("Адрес").last.fill("qb.example.org"); pg.locator(".sh input[type=password]").last.fill("right"); pg.locator(".sh .btn.go").last.click(); W(300); ck("AA:BB" in pg.locator(".sh").last.inner_text(),"unknown certificate is shown"); pg.locator(".sh").last.get_by_role("button",name="Доверять").click(); W(400); ck(last("qbSet")["pin"]=="AA:BB","trusted by its fingerprint"); ck(not [e for e in errs if "404" not in e],"no script errors %s"%errs[:2])
main(go)
