# 换机开发交接

## 从这里接手

先看 [验收清单](ROADMAP.md)。调酒按钮已修复，原料拖动时序保持原样。下一步建议验证崩溃后的启动提示和人物区跨场景表现。发布工具和免安装 EXE 暂缓。

| 提交 | 已实现 | 验证边界 |
|---|---|---|
| [492aea4](https://github.com/2210582533/VA11-Hall-A-Android-Builder/commit/492aea454c8663a83b0a136c59d176bcf897ad02) | 人物区触点跟随、空格推进、操作按钮安全边距 | 开场对话和模式切换已测，完整 20 次连续点击和反向横屏待测 |
| [37c14d4](https://github.com/2210582533/VA11-Hall-A-Android-Builder/commit/37c14d47ca08d45f9a562215b4d4cc1afe2b6576) | 本地崩溃报告、启动提示、历史记录、复制与导出 | 已测示例界面及历史保留逻辑，真实异常重启链路待测 |

## 调酒按钮回归

旧版在冰块亮起后直接点调和，会取消加冰。优化模式现在通过橙色重置按钮识别调酒面板。加冰、陈化、重置和调和区域先移动指针，松手且定位满 85 ms 后才按下，72 ms 后释放。原版模式仍使用原始输入。

真我 Neo8 实测，陈化可单击开关，重置可清空摇酒壶。加入 6 份 Adelhyde、1 份 Powdered Delta、1 份 Flanergide、2 份 Karmotrine，单击加冰，直接点调和，等摇酒壶剧烈晃动再停止。冰块保持亮起，出杯显示 Moonblast。其他机型仍需验证面板识别和点击时序。

## 换机与覆盖安装

1. 克隆 main，确认根目录有 BootActivity.java、CrashReports.java 和 pack.py。无需复制旧机器的 build 或 source 目录。
2. 先读 [协作约定](AGENTS.md) 与 [构建说明](README.md)。仅编译新包不需要连接手机。
3. **要更新原手机上的独立版，必须在首次构建前用安全渠道从旧电脑带走 local.p12 与 local.pass，原样放在新仓库根目录。** 两者均未上传。丢失时不要卸载旧版或清空数据。新密钥无法覆盖原签名。同一应用 ID 下也不要混用不同构建者的密钥。
4. 按 [README](README.md) 准备工具链、自己的游戏目录及固定版运行器。请显式设置两个环境变量。脚本的默认值是旧开发环境路径。
5. 覆盖安装会结束游戏进程，请先保存进度。构建后可比对新旧 APK 的签名证书 SHA-256，再用 install -r 覆盖。出现签名不匹配就停止更新并核实备份。

~~~powershell
& "$env:ANDROID_HOME\build-tools\36.1.0\apksigner.bat" verify --print-certs .\VA11.apk
& "$env:ANDROID_HOME\platform-tools\adb.exe" -d shell am start -n net.perfectdreams.butterscotch.va11app/net.perfectdreams.butterscotch.android.BootActivity
~~~

## 现有实现

- pack.py 固定校验 porthub-7 的 SHA-256。通过 javac、D8 生成 classes2.dex，修改二进制清单和标签，保留 ARM64 库，将本地数据打入 assets/local.zip，最后对齐、签名和校验。不要用 python -O 跳过断言。升级运行器前复查清单、等长替换、DEX 名称及布局协议。
- BootActivity.java 首次解压到 files/bundle，标记 files/ready1 后复用 PortHubLaunchActivity。存档在应用私有 files/Saves。普通覆盖安装保留标记，因此不会刷新已解压资源。独立版与原测试版存档分开。

### 输入与界面

- BootActivity.Touch 代理 Window.Callback。优化模式下，人物区短触通过运行器队列更新真实指针位置，再发送空格键码 32，约 65 ms 后释放。多指、超出移动阈值或取消时不推进，失焦时释放按键。原版模式保留原始输入。
- 上游 KeyboardRouter 会检查物理键盘。当前通过反射访问 porthub-7 的输入队列，依赖混淆字段 z、n、方法 x 和事件类 ak、yj。更换运行器时需重新核对。若优化点击失效，先检查 Logcat 的 VAInput 标签。
- sample() 每约 240 ms 采样一次 620×284 画面，dialogue() 使用采样结果，通过酒吧标志、暗色对话框、文字或提示箭头判断，并排除打开的指南。识别仍可能受画面变化影响。
- 「操作」按钮独立接收手势，点击范围 48dp。上边距为安全区加 24dp，左边距取 24dp 与安全区加 4dp 中较大值。模式保存在 controls/optimized。
- 调酒仍先模拟点击，约 105 ms 后重新按下拖动。新增的操作记录不改变拖动时序。上游测试版曾通过先点击再拖动调出 Sugar Rush，独立版直接拖动尚未完整验收。

### 崩溃排查

- CrashReports.java 在启动时安装 Java 未捕获异常处理器，先检查上一进程，再加载游戏。Android 11 及以上按进程、时间筛选系统退出记录。未捕获 Java 异常会先写入 pending.txt，启动资源加载失败则单独记录。
- 在运行器清理 latest.log 前，尝试附上末尾 8 KiB。报告位于应用私有 noBackupFilesDir/reports，保留最近 10 条。打开「操作 → 崩溃日志」查看。示例不写入历史，导出会打开系统分享菜单。不要将未脱敏的报告提交到公开仓库。
- 在真我 Neo8（Android 16、ARM64、2354×1080）验证了覆盖安装、正常启动、日志空状态和示例详情。桌面模拟 12 条记录验证了最新 10 条排序、中文和嵌套异常。系统可能不提供退出信息，原生信号和最后一次操作都不能单独证明根因。

## 新会话起点

请阅读 AGENTS.md、README.md、HANDOFF.md 和 ROADMAP.md。先核对分支、工具链和签名文件是否齐全，不输出密钥内容。优先提出未完成的 P0 验收方案。异常测试使用隔离测试包，避免影响正式存档。
