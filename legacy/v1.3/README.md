# 锁机防护 · 源码包

包名 `com.demo.antilock` ｜ 版本 1.3（versionCode 4）｜ 纯 Java，零第三方依赖，2351 行

---

## 一、目录结构

```
源码/
├── AndroidManifest.xml          清单：4 个权限 / 3 个组件
├── build.sh                     六步构建脚本
├── res/
│   ├── drawable/ic_launcher.png 图标（192×192，红底白盾）
│   ├── values/strings.xml       应用名 + 无障碍描述
│   └── xml/acc_service.xml      无障碍服务配置
├── src/com/demo/antilock/
│   ├── MainActivity.java        1106 行  主界面 + NFC 全部逻辑
│   ├── RiskScanner.java          184 行  风险评分与分级
│   ├── FloatService.java         398 行  悬浮小窗（普通悬浮窗层）
│   └── LockDemoService.java      611 行  无障碍服务：演示弹窗 / 护盾 / 粗暴卸载
├── 使用说明.md
└── 无风险证明协议.md
```

---

## 二、四个文件各自负责什么

### MainActivity.java（1106 行）

单 Activity，全部 UI 用代码构建，无 XML 布局。

| 区块 | 关键方法 |
|---|---|
| 界面搭建 | `onCreate` 里顺序构建五张卡片 |
| NFC 前台派发 | `onResume` 开 / `onPause` 关，`enableForegroundDispatch` |
| 贴卡总入口 | `handleNfc` —— 按 `pendingWrite` / `pendingEnroll` / `isEnrolled` / 标记文本 四路分派 |
| 写文本卡 | `writeTextCard` —— TEXT 记录 + AAR 记录，先查 NDEF 支持、可写、容量 |
| 录卡 | `enrollCard` / `uidOf` / `sigOf` / `techOf` / `isAlipayCard` |
| 匹配 | `isEnrolled` —— UID 必须一致，指纹为 `none` 时放宽 |
| 基线 | `handleBaselineTap` / `snapshot` / `parseBase` / `showAdded` |
| 扫描渲染 | `doScan` / `renderList` / `row` |
| 动作 | `forceStop` / `uninstall` / `openDetail` |
| 小窗开关 | `toggleFloat` / `refreshFloatButton` / `canOverlay` |

### RiskScanner.java（184 行）

纯静态方法，不持有 Context 引用，不启动线程。

- `scan(ctx)` → 只返回"有标签"的应用（主界面用）
- `scanAll(ctx)` → 连"无标签"的非系统应用也返回（护盾面板用）
- `riskyPackages(ctx)` → 返回风险最高的 8 个包名（备用接口）

评分、白名单、排序全在 `scanInternal` 里，规则见《使用说明》第 5 章。

### FloatService.java（398 行）

前台服务 + `WindowManager` 叠加两个窗口：球（64dp）和面板（300dp）。

- 球：`TYPE_APPLICATION_OVERLAY`，`FLAG_NOT_FOCUSABLE`，拖动超 12px 判为拖动，否则判为点击
- 面板：《你是否被锁机了？》，只取前 4 个非系统应用，每条 `强停` / `详情`
- 扫描在子线程做（`new Thread`），结果回主线程渲染，避免卡 UI

### LockDemoService.java（611 行）

无障碍服务（`AccessibilityService`），是唯一能拿到 `TYPE_ACCESSIBILITY_OVERLAY` 的地方。

| 能力 | 方法 |
|---|---|
| 两种锁机弹窗演示 | `showDemo(accMode, fight)` |
| 抢置顶 | `startFight` / `stopFight`，400ms 一次 |
| 护盾球 | `showShield(fight)`，500ms 一次抢置顶 |
| 护盾面板 | `toggleShieldPanel`，《屏幕被谁遮住了？》，全量列表 + 搜索 |
| 粗暴卸载 | `brutalUninstall` → `clickUninstallDialog` → `clickByText`，800/1400/2200/3200/4500ms 五次重试 |

`onAccessibilityEvent` 是空实现——**不监听任何界面事件**，只在用户点击按钮后才动作。

---

## 三、构建

### 3.1 依赖

| 项 | 要求 |
|---|---|
| JDK | 17（javac 17 可用；源码按 `-source 8 -target 8` 编译） |
| Android 工具 | aapt2、d8、zipalign、apksigner（build-tools 33+） |
| android.jar | **必须用 platform-32 或更低的**。android-35 的 aapt2 无法解析本工程资源 |
| 签名 | 一个 keystore；仓库里未附带，需自行生成 |

### 3.2 构建脚本

`build.sh` 会做六步，路径变量在文件开头，按你本机情况改：

```bash
SDK=/home/user/build_tmp          # 工具根目录
BT=$SDK/android-13                # build-tools 目录
JAR=$SDK/android-12/android.jar   # platform jar
```

