"""Deterministic UI + GPS + real Android HTTP stack; optional genuinely paired Wear OS.

For hosted CI a single phone emulator is required. For pair acceptance provide two
pre-paired emulator serials (Android Studio Pairing Assistant), matching APKs.
The test never mocks a Wearable node or writes watch UI data.
"""
import argparse, contextlib, http.server, json, math, pathlib, re, subprocess
import threading, time, traceback, xml.etree.ElementTree as ET

PKG="vn.ridenav.app"
PHONE=PKG+"/vn.ridenav.phone.MainActivity"
WATCH=PKG+"/vn.ridenav.watch.WatchActivity"
START=(10.7769,106.7009)
MID=(10.7778,106.7009)
END=(10.7787,106.7009)
OFF=(10.7778,106.7022)
ENDPOINT="http://10.0.2.2:8765/route"

def require(ok,message):
    if not ok: raise AssertionError(message)

def encode(points):
    result=[]; prev=[0,0]
    for point in points:
        for i,value in enumerate(point):
            n=round(value*1e6); d=n-prev[i]; prev[i]=n
            v=~(d<<1) if d<0 else d<<1
            while v>=32:
                result.append(chr(((v&31)|32)+63))
                v >>= 5
            result.append(chr(v+63))
    return "".join(result)

class Fixture(http.server.ThreadingHTTPServer):
    daemon_threads=True
    def __init__(self):
        super().__init__(("127.0.0.1",8765), Handler)
        self.history=[]; self.fail=False

class Handler(http.server.BaseHTTPRequestHandler):
    def do_POST(self):
        try:
            req=json.loads(self.rfile.read(int(self.headers["Content-Length"])))
            require(self.path=="/route","wrong route path")
            a,b=req["locations"]
            start=(a["lat"],a["lon"]); end=(b["lat"],b["lon"])
            require(req["costing"]=="motor_scooter","incorrect travel mode")
            self.server.history.append({"start":start,"end":end,"failure":self.server.fail})
            if self.server.fail:
                self.send_error(503); return
            mid=tuple((x+y)/2 for x,y in zip(start,end))
            text="QA_REROUTE" if abs(start[1]-START[1])>.0005 else "QA_TURN"
            body={"trip":{"summary":{"time":120},"legs":[{"shape":encode([start,mid,end]),"maneuvers":[{"begin_shape_index":0,"instruction":"QA_START"},{"begin_shape_index":1,"instruction":text},{"begin_shape_index":2,"instruction":"QA_FINISH"}]}]}}
            data=json.dumps(body).encode()
            self.send_response(200);self.send_header("Content-Type","application/json");self.send_header("Content-Length",str(len(data)));self.end_headers();self.wfile.write(data)
        except Exception as e:
            self.send_error(400,str(e))
    def log_message(self,*args): pass

