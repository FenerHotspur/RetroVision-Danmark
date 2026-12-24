import subprocess,time,re
def sh(c): return subprocess.run(["adb","shell",c],capture_output=True,text=True).stdout
print(subprocess.run(["adb","install","-r","app/build/outputs/apk/release/app-release.apk"],capture_output=True,text=True).stdout)
for i in range(3):
    sh("am force-stop dk.sefblood.retrovision; logcat -c"); time.sleep(2)
    print("INFO boot",i,re.search(r"TotalTime: \d+",sh("am start -W -n dk.sefblood.retrovision/.MainActivity")).group(0)); time.sleep(8)
    for l in sh("logcat -d -v brief -s RVBOOT").split("\n"):
        if "RVBOOT" in l: print("INFO",l.split("):",1)[-1].strip())
