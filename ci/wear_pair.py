"""Headless ADB bridge experiment. No unofficial APK downloads, no consent automation."""
import argparse, json, pathlib, re, subprocess, time, uuid, traceback
p=argparse.ArgumentParser()
p.add_argument("--phone",default="emulator-5554")
p.add_argument("--watch",default="emulator-5556")
p.add_argument("--phone-apk",required=True)
p.add_argument("--watch-apk",required=True)
p.add_argument("--out",default="pair-evidence")
p.add_argument("--navigation-e2e",action="store_true",help="Run real paired navigation on the two emulators before removing the bridge")
p.add_argument("--companion-apk",help="Optional locally obtained official companion APK; never upload proprietary APK to public repo")
a=p.parse_args()
out=pathlib.Path(a.out);out.mkdir(parents=True,exist_ok=True)
checks=[]
probe_evidence_saved=False
def adb(s,*args,check=True,timeout=45,binary=False):
    r=subprocess.run(["adb","-s",s,*args],capture_output=True,timeout=timeout)
    if check and r.returncode:raise RuntimeError(f"{s} {args}: {r.stderr.decode(errors='replace')}")
    return r.stdout if binary else r.stdout.decode(errors="replace")
def record(name,status,detail=""):
    checks.append({"check":name,"status":status,"detail":detail});print(status,name,detail,flush=True)
def require(ok,message):
    if not ok:raise AssertionError(message)
def collect():
    for name,s in [("phone",a.phone),("watch",a.watch)]:
        for file,cmd in [("logcat",("logcat","-d","-t","5000")),("wearable",("shell","dumpsys","activity","service","WearableService")),("pair-status",("shell","am","broadcast","-a","com.google.android.gms.wearable.EMULATOR","--es","operation","get-pairing-status")),("focus",("shell","dumpsys","window")),("packages",("shell","pm","list","packages"))]:
            try:(out/f"{name}-{file}.txt").write_text(adb(s,*cmd,check=False),encoding="utf8")
            except Exception:pass
        try:(out/f"{name}.png").write_bytes(adb(s,"exec-out","screencap","-p",binary=True))
        except Exception:pass
try:
    require(a.phone!=a.watch,"Two distinct emulators required")
    for s,apk in [(a.phone,a.phone_apk),(a.watch,a.watch_apk)]:
        require(adb(s,"shell","getprop","sys.boot_completed").strip()=="1","emulator not booted")
        require("Success" in adb(s,"install","-r","-g",apk,timeout=120),"APK install failed")
        adb(s,"shell","settings","put","system","screen_off_timeout","600000")
        adb(s,"shell","input","keyevent","KEYCODE_WAKEUP")
        adb(s,"shell","wm","dismiss-keyguard",check=False)
    require("android.hardware.type.watch" in adb(a.watch,"shell","pm","list","features"),"watch image required")
    record("two booted devices and APK install","PASS")
    adb(a.watch,"shell","dumpsys","battery","unplug")
    adb(a.watch,"shell","dumpsys","battery","set","level","85")
    # Same direction and device port as Android Studio WearPairingManager.
    adb(a.phone,"forward","tcp:5602","tcp:5601")
    adb(a.watch,"reverse","tcp:5601","tcp:5602")
    record("ADB TCP bridge","PASS","bridge only, not paired proof")
    if a.companion_apk:
        require("Success" in adb(a.phone,"install","-r",a.companion_apk,timeout=120),"companion install failed")
    packages=adb(a.phone,"shell","pm","list","packages")
    companions=[x for x in ("com.google.android.apps.wear.companion","com.google.android.wearable.app") if "package:"+x in packages.splitlines()]
    record("companion package availability","PASS" if companions else "BLOCKED",",".join(companions) or "No companion installed; official Play installation may require user setup")
    # Launch an installed companion's emulator activity if available. Never auto-accept legal prompts.
    for package in companions:
        for component in (package+"/.core.application.EmulatorActivity",package+"/.AutomatedSetupActivity"):
            res=adb(a.phone,"shell","am","start","-W","-n",component,check=False)
            if "Status: ok" in res and "Error" not in res:
                record("companion emulator entry","PASS",component);break
    adb(a.watch,"shell","am","broadcast","-a","com.google.android.gms.wearable.EMULATOR","--es","operation","refresh-emulator-connection",check=False)
    time.sleep(8)
    nonce=uuid.uuid4().hex
    for s,role in [(a.watch,"watch"),(a.phone,"phone")]:
        adb(s,"logcat","-c")
        r=adb(s,"shell","am","start","-W","-n","vn.ridenav.app/vn.ridenav.qa.PairProbeActivity","--es","role",role,"--es","nonce",nonce)
        require("Status: ok" in r and "Error" not in r,r)
    end=time.monotonic()+150
    while time.monotonic()<end:
        phone=adb(a.phone,"logcat","-d","-s","RideNavPairQA:I","*:S")
        watch=adb(a.watch,"logcat","-d","-s","RideNavPairQA:I","*:S")
        ack=re.search(r"ACK_RECEIVED "+nonce+r" source=(\S+)",phone)
        data=re.search(r"DATA_RECEIVED "+nonce+r" source=(\S+)",watch)
        phone_nodes=set(re.findall(r"NODE phone (\S+) nearby=",phone))
        watch_nodes=set(re.findall(r"NODE watch (\S+) nearby=",watch))
        if ack and data and ack.group(1) in phone_nodes and data.group(1) in watch_nodes and ack.group(1)!=data.group(1) and "ACK_SENT "+nonce in watch:
            record("mutual NodeClient peer discovery","PASS",f"phone sees {ack.group(1)}; watch sees {data.group(1)}")
            record("actual GMS DataItem phone to watch","PASS",nonce)
            record("actual GMS MessageClient watch to phone","PASS",nonce)
            break
        time.sleep(5)
    else:
        record("real bidirectional Data Layer","FAIL","No fresh nonce round trip; bridge alone is not pairing")
        raise AssertionError("Wear OS Data Layer round trip not verified")
except Exception as e:
    record("pair acceptance","FAIL",str(e));traceback.print_exc();raise
else:
    record("pair acceptance","PASS")
    if a.navigation_e2e:
        # Preserve nonce logcat and screenshots before the navigation test clears logs.
        collect()
        probe_evidence_saved=True
        (out/"probe-results.json").write_text(json.dumps(checks,indent=2),encoding="utf8")
        try:
            require(a.phone.startswith("emulator-") and a.watch.startswith("emulator-"),"GPS fixture requires two emulators")
            subprocess.run(["python3",str(pathlib.Path(__file__).with_name("navigation_e2e.py")),
                "--phone-apk",a.phone_apk,"--phone-serial",a.phone,
                "--watch-apk",a.watch_apk,"--watch-serial",a.watch,
                "--out",str(out/"paired-navigation")],check=True,timeout=900)
        except Exception as e:
            record("paired navigation E2E","FAIL",str(e));raise
        else:
            record("paired navigation E2E","PASS","guidance, arrival, remote stop and phone regression suite")
finally:
    if not probe_evidence_saved:collect()
    (out/"results.json").write_text(json.dumps(checks,indent=2),encoding="utf8")
    for s,args in [(a.phone,("forward","--remove","tcp:5602")),(a.watch,("reverse","--remove","tcp:5601"))]:
        try:adb(s,*args,check=False)
        except Exception:pass