class Device:
    def __init__(self,serial): self.serial=serial
    def adb(self,*args,binary=False,check=True,timeout=45):
        p=subprocess.run(["adb","-s",self.serial,*args],capture_output=True,timeout=timeout)
        if check and p.returncode: raise RuntimeError(f"{self.serial} {args}: {p.stderr.decode(errors='replace')}")
        return p.stdout if binary else p.stdout.decode(errors="replace").strip()
    def ui(self):
        self.adb("shell","uiautomator","dump","/sdcard/ridenav-e2e.xml",timeout=20)
        raw=self.adb("shell","cat","/sdcard/ridenav-e2e.xml")
        return ET.fromstring(raw),raw
    def wait(self, predicate, description, timeout=45):
        deadline=time.monotonic()+timeout
        while time.monotonic()<deadline:
            try:
                tree,_=self.ui()
                for node in tree.iter("node"):
                    if node.get("package")==PKG and predicate(node): return node
            except (RuntimeError,ET.ParseError,subprocess.TimeoutExpired): pass
            time.sleep(.5)
        raise AssertionError(self.serial+" UI not found: "+description)
    def label(self, text, timeout=45):
        return self.wait(lambda n:n.get("text","").casefold()==text.casefold(),text,timeout)
    def contains(self, text, timeout=45):
        return self.wait(lambda n:text.casefold() in n.get("text","").casefold(),text,timeout)
    def click(self,node):
        b=list(map(int,re.findall(r"\d+",node.get("bounds",""))))
        require(len(b)==4 and b[2]>b[0] and b[3]>b[1],"invalid bounds")
        self.adb("shell","input","tap",str((b[0]+b[2])//2),str((b[1]+b[3])//2))
    def start(self,activity,*args):
        r=self.adb("shell","am","start","-W","-n",activity,*args)
        require("Status: ok" in r and "Error" not in r,r)
    def capture(self,out,name):
        png=self.adb("exec-out","screencap","-p",binary=True)
        require(png.startswith(b"\x89PNG\r\n\x1a\n"),"invalid screenshot")
        (out/(name+".png")).write_bytes(png)
        _,raw=self.ui(); (out/(name+".xml")).write_text(raw,encoding="utf8")
    def install(self,apk):
        require("Success" in self.adb("install","-r","-g",apk,timeout=120),"install failed")
        self.adb("shell","settings","put","system","screen_off_timeout","600000")
        self.adb("shell","input","keyevent","KEYCODE_WAKEUP")
        self.adb("shell","wm","dismiss-keyguard",check=False)
        self.adb("logcat","-c")

class GPS:
    def __init__(self,device):
        self.device=device;self.point=START;self.done=threading.Event();self.errors=[]
        self.thread=threading.Thread(target=self.run,daemon=True)
    def run(self):
        while not self.done.is_set():
            try:
                a,b=self.point
                require("OK" in self.device.adb("emu","geo","fix",str(b),str(a)),"GPS injection rejected")
            except Exception as e: self.errors.append(str(e))
            self.done.wait(1)
    def __enter__(self): self.thread.start();return self
    def __exit__(self,*_): self.done.set();self.thread.join(10)

def serial_default():
    raw=subprocess.check_output(["adb","devices"],text=True)
    devices=[l.split()[0] for l in raw.splitlines() if l.endswith("\tdevice")]
    require(len(devices)==1,"Specify --phone-serial when multiple devices are present")
    return devices[0]

def wait_until(fn,desc,timeout=60):
    end=time.monotonic()+timeout
    while time.monotonic()<end:
        if fn(): return
        time.sleep(1)
    raise AssertionError(desc)

def run(args):
    out=pathlib.Path(args.out);out.mkdir(parents=True,exist_ok=True)
    phone=Device(args.phone_serial or serial_default())
    watch=Device(args.watch_serial) if args.watch_serial else None
    require(bool(watch)==bool(args.watch_apk),"Specify both watch serial and APK")
    checks=[]; server=Fixture()
    threading.Thread(target=server.serve_forever,daemon=True).start()
    def ok(name,detail=""):
        checks.append({"check":name,"status":"PASS","detail":detail})
        print("PASS",name,detail,flush=True)
    def network(enabled):
        for radio in ("wifi","data"):
            phone.adb("shell","svc",radio,"enable" if enabled else "disable")
        wait_until(lambda: ("Active default network: none" not in phone.adb("shell","dumpsys","connectivity") if enabled else "Active default network: none" in phone.adb("shell","dumpsys","connectivity")),"Android default network did not reach expected state",45)
    try:
        phone.install(args.phone_apk)
        phone.adb("shell","am","force-stop",PKG)
        # Seed only the debug app's routing endpoint, leaving real navigation code in use.
        xml='<?xml version="1.0" encoding="utf-8"?><map><string name="server">'+ENDPOINT+'</string></map>'
        cmd="mkdir -p shared_prefs && printf '%s' '"+xml+"' > shared_prefs/settings.xml"
        # run-as shell command is passed as a single escaped shell argument.
        import shlex
        phone.adb("shell","run-as",PKG,"sh","-c",shlex.quote(cmd))
        phone.start(PHONE,"-a","android.intent.action.SEND","-t","text/plain","--es","android.intent.extra.TEXT",f"{END[0]},{END[1]}")
        if watch:
            require(phone.serial!=watch.serial,"phone and watch must be different devices")
            watch.install(args.watch_apk)
            require("android.hardware.type.watch" in watch.adb("shell","pm","list","features"),"not a watch")
            watch.adb("shell","dumpsys","battery","unplug")
            watch.adb("shell","dumpsys","battery","set","level","85")
            watch.start(WATCH)
            phone.contains("thiết bị kết nối",60)
            ok("Wear OS connected node reported by phone", "requires actual pairing")
        with GPS(phone) as gps:
            time.sleep(4)
            # Network failure before route planning: keep fixture online and require zero requests.
            network(False)
            phone.click(phone.label("Tìm đường"))
            try:
                phone.contains("Không tìm được tuyến",12)
            except AssertionError:
                phone.click(phone.label("Tìm đường"))
                phone.contains("Không tìm được tuyến",30)
            phone.contains("Không có kết nối mạng")
            require(not server.history,"offline planning reached server")
            require(phone.label("Bắt đầu").get("enabled")=="false","offline route start enabled")
            phone.capture(out,"01-offline-plan")
            ok("offline initial route blocked", "Wi-Fi/data off, no active Android default network, zero server calls")
            network(True)
            phone.click(phone.label("Tìm đường"))
            phone.wait(lambda n:n.get("text","").casefold()=="bắt đầu" and n.get("enabled")=="true","route ready",60)
            require(len(server.history)==1 and not server.history[0]["failure"],"expected one successful request")
            require(abs(server.history[0]["start"][0]-START[0])<.0003 and abs(server.history[0]["start"][1]-START[1])<.0003,"app did not use injected GPS origin")
            phone.capture(out,"02-route")
            ok("network restore and GPS route planning")
            phone.click(phone.label("Bắt đầu"))
            phone.contains("QA_TURN",45)
            if watch:
                watch.contains("QA_TURN",45)
                watch.capture(out,"03-paired-watch-turn")
                ok("real Data Layer guidance received on watch")
            # Move along planned line. GPS must be consumed by service and next instruction change.
            gps.point=MID
            phone.contains("QA_FINISH",45)
            phone.capture(out,"04-progress")
            ok("on-route maneuver advance")
            # Keep cached route guidance when Android has no active network.
            network(False)
            phone.contains("QA_FINISH",45)
            gps.point=(10.7780,106.7009)
            time.sleep(4)
            phone.contains("QA_FINISH",30)
            require(len(server.history)==1,"unexpected routing request while offline on route")
            phone.capture(out,"04b-offline-active")
            ok("active route retained during Android network loss")
            # Move off route while completely offline and require failed reroute without HTTP.
            gps.point=OFF
            phone.contains("Không thể tính lại đường",75)
            require(len(server.history)==1,"offline reroute reached server")
            phone.capture(out,"04c-offline-reroute")
            ok("offline reroute blocked without losing active navigation")
            # Restore Android networking, then test a separate server outage.
            server.fail=True
            network(True)
            # Test reroute outage with real HTTP 503 (separate from Android offline test).
            server.fail=True; gps.point=OFF
            phone.contains("Không thể tính lại đường",75)
            wait_until(lambda:any(x["failure"] for x in server.history),"No reroute HTTP request reached fixture")
            phone.capture(out,"05-reroute-outage")
            ok("off-route reroute failure surfaced; service retained")
            server.fail=False
            wait_until(lambda:len([x for x in server.history if not x["failure"]])>=2,"reroute did not recover",90)
            phone.contains("QA_REROUTE",45)
            phone.capture(out,"06-reroute-recovered")
            ok("automatic reroute recovery")
            # Background navigation and GPS continues.
            phone.adb("shell","input","keyevent","KEYCODE_HOME")
            require("NavService" in phone.adb("shell","dumpsys","activity","services",PKG),"navigation service missing")
            gps.point=tuple((x+y)/2 for x,y in zip(OFF,END))
            time.sleep(5)
            phone.start(PHONE)
            phone.contains("QA_FINISH",45)
            ok("foreground-service navigation continues during Home")
            # Arrival. Do not claim real travel, this is a synthetic itinerary.
            gps.point=END
            phone.label("Đã đến nơi",60)
            phone.capture(out,"07-arrival")
            ok("arrival recognized and displayed")
            if watch:
                watch.label("Đã đến nơi",45)
                watch.capture(out,"08-paired-watch-arrival")
                ok("arrival forwarded over real Data Layer")
                # Start a fresh route and issue remote stop.
                gps.point=START
                time.sleep(4)
                phone.start(PHONE,"-a","android.intent.action.SEND","-t","text/plain","--es","android.intent.extra.TEXT",f"{END[0]},{END[1]}")
                phone.click(phone.label("Tìm đường"))
                phone.wait(lambda n:n.get("text","").casefold()=="bắt đầu" and n.get("enabled")=="true","new route")
                phone.click(phone.label("Bắt đầu"))
                watch.contains("QA_TURN",45)
                watch.click(watch.label("Dừng"))
                phone.label("Đã dừng",45)
                watch.label("Đã dừng",45)
                watch.capture(out,"09-paired-remote-stop")
                ok("real watch remote stop acknowledged on both apps")
            require(not gps.errors,"GPS injection failed: "+str(gps.errors))
        for d in [phone]+([watch] if watch else []):
            require(PKG not in d.adb("logcat","-d","-b","crash"),"application crash: "+d.serial)
        ok("no app crashes in crash buffer")
    except Exception as e:
        checks.append({"check":"failure","status":"FAIL","detail":str(e)})
        traceback.print_exc(); raise
    finally:
        for d,name in [(phone,"phone"),(watch,"watch")]:
            if d:
                for file,cmd in [("logcat",("logcat","-d","-t","3500")),("connectivity",("shell","dumpsys","connectivity")),("crash",("logcat","-d","-b","crash"))]:
                    with contextlib.suppress(Exception):
                        (out/f"{name}-{file}.txt").write_text(d.adb(*cmd,check=False),encoding="utf8")
                with contextlib.suppress(Exception):d.capture(out,name+"-final")
        with contextlib.suppress(Exception):network(True)
        (out/"results.json").write_text(json.dumps({"checks":checks,"pair_mode":"actual_prepaired" if watch else "NOT_TESTED","fixture_requests":server.history},ensure_ascii=False,indent=2),encoding="utf8")
        server.shutdown();server.server_close()

if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("--phone-apk",required=True);p.add_argument("--phone-serial")
    p.add_argument("--watch-apk");p.add_argument("--watch-serial");p.add_argument("--out",required=True)
    run(p.parse_args())
