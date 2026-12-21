# Flyme mback · 免 Root 版

***Flyme*** mback · 免 root 版 —— 在 ColorOS 上还原 ***Flyme*** mback的手感。无需 root、无需 Xposed，基于无障碍服务 + 系统悬浮窗 。

这是一个受魅族 Flyme mBack 启发的非官方 Android 应用。

## 功能

- **轻触返回，长按锁屏**。可调长按时长。Android 13 及以上可将轻触切换为发送 Enter。
- **两种触控区位置**。贴合系统导航栏时可使用系统高度或自定义高度。独立横条可调整上下位置。宽高设置提供可视化预览。
- **跟随导航栏显隐**。开启普通悬浮窗授权后，可监听导航栏显隐，系统导航栏在全屏场景下隐藏时同步隐藏触控区。
- **应用黑名单**。在选中的应用里暂停手势。
- **启动与后台**。可从最近任务隐藏，支持重启后恢复，并提供系统自启动管理与电池优化设置入口。

Android 底部横条手势工具。默认轻触返回，按住 550 毫秒锁屏。Android 13 及以上可将轻触改成向输入框发送 Enter。无需刷机、Root、设备管理员或 ADB 授权。

## 界面与操作演示

首页可查看和切换手势状态。手势、自动隐藏和底部横条的选项集中在「功能」。「设置」包含启动与后台管理，及 GitHub 项目主页和下载入口。

<p>
  <img src="docs/mBack-1.5.1-home-zh.png" width="245" alt="mBack 中文首页">
  <img src="docs/mBack-1.5.1-features-zh.png" width="245" alt="mBack 中文功能页">
  <img src="docs/mBack-1.5.1-settings-zh.png" width="245" alt="mBack 中文设置页">
</p>

