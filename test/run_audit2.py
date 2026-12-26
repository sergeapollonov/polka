"""Faults found by the audit of 5.0, reproduced on the page."""
src=open('test/run_new.py',encoding='utf-8').read(); exec(compile(src[:src.index('def go(pg')],'run_new.py','exec'))
def go(pg,ck,W,T,B,D,back,ev,shot,errs):
    login(pg); W(500)
    gps=lambda sp:len([p for p in M.PHOTOS if "gps" in p["additional"]]); idle=lambda:[W(300) for _ in range(60) if pg.evaluate("G2.busy")]
    # an app started by a shortcut must still have its files
    global handle; old=handle; st["boot"]={"k":"cont","p":"jellyfin","n":"jellyfin"}
    pg.add_init_script("(()=>{const o=polkaNative.call;polkaNative.call=(i,m,a)=>o(i,m,a)})()"); g=globals(); real=g["handle"]
    def h2(p,m,a):
        r=real(p,m,a)
        if m=="boot" and st.get("boot"): r=dict(r,jump=st["boot"])
        return r
    g["handle"]=h2; pg.reload(); W(1500); ck(pg.locator(".spage .clog").count()==1,"started by a container shortcut"); back(); D("Файлы").click(); W(800); ck(pg.locator("#list .dirr").count()>0,"and the files are there afterwards"); st["boot"]=None
    # map: change of the space while it is being read, then leaving half way
    D("Фото").click(); W(500); pg.evaluate("void(()=>{const o=polkaNative.call;polkaNative.call=(i,m,a)=>m==='api'&&a.includes('gps')?setTimeout(()=>o(i,m,a),window.slow||0):o(i,m,a);window.slow=120})()")
    pg.evaluate("F.view='map';draw()"); W(700); pg.evaluate("F.space='SYNO.FotoTeam';photosReload()"); W(300); idle(); W(500); idle(); ck(pg.evaluate("G2.for.endsWith('SYNO.FotoTeam')&&G2.full&&G2.pts.length")==gps(0),"map: the other space is read after a switch half way")
    pg.evaluate("F.space='SYNO.Foto';photosReload()"); W(1500); a=pg.evaluate("G2.got"); D("NAS").click(); W(600); c0=len(M.LOG); D("Фото").click(); W(300); idle(); n=len([x for x in M.LOG[c0:] if x[0]=="SYNO.Foto.Browse.Item"]); ck(pg.evaluate("G2.full&&G2.pts.length")==gps(0) and n<len(M.PHOTOS)/500-1,"map: goes on from where it stopped, %d of %d pages"%(n,len(M.PHOTOS)//500+1))
    pg.evaluate("window.slow=0")
    # old pictures uploaded later are deep in the list
    p=dict(M.PHOTOS[15000],id=777001); p["additional"]=dict(p["additional"],gps={"latitude":1.5,"longitude":1.5}); M.PHOTOS.insert(15001,p); pg.evaluate("photosReload()"); W(500); idle(); ck(pg.evaluate("G2.pts.some(r=>r[0]===777001)"),"map: an old picture uploaded later appears")
    # a deleted picture
    i=pg.evaluate("G2.pts[0][0]"); pg.evaluate("void(async()=>{const r=G2.pts[0];window.ask=async()=>true;})()"); pg.evaluate("void photoDelete([mapPhoto({...G2.pts[0],sp:F.space})]).then(()=>photosReload())"); W(300); pg.locator(".sh .btn.del").click(); W(800); idle(); ck(not pg.evaluate("G2.pts.some(r=>r[0]===%d)"%i),"map: a deleted picture is gone")
    # long lists of music
    pg.evaluate("playList(Array.from({length:2600},(_,i)=>({name:'t'+i+'.mp3',path:'/m/t'+i+'.mp3'})),{path:'/m/t2500.mp3'})"); W(300); ck(st["mus"]["l"][st["mus"]["i"]]["name"]=="t2500.mp3","the tapped track plays in a folder of thousands")
    # deleted folder leaves the favourites
    M.add("/backup/tmp",True); pg.evaluate("favSave([{k:'dir',p:'/backup/tmp',n:'tmp'}]);void doDelete([{path:'/backup/tmp',name:'tmp',dir:true}])"); W(300); pg.locator(".sh .btn.del").click(); W(900); ck(pg.evaluate("favs().length")==0,"a deleted folder leaves the favourites")
    print("errors:",errs)
main(go)
