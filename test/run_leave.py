"""Page test of 7.8: signing out with something unsent, drafts when the memory of the page is full."""
src=open('test/run_six.py',encoding='utf-8').read(); exec(compile(src[:src.index('\ndef go(pg')+1],'run_six.py','exec'))
real8=handle; LV=dict(pairs=0,offline=0,edits=0,transfers=0)
def handle(page,m,a): return (None if LV.get("none") else LV) if m=="leave" else real8(page,m,a)
def go(pg,ck,W,T,B,D,back,ev,shot,errs):
    login(pg); E=pg.evaluate; E("mem.set('skin','ice');theme();draw()"); sh=lambda:pg.locator(".sh").last
    ck(E("leaving('Выйти из NAS?','Выйти')") is True,"nothing to lose: no questions")
    LV.update(pairs=2,edits=1); E("mem.set(nkey('d:77'),{title:'a',html:'b'});window.r=0;void leaving('Выйти из NAS?','Выйти').then(v=>window.r=v?1:2)"); sh().wait_for(); t=sh().inner_text(); print(t); pg.screenshot(path="/tmp/s/lv1.png")
    ck("неотправленные заметки (1)" in t and "папок (2)" in t and "правки файлов (1)" in t,"says what will be lost and what is unfinished"); back(); until(pg,lambda:E("window.r")==2,2000); ck(E("window.r")==2 and E("mem.get(nkey('d:77'),null)") is not None,"going back keeps everything"); E("localStorage.removeItem(nkey('d:77'))")
    LV.update(pairs=0,edits=0); r=E("""()=>{const big='x'.repeat(400000);let i=0;while(mem.set('nc:z:n:'+i,big)&&i<40&&localStorage.getItem('nc:z:n:0'))i++;const a=mem.set(nkey('d:5'),{html:big});return [i,a,!!localStorage.getItem(nkey('d:5'))]}"""); ck(r[0]>5 and r[1] and r[2],"a full memory gives way to a draft %s"%r)
    E("closeAll();Object.keys(localStorage).filter(k=>k.startsWith('nc:')).forEach(k=>localStorage.removeItem(k))"); LV["none"]=1; B("Настройки").click(); B("Выйти").click(); pg.locator(".login").wait_for(); ck(True,"sign out goes through even without an answer")
    ck(E("mem.set('q','y'.repeat(9e6))") is False,"what cannot be kept is not called kept"); ck(not errs,f"no script errors {errs[:2]}")
main(go)
