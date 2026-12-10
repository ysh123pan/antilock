# 锁机防护 · AntiLock

一个**不联网**的安卓防锁机工具。

它做一件事：把"能在你屏幕上盖一层"或"能替你点屏幕"的应用列出来，按能力打分排序，让你一键强停、冻结或卸载。

- 包名 `com.demo.antilock` · v3.0（versionCode 21）
- minSdk 21（Android 5.0）· targetSdk 32 · 57,914 字节 · 6 个 Java 文件 / 3,219 行
- **6 个权限，没有 `INTERNET`**——不是没申请，是这个包根本不具备联网能力

---

## 一、锁机靠两条路

任何"把你锁在屏幕外"的软件，只可能从这两个口子进来：

| 入口 | 权限 | 能干什么 |
|---|---|---|
| 无障碍服务 | `BIND_ACCESSIBILITY_SERVICE` | 读界面内容、模拟点击、抢焦点、代你按确认键 |
| 悬浮窗 | `SYSTEM_ALERT_WINDOW` | 在任何界面之上（含锁屏、含支付页）盖一层 |

第三条常见的路是设备管理器（`BIND_DEVICE_ADMIN`），它本身不盖屏，但能让"卸载"变成不可能——你点卸载，系统直接把按钮灰掉。

这三条，就是本 App 全部的关注范围。

## 二、为什么不能只看权限清单

因为误报会淹死你。输入法、语音助手、屏幕朗读、系统自带的"无障碍快捷方式"，全都要无障碍权限。只看权限，你的手机里一半应用都是"高危"。

所以这里加了一道物理验证：**贴一张 NFC 卡**。

- 录卡时把卡片的 `UID`、`NDEF` 数据指纹、协议类型存进本机偏好
- 之后每次贴卡，只做比对，全程在本机
- 卡丢了，重录一次即可，不涉及账号、不涉及云端

卡本身不需要是特制的：空白 NFC 贴纸、门禁扣、商家送的静态点餐牌都能用，成本一毛以内，不带电池，也不能被远程改写。软件能被注入、被改包、被远程控制，一张塑料片不能。

> **关于"碰一下支付"那类牌子**：这类标签的 NDEF 里带 AAR（Android Application Record）跳转记录，系统在分发阶段就会把 Tag 直接交给支付应用，普通 App 抢不到。
> 本 App 用 `enableReaderMode` + `FLAG_READER_SKIP_NDEF_CHECK` 独占原始 Tag、跳过 NDEF 解析，因此能读到这类卡；但如果厂商固件层（各家"碰一碰"服务）在 HAL 层就拦掉，App 层无解——换一张空白贴纸即可。

## 三、三个动作

| 动作 | 无 ROOT | 有 ROOT |
|---|---|---|
| 强停 | `ActivityManager.killBackgroundProcesses` | `am force-stop` |
| 冻结 | 不支持 | `pm disable-user --user 0`（解冻 `pm enable`） |
| 卸载 | 跳系统详情页，无障碍代点**两次**确认 | `pm uninstall --user 0` 静默完成 |

**为什么卸载要点两次**：`PackageInstaller` 那条通道在大量国产 ROM 上会静默失败或被二次确认拦掉，所以改走系统详情页——第一次点页面上的「卸载」，弹出系统确认框，第二次点「确定」。两个按钮的位置和节奏各机型都不一样，所以实现上是等待 22 秒、最多点 4 次、每次点击间隔 1.5 秒去重。

**为什么要点两次而不是一次**：很多机型上第一次点完，页面上的「卸载」会重新变成可点状态，系统会再次询问；只点一次等于半途而废，用户以为点了、其实没卸掉。

## 四、护盾

一个常驻小窗，钉在最高层级，用来在"已经被盖住"的情况下仍然摸得到名单。

- 无 ROOT：`TYPE_ACCESSIBILITY_OVERLAY` + 每 400ms 抢一次置顶
- 有 ROOT：再加一条——每 2 秒把自己拉回前台，把遮挡的 Activity 压到后面（`GuardActivity` 常驻，靠 `am start --activity-reorder-to-front` 复位）

护盾是**单向**的：它只负责把自己的窗口掀到最上面，不会去盖别人、不会拦截别人的点击。

## 五、权限清单（全部六条）

```xml
android.permission.NFC
android.permission.SYSTEM_ALERT_WINDOW
android.permission.FOREGROUND_SERVICE
android.permission.QUERY_ALL_PACKAGES
android.permission.KILL_BACKGROUND_PROCESSES
android.permission.REQUEST_DELETE_PACKAGES
```

没有 `INTERNET`，没有 `READ_SMS`，没有 `READ_CONTACTS`，没有 `READ_PHONE_STATE`，没有存储权限。

你可以自己验：

```bash
aapt2 dump badging 锁机防护.apk | grep uses-permission
```

## 六、ROOT 通道（可选）

没有 ROOT 也能用，只是动作变成"半自动"。有 ROOT 时多三条能力，全部走 `su -c`：

```bash
su -c "pm uninstall --user 0 <包名>"      # 静默卸载
su -c "pm disable-user --user 0 <包名>"    # 冻结
su -c "am force-stop <包名>"               # 强停
```

v3.0 起**启动时不请求授权**：只在启动时查一次 `su` 二进制是否存在（`File.exists()`，不执行、不弹窗），你第一次点按钮时才真正 `su` 一次。选「永久允许」，只弹这一次。

