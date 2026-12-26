"""Page test of 7.7: the feed follows the gallery of the phone and the NAS by itself."""
src=open('test/run_six.py',encoding='utf-8').read(); exec(compile(src[:src.index('\ndef go(pg')+1],'run_six.py','exec'))
import re, copy
def go(pg,ck,W,T,B,D,back,ev,shot,errs):
    login(pg); E=pg.evaluate; now=int(time.time()*1000); add=lambda i,ago=0:PHN.insert(0,[i,"PXL_%d.jpg"%i,3000000+i,now-ago,False]); E("mem.set('skin','ice');theme();draw()"); n0=len(M.PHOTOS)
    cnt=lambda:E("F.grid&&F.grid.wrap?F.grid.count():-1"); on=lambda:pg.locator(".tile .onp").count(); BK["allowed"]=True; E("S.backup.allowed=true"); fire=lambda:ev("gallery",1)
    D("Фото").click(); until(pg,lambda:cnt()==n0,4000); until(pg,lambda:pg.locator(".tile img.ok").count()>3,3000); ck(cnt()==n0 and on()==0,"feed is open, nothing on the phone yet"); E("document.querySelectorAll('.tile img.ok').forEach(i=>i.mark=1)")
    add(1); fire(); until(pg,lambda:cnt()==n0+1,3000); ck(on()==1 and cnt()==n0+1,"a new picture appears by itself, with the sign of the phone"); ck(E("[...document.querySelectorAll('.tile img')].filter(i=>i.mark).length")>3,"the others are not read again"); pg.screenshot(path="/tmp/s/fd1.png")
    c=len(st["calls"]); fire(); W(500); ck(len([x for x in M.LOG[-3:]])>=0 and cnt()==n0+1,"nothing new, nothing changes")
    # deep in the feed
    E("F.grid.root.scrollTop=3000"); W(500); top=lambda:E("(()=>{const t=F.grid.root.getBoundingClientRect().top,e=[...document.querySelectorAll('.tile')].filter(e=>e.getBoundingClientRect().top>=t).sort((a,b)=>a.getBoundingClientRect().top-b.getBoundingClientRect().top||a.getBoundingClientRect().left-b.getBoundingClientRect().left)[0];return [e.getAttribute('aria-label'),Math.round(e.getBoundingClientRect().top)]})()"); t0=top(); add(2); fire(); until(pg,lambda:cnt()==n0+2,3000); W(200); t1=top()
    vis=E("n=>{const e=[...document.querySelectorAll('.tile')].find(e=>e.getAttribute('aria-label')===n);return e?Math.round(e.getBoundingClientRect().top):null}",t0[0]); ck(vis is not None and abs(vis-t0[1])<140,"the place in the feed is kept: %s %s"%(t0,vis)); E("F.grid.root.scrollTop=0"); W(200)
    # something is chosen or open
    E("F.sel=new Map([[F.grid.at(3).pid,F.grid.at(3)]]);draw()"); add(3); fire(); W(600); ck(cnt()==n0+2 and E("F.sel.size")==1,"a choice is not disturbed"); E("F.sel=null;draw()"); until(pg,lambda:cnt()==n0+3,3000); ck(cnt()==n0+3,"and the picture comes after it")
    pg.locator(".tile").nth(1).click(); W(300); add(4); fire(); W(500); ck(cnt()==n0+3,"an open picture is not disturbed"); back(); until(pg,lambda:cnt()==n0+4,3000); ck(cnt()==n0+4,"and the new one comes when it is closed")
    # taken while Polka was in the background: no event reached it
    add(5); E("document.dispatchEvent(new Event('visibilitychange'))"); until(pg,lambda:cnt()==n0+5,3000); ck(cnt()==n0+5,"back from the camera")
    D("Файлы").click(); W(200); add(6); D("Фото").click(); until(pg,lambda:cnt()==n0+6,3000); ck(cnt()==n0+6,"back from another section")
    # sent to the NAS
    p=copy.deepcopy(M.PHOTOS[0]); p.update(id=900001,filename="PXL_6.jpg",filesize=3000006); s0=on(); run=dict(BK,on=True,running=True,done=0,total=1,sent=0,allowed=True); ev("backup",run); ck(T("Автозагрузка: 0 из 1").count()==1,"the bar of the backup"); M.PHOTOS.insert(0,p); BK.update(sent=1,running=False,on=True); ev("backup",dict(BK)); until(pg,lambda:on()==s0-1,3000); ck(on()==s0-1 and cnt()==n0+6,"after sending the sign goes away, the picture stays: %s %s"%(s0,on()))
    ev("backup",dict(run,total=0,sent=1)); ck(pg.locator(".bk").count()==0,"a check that found nothing shows nothing"); ev("backup",dict(BK))
    # deleted on the phone
    PHN.pop(0); PHN.pop(0); fire(); until(pg,lambda:cnt()==n0+5,3000); ck(cnt()==n0+5,"deleted on the phone, gone here")
    E("void liveSheet()"); W(300); pg.screenshot(path="/tmp/s/fd2.png"); st["calls"].clear(); B("Показать пример").click(); W(200); ck(any(m=="liveDemo" for m,_ in st["calls"]),"example of the island"); ck(not errs,f"no script errors {errs[:2]}")
main(go)