```bash
aapt2 compile --dir res -o build/res.zip
aapt2 link -o build/base.apk -I $JAR --manifest AndroidManifest.xml \
  --auto-add-overlay --java build/gen build/res.zip
javac -source 8 -target 8 -nowarn -classpath $JAR -d build/classes $(find src build/gen -name "*.java")
d8 --lib $JAR --min-api 21 --output build/dex $(find build/classes -name "*.class")
# 把 classes.dex 塞进 apk，再 zipalign
apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias androiddebugkey --out 锁机防护.apk build/aligned.apk
```

### 3.3 自己生成签名（不要用别人的密钥）

```bash
keytool -genkeypair -v -keystore my.keystore -alias mykey \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass 你的口令 -keypass 你的口令 \
  -dname "CN=MySelf, O=Demo, C=CN"
```

然后把 `build.sh` 最后一行的 `--ks`、`--ks-pass`、`--key-pass`、`--ks-key-alias` 换成你自己的。

### 3.4 已知坑（都踩过，记下来省时间）

| 现象 | 原因 | 解法 |
|---|---|---|
| `error: attribute android:foregroundServiceType not found` | platform-32 不识别该 flag | 从 manifest 删掉这个属性 |
| `PNG chunk type ... too large` | 手写 PNG 忘了写 CRC | IHDR/IDAT/IEND 每块后面补 4 字节 CRC |
| `incompatible types: List<ResolveInfo> cannot be converted to List<ServiceInfo>` | `queryIntentServices` 返回 `ResolveInfo` | 改类型，取 `.serviceInfo` 再判断 |
| aapt2 报资源无法解析 | 用了 android-35 的 aapt2 | 降到 android-13/build-tools 33 的 aapt2 |
| `javac: command not found` | 环境里 JDK 被清掉 | `apt-get install openjdk-17-jdk-headless` |

---

## 四、想改哪里改哪里（常见需求对照）

| 想做的事 | 改哪里 |
|---|---|
| 改小窗球的颜色/文字 | `FloatService.showBubble` 里 `shield.setBackground(round(...))` 和 `setText("防")` |
| 改球的初始位置 | `bubbleLp.x` / `bubbleLp.y`（`sh * 0.62f` 是高度比例） |
| 改面板只显示几条 | `FloatService.fillList` 里 `if (shown >= 4) break;` |
| 改护盾面板高度 | `LockDemoService.toggleShieldPanel` 里 `dp(330)` |
| 改抢置顶频率 | `400`（演示）/ `500`（护盾），两个 `postDelayed` |
| 改卸载确认词表 | `LockDemoService.clickUninstallDialog` 里 `new String[]{"卸载","确定","OK","继续卸载"}` |
| 改卸载重试时机 | `brutalUninstall` 里 `int[] delays = {800,1400,2200,3200,4500}` |
| 改风险权重 | `RiskScanner.scanInternal` 里的 `it.score += N` |
| 改高危/中危阈值 | 三处：`RiskScanner` 排序无阈值、`MainActivity.renderList`、`LockDemoService.shieldRow`，都是 `>= 55` 和 `>= 30` |
| 加白名单 | `RiskScanner.BIG_BRANDS` 数组追加包名前缀 |
| 改 NFC 标记文本 | `MainActivity.MARK_TEXT` 常量（同时要改 manifest 无需动，因为走 text/plain） |
| 加"卡名备注" | `enrollCard` 里录卡时弹 `AlertDialog` 输名字，存成第 4 段 `UID|指纹|类型|名字`，`isEnrolled` 的 `split("\\|")` 索引不受影响 |

---

## 五、代码风格说明

- 全部 Java 7 语法（无 lambda、无 diamond），因为要用 `-source 8` 兼容老编译器
- 不用 XML 布局，全部代码构建 UI，方便单文件阅读
- 不引第三方库，连 support/v7 都没用，所以包只有 45 KB
- 所有异常都 `catch (Exception ignored)` 后降级，不崩溃：这是工具类应用的取舍，宁可功能失效也不要闪退
- 每个类顶部有一行注释说明职责

---

## 六、许可

**反商业化开源协议 v1.2（Anti-Ad & Copyleft License v1.2）**，全文见同目录 `LICENSE`。

可以做的：免费下载、运行、学习、修改、分发原版或改过的版本。
必须做的：改过再分发时，公开完整源代码、保留本协议、标示原作者。
绝对禁止四条：收费（含付费墙/激活码）、植入广告、加原版没有的敏感权限、只发 APK 不发源码。

另有一条专保护核心交互：**NFC 标签必须保持为纯粹的本地物理开关**，不得被替换成联网校验。

注意事项：

- 一旦你改代码或改签名，安装包的 SHA-256 与证书指纹就变了，《无风险证明协议》第 2～7 条的行为承诺**对你这个衍生包不再自动生效**——那些结论只对文首列出的那个哈希负责
- 你发布衍生版时，请同样附上源码。这是开源分发能成立的前提：下一个人也能自己查

