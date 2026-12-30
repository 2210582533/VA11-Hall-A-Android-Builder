# VA11 Hall-A Android Builder

使用自己的 Windows Steam 游戏文件，在 Windows 本机为 ARM64 Android 手机生成独立安装包。非官方项目。仓库不提供游戏内容、运行器二进制、安装包或签名密钥。

**换电脑继续开发**请先看 [交接文档](HANDOFF.md) 和 [待办与验收](ROADMAP.md)。如需覆盖安装，请先恢复原签名文件。

## 本地构建

1. 准备 Python 3.10+、JDK 17、Android SDK Platform 36 和 Build Tools 36.1.0。
2. 从 [Butterscotch porthub-7](https://github.com/PepePondo/Butterscotch/releases/tag/porthub-7) 下载 butterscotch-porthub.apk，改名为 runner.apk 放到仓库根目录。脚本仅支持该版本。
3. 在仓库根目录打开 PowerShell，按实际位置修改示例路径。游戏目录需包含 data.win、options.ini、scripts、sounds 和 answer。

~~~powershell
$env:ANDROID_HOME = 'D:\Android\Sdk'
$env:JAVA_HOME_LOCAL = 'D:\Java\jdk-17'
python .\pack.py 'D:\SteamLibrary\steamapps\common\VA-11 HALL-A'
~~~

4. 输出为 VA11.apk。首次构建会生成 local.p12 和 local.pass，妥善保管。连接已授权的手机后可执行以下命令。

~~~powershell
& "$env:ANDROID_HOME\platform-tools\adb.exe" -d install -r .\VA11.apk
~~~

启动后点左上角「操作」可选择原版或触屏优化。优化模式仍在测试，出现误触请切回原版。游戏数据首次启动时释放到应用私有目录，卸载会删除本地存档。

## 来源与许可

工具代码采用 [GNU AGPL v3](LICENSE)。运行器来自 [PepePondo/Butterscotch 固定提交](https://github.com/PepePondo/Butterscotch/tree/0dcb78388e4131d7f16509eaa0c52d935c8e22bf)。工具修改本地运行器的启动入口、应用标识、权限及资源布局，并加入 Java 启动和输入适配代码。游戏素材归原权利人所有，不在本项目许可范围内。请仅分享工具源码。

## 崩溃排查

从「操作 → 崩溃日志」查看最近 10 条本地报告。「查看示例」仅预览格式，不写入历史。报告可复制或通过系统分享菜单导出。分享前请检查日志中的文件路径和游戏内容。

应用启动后记录未捕获的 Java 异常，并在下次从桌面启动时尝试展示。Android 11 及以上还会检查上次进程的系统退出记录，区分原生崩溃、应用无响应和低内存终止。系统记录不可用或应用在诊断初始化之前退出时，可能没有报告。原生信号和最近操作仅用于排查，不保证定位到具体函数。
