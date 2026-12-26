"""Page test of 7.6: the photo backup sheet."""
src=open('test/run_new.py',encoding='utf-8').read(); exec(compile(src[:src.index('def go(pg')],'run_new.py','exec'))
def go(pg,ck,W,T,B,D,back,ev,shot,errs):
    login(pg); E=pg.evaluate; E("mem.set('skin','ice');theme();draw();backupSheet()"); sh=lambda:pg.locator(".sh").last; sh().wait_for(); sw=lambda n:sh().locator(".sw",has_text=n).locator("input")
    ck(not sw("Всегда в фоне").is_checked(),"off by default"); B("Включить").click(); until(pg,lambda:BK["on"],2000); until(pg,lambda:"Снять ограничение" in sh().inner_text(),2000); ck("Снять ограничение" in sh().inner_text(),"battery saving is mentioned"); pg.screenshot(path="/tmp/s/ph1.png")
    sw("Всегда в фоне").click(); until(pg,lambda:BK["always"] and BK["exempt"],2000); ck(BK["always"] and BK["exempt"],"always in the background asks to lift the limit"); E("document.dispatchEvent(new Event('visibilitychange'))"); until(pg,lambda:"Снять ограничение" not in sh().inner_text(),2000); ck("Снять ограничение" not in sh().inner_text() and sw("Всегда в фоне").is_checked(),"back from the settings the warning is gone")
    sw("Только по Wi-Fi").click(); until(pg,lambda:not BK["wifi"],2000); ck(BK["always"] and not BK["wifi"],"the other choices stay"); pg.screenshot(path="/tmp/s/ph2.png"); ck(not errs,f"no script errors {errs[:2]}")
main(go)
