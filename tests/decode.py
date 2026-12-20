from pathlib import Path
import cv2 as cv, numpy as np
from zipfile import ZipFile
with ZipFile("build/ScreenQR-0.5.0.apk") as apk:
    assert apk.testzip() is None
    assert apk.read('assets/xposed_init').strip()==b'io.screenqr.virtualcamera.CameraHook'
    assert b'Lio/screenqr/virtualcamera/CameraHook;' in apk.read('classes.dex')
    assert apk.read("assets/check.png")==Path("assets/check.png").read_bytes()
    assert all(not s.endswith(('keystore','.java')) for s in apk.namelist())
    dex=apk.read('classes.dex')
    assert b"com.tencent.mobileqq" not in dex
    assert all(k in dex for k in [b'AppChooser;',b'DirectReceiver;',b'Destination;',b'setPackage',b'getSentFromPackage'])
    code=cv.imdecode(np.frombuffer(apk.read("assets/url.png"),np.uint8),0)
    for r in range(4):
        assert cv.QRCodeDetector().detectAndDecode(np.rot90(code,r).copy())[0]=="https://www.qq.com/"
    print("PASS: APK structure, routing, URL QR")
for name in ["nv21", "plane1", "plane2"]:
    data=np.fromfile("build/tests/"+name+".bin",dtype=np.uint8)
    image=data[:1280*720].reshape(720,1280)
    for r in range(4):
        value=cv.QRCodeDetector().detectAndDecode(np.rot90(image,r).copy())[0]
        assert value=="ScreenQR-TEST-02",(name,r,value)
    print(name,"PASS: 0/90/180/270 degrees")