[GitHub 发布页](https://github.com/einven/flyme-mback-inspired/releases) · [重要提示截图](docs/mBack-1.5.1-tips-zh.png) · [中文操作演示](https://github.com/einven/flyme-mback-inspired/releases/download/v1.5.1/mBack-1.5.1-demo-zh.mp4)

## 安装与升级

1. 在 Android 9 及以上设备上安装 [mBack-1.5.1.apk](https://github.com/einven/flyme-mback-inspired/releases/download/v1.5.1/mBack-1.5.1.apk)。使用同一签名安装的旧版与预览版可直接覆盖安装，保留原有设置。
2. 打开 mBack。首次使用时点「前往开启」，阅读说明，在系统「无障碍」或「已下载的应用」中打开 mBack 并确认。如果升级后系统关闭了服务，请在这里重新开启。
3. 建议先在系统设置的二级页面试轻触返回。确认知道手机解锁方式后再试长按锁屏。在多行文本框试用回车模式时要留意，部分应用会把回车当作发送或搜索。
4. 「暂停手势」会移除触控区，系统无障碍设置可彻底关闭服务。部分设备对手动安装的应用限制无障碍权限。请先了解权限及来源，参阅 [Android 官方说明](https://support.google.com/android/answer/12623953?hl=zh-Hans)。

## 启动与后台

在 mBack 的「设置」标签找到「启动与后台」。两个开关控制 mBack 自身的行为，自启动管理和电池优化入口打开对应的系统设置。「重要提示」说明如何设置清理白名单和后台恢复。

- **自启动管理** 优先打开厂商的自启动管理或 mBack 权限页。若出现应用列表，请选择 mBack。已加入魅族、小米、华为、荣耀、OPPO、一加、realme、vivo、iQOO 和华硕等机型的候选路径，参考 [AutoStarter](https://github.com/judemanutd/AutoStarter/blob/master/autostarter/src/main/java/com/judemanutd/autostarter/AutoStartPermissionHelper.kt) 与 [Flyme 权限页示例](https://github.com/YougaKing/TamingTask/blob/master/app/src/main/java/youga/tamingtask/taming/IntentWrapper.java)。实际入口取决于系统版本。页面不存在或不允许外部打开时，转到 mBack 应用信息页。也可以在系统设置中搜索「自启动」或「应用启动管理」，部分系统没有独立开关。
- **电池优化** 优先打开[系统电池优化列表](https://developer.android.com/reference/android/provider/Settings#ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)，选择 mBack 即可调整优化状态。系统没有对应列表时会打开本应用电池用量页或应用信息页。返回后刷新状态。

- **从最近任务隐藏** 默认关闭。开启后，系统列表会排除 mBack 的任务卡片。按 Home 或主动切走时，应用会尽量提前结束设置任务，桌面图标仍可重新打开。手势开启且已授权时，以前台服务运行，并显示状态通知。暂停手势、撤销无障碍或关闭隐藏后结束前台模式。系统仍可能强行停止应用。
- **重要提示** 强烈建议在最近任务里锁定 mBack，将它加入一键清理白名单。若已隐藏任务卡片，可先关闭「从最近任务隐藏」，再打开最近任务找到 mBack 并锁定。
- **开机启动** 默认开启。重启并首次解锁后，系统重新连接已授权的[无障碍服务](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#lifecycle)时，mBack 会按上次设置恢复手势，无需打开设置页。若之前手动暂停，重启后仍保持暂停。
- **关闭开机启动** 本次使用不受影响。下次重启后不加载手势触控区，打开 mBack 并点「启动手势」即可在本次开机期间使用。系统仍可连接已授权的无障碍服务。若要完全停用，请在系统无障碍设置中关闭 mBack。

前台服务及通知支持隐藏模式，无需为此轮询后台进程。mBack 在进程初始化时读取系统开机次数，用它区分重启和同一次开机中的服务重连。若设备限制读取开机次数，关闭开机启动后的手动启用只持续到当前进程结束。若厂商限制后台启动，请检查系统对 mBack 的自启动管理和无障碍开关。应用无法自行开启被撤销的权限。

## 手势与兼容性

- **直接监听** 在 Android 11 及以上，保持「跟随系统横条」开启，点「显隐检测」→「前往授权」。在系统设置里找到 mBack，允许「显示在其他应用上层」，返回确认「显隐检测」显示「直接监听」。此时通过系统通知同步显隐，没有导航栏轮询定时器。贴合与独立模式均生效。隐藏时移除触控区，取消长按，只保留透明的监听窗口。触发动作前会再确认系统状态。
- **兼容轮询** 未授予悬浮窗权限、系统拒绝添加监听窗口或手动选择兼容轮询时，Android 11 及以上先间隔 200、400 毫秒复查，稳定后每 750 毫秒检查一次，切换全屏后触控区可能短暂滞后。部分厂商可能不派发显隐通知，如直接监听不生效，可在「显隐检测」中改用兼容轮询。熄屏、暂停、锁屏、黑名单生效或关闭跟随时，两种显隐检测都会停止。
- **临时划出的导航栏** 在部分系统上仍被报告为隐藏。这时优先避免误触，等系统正式报告显示再恢复。Android 9、10 依赖旧版系统界面标志，建议将游戏同时加入黑名单。
- **应用黑名单** 可按名称或包名搜索并勾选，立即生效。名单内应用即使未全屏也会让出触控区。清空名单后停止订阅无障碍窗口事件。分屏、浮窗、桌面预加载或缺失的厂商窗口通知可能影响判断。若无法确认是否已切回桌面，手势可能在切到下一个普通应用时才恢复。
- **贴合系统横条** 在「触控高度」中选择「系统高度」或「自由高度」。系统高度覆盖整个导航栏，自由高度可设为 1–80 dp。低于栏高时上下居中，超过栏高时从底部向上扩展，可能挡住应用按钮。两个选项间切换会记住手动值。升级时较小的旧手动值保留为自由高度，原自动值或大于等于栏高的旧值按系统高度生效。
- **独立横条** 在「横条位置」选「独立横条」，再点「上下位置」。可在预览图中上下拖动，或用滑块和数字输入。0 dp 紧邻导航栏上沿，最高到状态栏下方，横竖屏切换会按可用空间限制位置。高度独立记忆，默认 24 dp，可设 1–80 dp 或用 0 恢复自动。独立横条在 mBack 的设置页半透明显示并让出触摸，离开设置页即可操作。
- **尺寸和位置预览** 触控区水平居中，宽度可调至 1 dp 到当前屏宽。修改时弹窗实时显示示意图。服务已启用且手势未暂停时，还会用绿色在屏幕上标出实际触控范围。预览窗口不接收触摸。点「确定」保存，点「取消」恢复原值。
- **连续快点** 每次按下独立计时，旧计时器不能触发下一次按压。长按从收到本次按下事件开始计时，在处理帧输入后确认仍在按住才锁屏。抬手不会补发锁屏。若达到阈值但在确认前已抬手，该次操作会取消。长按时长可以自行调整或关闭。
- **系统导航** 保留系统绘制的横条，按下时用浅绿色标出触控范围。移动超过系统阈值、多指接触、系统取消手势时，均取消返回和锁屏。应用没有设置系统手势排除区域。滑动由系统识别。若长按与系统功能冲突，可将「长按锁屏」设为关闭，或把「横条位置」改为「独立横条」并上移。独立横条也用于三键导航与旧版 Android。
- **解锁恢复** 熄屏移除窗口。优先通过系统的解锁通知和屏幕状态变化恢复触控窗口。亮屏仍锁定时，会按 0.5、1、2、4 秒逐步延长检查间隔，此后每 4 秒确认一次，直到检测到解锁、暂停或再次熄屏。避免厂商遗漏解锁通知时需要手动切换位置。若厂商终止无障碍服务，应用无法自行授权或重启被禁用的服务。

## 数据与权限

通过 [Android 无障碍服务](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService) 创建窄触控窗口，执行系统返回和锁屏。没有申请网络或读取窗口内容的权限。仅在黑名单非空且手势未暂停时，用窗口事件中的应用包名及窗口类型判断前台应用，不读页面文字，不保存使用历史。回车模式使用 [输入连接](https://developer.android.com/reference/android/accessibilityservice/AccessibilityServiceInfo#FLAG_INPUT_METHOD_EDITOR) 发送按键，不查询输入文本。设置和黑名单仅保存在本机。

直接监听使用可选的[普通悬浮窗权限](https://developer.android.com/reference/android/provider/Settings#canDrawOverlays(android.content.Context))。无障碍窗口本身在测试中收不到其他应用在同一页面内切换全屏的通知。另建一个透明、不接收触摸也不获取焦点的 1 × 1 像素[普通悬浮窗](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#TYPE_APPLICATION_OVERLAY)，通过 [WindowInsets 回调](https://developer.android.com/reference/android/view/View.OnApplyWindowInsetsListener) 接收导航栏显隐变化。可随时在系统中撤销该授权，轻触与锁屏仍可使用。

## 构建与验证

用 Android Studio 单独打开此目录，或使用 JDK 17 / 21、Android SDK Platform 36 和 Build Tools 35.0.0 运行以下命令。首次构建需要联网下载依赖或使用已有缓存。

```sh
./gradlew assemblePreview testPreviewUnitTest lintPreview
```

APK 位于 `app/build/outputs/apk/preview/app-preview.apk`。preview 版关闭调试，使用构建机的本地测试签名。自行构建使用不同密钥时无法覆盖安装。正式发布请配置并保管自己的发布签名。

1.5.1 在 Android 15 模拟器上验证了从 1.5.3 预览版覆盖安装、三页导航、重要提示及电池优化入口。此前同一服务实现已验证按 Home 移除设置任务和「全部清除」后，前台手势服务仍运行。ColorOS 的最近任务锁定需要在手机上手动设置。
