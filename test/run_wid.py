"""Page test of 7.9: where the buttons of the widget lead."""
src=open('test/run_six.py',encoding='utf-8').read(); exec(compile(src[:src.index('\ndef go(pg')+1],'run_six.py','exec'))
def go(pg,ck,W,T,B,D,back,ev,shot,errs):
    login(pg); D("Фото").click(); W(200); ev("jump",{"k":"up","ask":True}); T("Что загрузить").wait_for(timeout=3000); ck(pg.evaluate("S.tab")=="files","upload opens over Files"); back(); W(100)
    for t in ("photos","notes","files","nas"): ev("tab",t); until(pg,lambda:pg.evaluate("S.tab")==t,1500); ck(pg.evaluate("S.tab")==t,"goes to "+t)
    ck(not errs,f"no script errors {errs[:2]}")
main(go)
