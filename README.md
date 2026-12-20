# ScreenQR 0.5.0

## 在 Android 16 上使用

1. 覆盖安装。在 LSPosed 中启用模块并勾选要测试的应用，每次新加作用域或更新模块后强制停止目标应用再打开。不要选择系统框架。
2. 在 ScreenQR 点「选择已安装应用」，按名称或包名搜索，也可以手动输入一个包名。确认应用名称和包名，尤其注意同名应用。上版只设置了一个包名时沿用该选择，原有多目标配置会重置，请重新选择。
3. 选择本地图片、5 秒冻结截图或载入网址测试码，确认预览。测试码内容是 https://www.qq.com/ ，会替换当前图片。首次冻结需要 KernelSU 授权，授权后再切换到二维码页面。打开「启用图像替换」，如需可见画面也打开实验预览。
4. 点击「打开目标应用」。先打开一次扫码页让相机子进程启动，然后通过最近任务返回 ScreenQR。点击直送按钮，收到解码回执后返回扫码页。如需重新绑定预览，退出扫码页再进入。发送后不要强停应用。
5. 直送图片在收到它的进程中优先使用两分钟，到期后恢复普通读图。只有模块开关关闭才能停止普通读取。换图或修改预览后请重新发送。切换目标时模块会关闭开关，撤销先前的普通读图授权并尝试通知旧进程清除缓存。测试完请关闭替换、退出相机页面，必要时在 LSPosed 取消作用域并重启目标进程。

## 兼容范围和排查

直送需要 Android 14 以上及兼容 Xposed API 82 的 LSPosed。列表显示当前用户可查询的启用应用，排除本模块、系统框架和 System UI。跨用户与应用分身未验证。一次只发给选中的包，包括它已注册的进程。模块不申请联网权限，但目标应用可读取当前整张图片，发送前请裁去无关内容。直送最长边 1440 像素，超过 112 KiB 会尝试压缩。停止替换不能撤回对方已保存的内容。

- 没有回执时检查 LSPosed 作用域、进程是否重启、后台进程是否存活。系统冻结、原生进程、进程切换或非标准相机接口都可能影响结果。
- 回执只表示目标进程解码了图片。可在扫码界面查看相机 PID，与回执和日志比较。多进程应用的扫码进程可能晚于主进程启动。
- Camera1 支持 NV21 和 YV12。Camera2 处理 ImageReader 的 YUV_420_888 Java 平面。实验预览支持 Camera1 和 Android 16 部分标准 Camera2 会话。原生、硬件缓冲区、定制渲染等路径不保证可用。物理摄像头仍需工作。作用域中的其他相机功能也可能受影响，黑屏时关闭实验预览并重启目标应用。
- Root 仅用于冻结截图和手动日志。管理页可手动查看目标应用的模块日志。测试图若显示但不能识别，先试目标应用明确支持的普通二维码。

## 构建和测试

Windows PowerShell、Android SDK platform 34、build-tools 36.1.0、JDK 17+、Xposed API 82 JAR。源码不含签名密钥。自编译产生的开发签名无法直接覆盖分发包。测试需要 JDK bin 加入 PATH，以及 Python、NumPy、OpenCV。

    .\build.ps1 -Sdk "C:\Android\Sdk" -JavaHome "C:\Java\jdk-23" -XposedJar "C:\path\api-82.jar"
    New-Item -ItemType Directory -Force build\tests
    javac -encoding UTF-8 -d build\tests src\io\screenqr\virtualcamera\FrameLayout.java src\io\screenqr\virtualcamera\Destination.java tests\LayoutTest.java tests\DestinationTest.java
    java -cp build\tests io.screenqr.virtualcamera.DestinationTest
    java "-Djava.awt.headless=true" -cp build\tests io.screenqr.virtualcamera.LayoutTest
    python tests\decode.py

桌面测试覆盖包名和进程名匹配、帧格式、APK 结构和二维码解码。尚未在手机上验证新版跨应用广播、预览或扫码。
