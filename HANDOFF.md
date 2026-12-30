# 换机开发交接

## 第一次打开仓库

1. 用 GitHub Desktop 克隆 main，确认根目录有 BootActivity.java 和 pack.py。无需复制旧机器的 build 或 source 目录。
2. 先读 [路线图](ROADMAP.md)。本次发布保留现有触摸逻辑，下一步先处理人物区域推进。
3. **要更新原手机上的独立版，必须在首次构建前用安全渠道从旧电脑带走 local.p12 与 local.pass，原样放在新仓库根目录。** 两者均未上传。丢失时不要卸载旧版或清空数据。新密钥无法覆盖原签名。同一应用 ID 下也不要混用不同构建者的密钥。
4. 按 [README](README.md) 准备工具链、自己的游戏目录及固定版运行器。请显式设置两个环境变量。脚本的默认值是旧开发环境路径。
5. 构建后可比对新旧 APK 的签名证书 SHA-256，再用 install -r 覆盖。出现签名不匹配就停止更新并核实备份。

~~~powershell
& "$env:ANDROID_HOME\build-tools\36.1.0\apksigner.bat" verify --print-certs .\VA11.apk
& "$env:ANDROID_HOME\platform-tools\adb.exe" -d shell am start -n net.perfectdreams.butterscotch.va11app/net.perfectdreams.butterscotch.android.BootActivity
~~~

## 现有实现

- pack.py 固定校验 porthub-7 的 SHA-256。通过 javac、D8 生成 classes2.dex，修改二进制清单和标签，保留 ARM64 库，将本地数据打入 assets/local.zip，最后对齐、签名和校验。不要用 python -O 跳过断言。升级运行器前复查清单、等长替换、DEX 名称及布局协议。
- BootActivity.java 首次解压到 files/bundle，标记 files/ready1 后复用 PortHubLaunchActivity。存档在应用私有 files/Saves。普通覆盖安装保留标记，因此不会刷新已解压资源。独立版与原测试版存档分开。
- Touch 代理 Window.Callback。sample 每约 240 ms 采样 620×284 画面，dialogue 依赖三角提示和亮度阈值。当前人物区短触在松手时把点击重定向至约 39% 宽、82% 高的位置。已反馈指针跳动和漏点。
- 原料区命中后先模拟点击，约 105 ms 后重新按下开始拖动。左上角「操作」通过 controls/optimized 保存选择。默认移除摇杆与 Z/X/C，保留菜单、快进。
- 查上游时，从 README 的固定提交查看 src/android/frontend/app/src/main/kotlin/net/perfectdreams/butterscotch/android 下的 GameActivity.kt、ButterscotchDroidRunner.kt、PortHubLaunchActivity.kt 和 src/android/main.c。

## 已验证的边界

真我 Neo8，Android 16，ARM64，横屏 2354×1080。原运行器测试版用先点击再拖动完成 Sugar Rush。独立版验证了签名、安装、语言选择界面、虚拟键移除和模式切换。独立版连续直接拖动、剧情推进可靠性、重启保存、存档覆盖更新及其他机型尚未完整回归。不要把测试版结果当成独立版验收。

## 新会话起点

请先阅读 AGENTS.md、HANDOFF.md 和 ROADMAP.md。只读检查构建环境与现有输入路径，先提出 P0 的实现和测试方案，等确认再改。
