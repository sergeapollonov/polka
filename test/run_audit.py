"""Faults found by the audit of 24 December 2026, each reproduced on the page. Shares the harness of run_ui.py."""
import re,sys
src=open('test/run_ui.py',encoding='utf-8').read(); src=src[:src.index('    pg.goto("https://polka.local/index.html"); shot("01login")')]
src=src.replace('def main():','def main(go):',1)+'    go(pg,ck,W,T,B,D,back,ev,shot,errs)\n'
exec(compile(src,'run_ui.py','exec'))
def login(pg,W):
    pg.goto("https://polka.local/index.html"); pg.get_by_role("button",name="Ввести адрес").click(); pg.get_by_label("Адрес NAS").fill("192.168.1.10"); pg.get_by_label("Логин DSM").fill("u"); pg.get_by_label("Пароль").fill("p&ss=ё"); pg.get_by_role("button",name="Войти").click(); pg.get_by_role("button",name="Доверять").click(); pg.locator(".dock").wait_for(); pg.locator(".sh",has_text="Что ещё можно настроить").wait_for(); pg.evaluate("closeAll()"); pg.wait_for_timeout(250)
PAGE=dict(id="p1.jpg",w=600,h=800,corners=[.1,.1,.9,.1,.9,.9,.1,.9])
def safe(pg,js): # a page that hangs must fail the test, not the run
    try: pg.evaluate("setTimeout(()=>{"+js+"},0)"); pg.wait_for_timeout(700); pg.evaluate("1"); return True
    except Exception as e: return False
def go(pg,ck,W,T,B,D,back,ev,shot,errs):
    login(pg,W)
    # the picker was closed without a choice, then other files arrive
    pg.evaluate("void addAny()"); W(200); B("Торрент-файл").click(); W(200); ev("picknone",None)
    st["calls"].clear(); D("Файлы").click(); W(300); pg.evaluate("go('/Документы')"); W(400); B("Загрузить").click(); W(200); B("Документы и любые файлы").click(); W(200); ev("picked",PH[1:3]); W(500)
    ck(not any(m=="torrent" for m,a in st["calls"]) and T("К загрузке").count()==1,"files picked after a cancelled torrent go to the folder, not to Download Station"); back(); W(200)
    # tap on a notification with a page open
    pg.evaluate("dsmHome()"); W(300); ev("tab","transfers"); W(300); ck(pg.locator(".spage").count()==0,"a tapped notification shows its section, not the page above it");
    pg.set_viewport_size({"width":1280,"height":800}); W(300); ev("scanPage",PAGE); W(400); ck(safe(pg,"tab('photos')"),"switching the section with unsaved scans does not hang"); shot("a1scan"); ck(T("Закрыть без сохранения?").count()==1 and pg.evaluate("S.tab")!="photos","it asks about the scans first"); B("Отмена").click(); W(300); ck(pg.evaluate("Z.pages.length")==1 and pg.locator(".scan").count()==1,"the scans are still there")
    ck(safe(pg,"EV.shared("+json.dumps(PH[1:2])+")"),"files shared while scanning do not hang either"); pg.locator(".shade .btn.del").click(); W(400); ck(pg.locator(".scan").count()==0 and T("К загрузке").count()==1,"and are waiting behind the question"); back(); W(300)
    pg.set_viewport_size({"width":412,"height":892}); W(300)
    # Photos picker closed, then a file shared from another app
    D("Фото").click(); W(600); pg.evaluate("photoPick()"); W(100); ev("shared",PH[1:2]); W(400); ck(pg.evaluate("S.up&&!S.up.space"),"a shared document does not go to Photos after a cancelled picker"); pg.evaluate("closeAll();S.up=null;draw()"); W(300)
    # names
    ck(pg.evaluate("""plan({off:new Set(),policy:'over',dest:'/d',space:'',have:new Map([['',new Set(['a.jpg','a (1).jpg'])]]),items:[{id:1,rel:'',name:'a.jpg'},{id:2,rel:'',name:'a.jpg'}]}).map(x=>x.name).join()""")=="a.jpg,a (2).jpg","replacing: the second file of that name does not overwrite a third one")
    # the network blinks while the NAS is copying
    pg.evaluate("""void(()=>{let k=0;const o=polkaNative.call;polkaNative.call=(i,m,a)=>{if(m==='api'&&a.includes('CopyMove')&&a.includes('status')&&k++<2)return setTimeout(()=>__polka.res(i,false,'net'),5);o(i,m,a)};window.tk=null;task('CopyMove',3,{path:['/Документы/Файл 2.txt'],dest_folder_path:J('/backup'),overwrite:false,remove_src:false},'x').then(r=>window.tk=r,e=>window.tk='E'+e)})()"""); W(5500); ck(pg.evaluate("window.tk")==True,"copying on the NAS survives a break of the line")
    # QuickConnect
    ck(pg.evaluate("['mynas','https://MyNas.quickconnect.to/','quickconnect.to/mynas','192.168.1.5','nas.example.ru','nas:5001','localhost',''].map(quickId).join()")=="mynas,MyNas,mynas,,,,,","QuickConnect IDs are told from addresses")
    D("NAS").click(); W(500); B("Настройки").click(); W(200); shot("a2set"); B("Запасной путь").click(); W(400); shot("a3quick"); ck(pg.get_by_label("QuickConnect ID").input_value()!="","the ID is taken from DSM: "+pg.get_by_label("QuickConnect ID").input_value())
    st["quick"]="quick:noid"; B("Проверить и включить").click(); W(300); shot("a4quickbad"); ck(T("не знает такого ID").count()==1,"unknown ID explained"); st["quick"]=""; B("Проверить и включить").click(); W(400); ck(T("только через ретранслятор").count()==1,"found, relay warned about"); ev("route","relay"); W(300); shot("a5relay"); ck(T("ретранслятор Synology").count()==1,"the way in use is shown"); ev("route","main")
    ck(pg.evaluate("outside('https://mynas.de5.quickconnect.to/sharing/abc')")=="https://192.168.1.10:5001/sharing/abc","a link made over the relay is given with the main address")
    pg.evaluate("drawLogin('',{url:'',user:'u',pass:'p&ss=ё',otp:null,keep:true})"); W(200); pg.get_by_label("Адрес NAS").fill("mynas"); shot("a6login"); st["calls"].clear(); B("Войти").click(); W(600); l=[a["url"] for m,a in st["calls"] if m=="login"]; ck(l==["https://mynas.quickconnect.to"],"sign-in by the ID: %s"%l)
    print("errors:",errs)
main(go)