ROOT 通道同样受协议约束：它只允许用来掀开遮挡，不允许反向用来遮挡、冻结、断网或阻止他人卸载——见 `LICENSE` 第 4.6 条 (e)。

## 七、它不做什么

- 不联网、不上传、不统计、无广告 SDK、无第三方依赖（零 Gradle 依赖，纯 `android.jar`）
- 不 hook、不注入、不读剪贴板、不读短信、不读通讯录
- 不做"锁机演示"：早期版本的模拟锁屏弹窗已整块删除，本 App 只会解锁，不会加锁

## 八、已知边界

1. 系统级弹窗、密码键盘、锁屏 PIN 界面——无障碍点不进去，这是系统保护，不是 bug
2. 已激活「设备管理器」的应用——系统直接拒绝卸载，必须先去设置里手动取消激活
3. 厂商固件层拦截的「碰一碰」标签——见第二章
4. 国产 ROM 的二级确认（"是否保留数据"）——代点逻辑覆盖两轮，超过两轮需要手动收尾
5. 部分系统不允许第三方读取已安装应用列表（Android 11+ 的 `QUERY_ALL_PACKAGES` 已在清单里申请，个别厂商仍会返回裁剪结果）

## 九、源码结构

```
AndroidManifest.xml          6 个权限 / 4 个组件
build.sh                     六步构建：aapt2 → javac → d8 → zip → zipalign → apksigner
debug.keystore               公开测试签名（见下）
res/
  drawable/ic_launcher.png   图标 192×192
  values/strings.xml         应用名 + 无障碍描述
  xml/acc_service.xml        无障碍服务配置
src/com/demo/antilock/
  MainActivity.java    1484 行  主界面、NFC 录入与比对、扫描渲染、动作分发
  LockDemoService.java  911 行  无障碍服务：悬浮球、护盾、代点确认框
  FloatService.java     398 行  普通悬浮窗兜底
  RiskScanner.java      184 行  权限枚举 + 风险打分（纯静态，无 Context 引用）
  GuardActivity.java    128 行  系统级保护页（ROOT 下复位前台）
  RootHelper.java       114 行  su 通道：静默卸载 / 冻结 / 强停 / 批量授权
docs/
  使用说明.md                 逐功能说明与评分规则
  无风险证明协议.md            能力边界的形式化说明
  源码解释-早期版本.md         v1.3 时期的逐方法讲解（部分内容已过时）
```

## 十、构建

只用 Android SDK 自带工具，不需要 Gradle：

```bash
# 需要 JDK 17、android-32 的 android.jar，以及 aapt2 / d8 / zipalign / apksigner
bash build.sh
# 输出 锁机防护.apk
```

`build.sh` 顶部的 `SDK` 变量指向 SDK 目录，按自己的路径改。

## 十一、签名

仓库里的 `debug.keystore` 是 Android 公开的测试签名（口令 `android`），任何人都能用它签出同名同签名的包。它的作用只有一个：**让你复现出和我这里完全一致的 APK**。

验证方式：

```bash
apksigner verify --print-certs 锁机防护.apk
# SHA-256: bbe9752933745e45bf81d00ddc85b754355a9ad29ef2aa523808b29c4a436435
```

如果你的构建结果这串指纹对得上，说明源码与发布包是同一份东西。

正式分发请换自己的 keystore，并且注意：换签名后无法覆盖安装旧版本。

## 十二、许可

**自定义协议**，不是 MIT，不是 Apache，不是 GPL，且明确声明**与 GPLv3 不兼容**。

要点：

- 衍生作品必须开源
- **必须标注原仓库**：原作者、仓库名称与可点击地址、协议位置、主要修改，四项同处可见
- 禁止商用、禁止内置广告、禁止申请敏感权限、禁止闭源分发、禁止抹除来源
- 改包名、字符混淆、嵌套加载以绕过限制 → 视为恶意侵权
- 安全类能力必须单向：只许解除遮挡，不许制造遮挡

全文见 [`LICENSE`](LICENSE)。

## 十三、免责

本工具用于自查本机环境。它不提供任何破解、绕过、攻击他人设备的能力，也不会修改别人的应用。因使用不当造成的后果由使用者自负。

## 十四、白名单与安全自证

本仓库的扫描结果里有一类"绝对豁免"的处理：某些应用由作者本人开发、功能明确，为避免误报，
在特征库里按 **包名 + 整包 SHA-256** 双重校验后豁免（只对上包名、哈希不符的，反而判为"包名冒用"）。

这类豁免不靠口头声明，靠可复核的证据。针对相关应用，作者出具了完整的安全自证文件：

- [`WHITELIST-STATEMENT.md`](WHITELIST-STATEMENT.md)

文件内容包括：

- 官方构建的 SHA-256 / MD5 / 签名证书指纹（下载后可自行比对）
- 权限逐条用途说明
- 逐项核验结论：无无障碍服务、无设备管理器、无原生库、无动态代码加载、无锁屏遮罩逻辑
- 六条可直接复现的验证命令（`sha256sum` / `aapt2 dump` / `keytool -printcert` 等）
- 误报原因剖析与白名单申请口径

一句话：**不要求任何人相信，只提供第三方可独立验证的证据。**

---
