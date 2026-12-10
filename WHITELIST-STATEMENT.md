# 白名单声明与安全自证说明

**适用应用：** 刷卡机道具、打单助手、千层云发卡网
**声明人：** 上述应用的开发者
**声明日期：** 2026 年 12 月 10 日

---

## 一、声明目的

本文件用于说明以下三款应用的功能定位、权限构成与实际技术能力，并向安全软件厂商、应用分发平台及普通用户提供**可自行复核的验证方法**。

三个应用均为面向特定业务场景的常规模具类 / 展示类工具，不含锁屏、遮挡、拦截操作、勒索解锁等能力。若被安全软件判定为风险，请以本文件的核验项作为复核依据。

本声明不要求任何人"相信"，只提供可以被第三方独立验证的证据。

---

## 二、应用身份与构建指纹

任何人都可以用以下命令自行计算并比对，哈希一致即可确认拿到的是同一份文件。

| 应用 | 包名 | 版本 | 文件大小 | SHA-256 |
|---|---|---|---|---|
| 刷卡机道具 | `com.example.nfcreaderprop` | 1.0（versionCode 1） | 65,881 字节 | `f483e0b4e9dd641ff85cfaf3b0b68480a115fd6cad0658ee0ed9d42b98873da1` |
| 打单助手 | `com.dabao.labelprint` | 未填写版本号 | 312,138 字节 | `22248581138b5d9944c4542ed7d44fccd7fd50737540a524fa002145e2168d7c` |
| 千层云发卡网 | `com.qianceng.yunfaka` | 1.2（versionCode 3） | 107,839 字节 | `b221f088e7b52be55fcb1666dc0d4eace300a25af90ab21efe4e7edf52cabf3d` |

MD5（部分旧版扫描器仍在使用）：

| 应用 | MD5 |
|---|---|
| 刷卡机道具 | `c995fce74822e0b05d66fe7b3a06a6bc` |
| 打单助手 | `059108fd59fc3d7e8de097be021ff4cf` |
| 千层云发卡网 | `621748a9ad8c6ce0db1ff2fdc6159f60` |

### 签名证书指纹（SHA-256）

| 应用 | 证书主体 | 证书 SHA-256 |
|---|---|---|
| 刷卡机道具 | `CN=Android Debug, O=Android, C=US` | `D9:D0:63:C7:6F:1A:89:F7:AB:CD:AE:A8:F3:5F:7C:C8:DC:90:A7:A3:D1:58:99:75:24:E0:F7:2C:D8:74:1B:88` |
| 打单助手 | `CN=DanHao, OU=App, O=Self, L=Shenzhen, ST=Guangdong, C=CN` | `39:43:4E:5F:71:8A:AD:6B:E4:C5:9B:6F:B2:D3:63:A9:94:91:06:74:2F:F8:7E:D1:47:11:9D:97:E7:EB:2F:01` |
| 千层云发卡网 | `CN=Qianceng, OU=Dev, O=Dev, L=Shenzhen, ST=Guangdong, C=CN` | `D7:6A:96:99:BD:35:6C:0F:3A:0C:76:86:31:04:30:FE:76:BF:37:C9:B3:3F:6B:3E:D9:72:73:8A:3E:75:0F:A5` |

> 说明：刷卡机道具使用 Android 默认调试证书签名，这是早期自用构建的遗留，本身不代表恶意；但它确实会让部分扫描器提高警惕，后续版本会更换为固定发布证书。

---

## 三、安全结论（逐项核验）

以下结论均可通过第五节的命令复现。

### 1. 三款应用均不包含无障碍服务

- `AndroidManifest.xml` 中 **service 组件数量为 0**
- dex 中不存在 `AccessibilityService` 的实现类
- 因此不具备读取屏幕内容、模拟点击、拦截返回键 / 音量键的技术前提

无障碍 + 悬浮窗是"锁屏勒索"的典型组合，三者均不满足。

### 2. 均不含设备管理器（DeviceAdmin）

没有 `BIND_DEVICE_ADMIN` 权限，没有 `DeviceAdminReceiver` 子类，无法锁屏、无法设置密码、无法阻止卸载。

### 3. 均不含原生库

三个包内 `lib/` 目录均为空，不存在 `.so` 文件，因此不存在通过 native 层解密加载代码的加固壳（如 Apk-VM、`libSdbs*.so` 一类）。

### 4. 均不做运行时动态加载代码

dex 中不存在 `DexClassLoader`、`PathClassLoader` 用于加载外部 dex/jar 的调用，也没有从网络或本地释放可执行文件的逻辑。

### 5. 联网情况

| 应用 | 是否申请 INTERNET | 实际联网行为 |
|---|---|---|
| 刷卡机道具 | 否 | 不具备联网能力 |
| 打单助手 | 否 | 不具备联网能力 |
| 千层云发卡网 | 是 | 仅用 WebView 加载自有站点 `https://trbxy.sbs` |

千层云发卡网是一个**单 Activity 的 WebView 外壳**，用于承载自己的网页端，不做本地数据采集。

### 6. 无锁屏、无遮挡、无勒索界面

- 三款应用都没有全屏遮罩、没有 `createMaskView` 一类窗口逻辑
- 没有"付费解锁""付费查看结果"类界面
- 没有拦截系统按键的代码路径

---

## 四、权限逐条说明

### 刷卡机道具（`com.example.nfcreaderprop`）

| 权限 | 用途 |
|---|---|
| `NFC` | 读取 NFC 标签，是核心功能 |
| `VIBRATE` | 读卡成功 / 失败的触觉反馈 |
| `POST_NOTIFICATIONS` | Android 13+ 前台提示 |
| `SYSTEM_ALERT_WINDOW` | 早期版本用于展示读卡结果浮层，当前构建中未见实际创建悬浮窗的调用，属于遗留声明，下个版本移除 |
| `QUERY_ALL_PACKAGES` | 判断目标应用是否已安装，用于跳转 |

### 打单助手（`com.dabao.labelprint`）

| 权限 | 用途 |
|---|---|
| `BLUETOOTH` / `BLUETOOTH_ADMIN`（仅 Android 11 及以下） | 连接蓝牙标签打印机 |
| `BLUETOOTH_CONNECT` / `BLUETOOTH_SCAN`（Android 12+） | 同上，新版权限模型；`BLUETOOTH_SCAN` 已标注 `neverForLocation`，不用于定位 |

无存储权限、无联网权限、无通讯录 / 短信 / 相机 / 录音权限。

### 千层云发卡网（`com.qianceng.yunfaka`）

| 权限 | 用途 |
|---|---|
| `INTERNET` | WebView 加载自己的网页端 |
| `ACCESS_NETWORK_STATE` | 断网提示 |

无存储权限、无设备标识读取、无通讯录 / 短信 / 定位权限。

---

## 五、如何自行验证（任何人可复现）

不需要信任本声明，按下面几步自己看。

### 1. 比对文件哈希

```bash
sha256sum 刷卡机道具-定版.apk
sha256sum 打单助手.apk
sha256sum 千层云发卡网_v1.2.apk
```

输出应与第二节表格完全一致。不一致说明文件被改动过，不是官方构建。

### 2. 查看权限与组件

```bash
aapt2 dump badging 刷卡机道具-定版.apk | grep uses-permission
aapt2 dump xmltree --file AndroidManifest.xml 刷卡机道具-定版.apk | grep "E: service"
```

第二条应**没有任何输出**——即不存在 service 组件，也就不存在无障碍服务。

### 3. 确认没有原生库

```bash
unzip -l 刷卡机道具-定版.apk | grep "lib/"
```

应无输出，包内不含 `.so`。

### 4. 确认没有动态加载与无障碍类

```bash
unzip -p 刷卡机道具-定版.apk classes.dex > /tmp/c.dex
strings -a /tmp/c.dex | grep -Ei "DexClassLoader|AccessibilityService|performGlobalAction"
```

应无输出。

### 5. 确认证书指纹

```bash
keytool -printcert -jarfile 刷卡机道具-定版.apk
```

比对第二节的证书 SHA-256，可判断是否为同一签名者的构建。

### 6. 抓包观察实际联网目标（仅千层云发卡网）

该应用只应访问 `trbxy.sbs`。若抓到其他域名，说明安装包被篡改或替换。

---

## 六、关于"为什么会被扫描器误报"

三款应用确实命中了一些通用启发式规则，特此说明，避免被当成回避：

| 命中项 | 命中原因 | 实际情况 |
|---|---|---|
| 占位包名 `com.example.*` | 早期自用构建未换包名 | 仅命名问题，无功能含义 |
| 调试证书签名 | 使用 Android 默认调试证书 | 早期自用遗留，后续换正式证书 |
| `QUERY_ALL_PACKAGES` | 需要判断目标应用是否安装 | 常见业务需求，非信息窃取 |
| 声明了悬浮窗权限 | 历史功能遗留 | 当前构建未实际创建悬浮窗，下版移除 |
| WebView + INTERNET | 网页端外壳 | 只加载自有站点 |

这些都属于"能解释得通的正常实现"，与锁机勒索的技术路径（无障碍读屏 + 全屏遮罩 + 吞按键 + 付费解锁）没有交集。

---

## 七、白名单申请口径

如向安全软件厂商或分发平台提交复核，可直接引用以下结论：

> 该应用包名 `com.xxx`，SHA-256 为 `xxx`。经核验：不含无障碍服务（service 组件为 0）、不含设备管理器、不含原生库、不做动态代码加载、不含锁屏 / 遮罩 / 拦截按键逻辑。申请权限仅用于其明示功能（NFC 读卡 / 蓝牙打印 / 网页加载）。附完整权限清单与构建哈希，可复现验证。

---

## 八、边界与保留

1. 本声明仅针对第二节所列哈希对应的构建产物。任何被重新打包、二次签名、注入代码的版本，均与本声明无关。
2. 本声明描述的是**技术能力**，不等于对使用行为的背书。应用应仅用于其声明的正当用途。
3. 若后续版本变更权限或新增能力，本文件需同步更新，否则以最新版本说明为准。

---

## 附：待修正事项（开发者自查）

- 打单助手未填写 `versionName` / `versionCode`，建议补齐，否则部分渠道与扫描器会视为异常包
- 刷卡机道具建议更换正式签名证书，并移除未使用的 `SYSTEM_ALERT_WINDOW` 声明
- 刷卡机道具建议将包名从 `com.example.nfcreaderprop` 改为自有域名反写，避免被占位包名规则命中

---

## 附二：应用结构清单（源码层面）

dex 反编译后的类结构很干净，没有任何隐藏模块。列出来供对照：

### 刷卡机道具

```
com.example.nfcreaderprop.MainActivity          主界面，NFC 读卡逻辑
com.example.nfcreaderprop.SettingsActivity      设置页（exported=false）
com.example.nfcreaderprop.LogHelper             日志工具
com.example.nfcreaderprop.BuildConfig           构建常量
R / R$*                                         资源索引
```

组件：2 个 Activity，**0 个 Service**，0 个 Receiver，0 个 Provider。无 `lib/`。

### 打单助手

```
com.dabao.labelprint.MainActivity               主界面，蓝牙打印机连接与指令下发
R / R$*                                         资源索引
```

组件：1 个 Activity，**0 个 Service**。无 `lib/`。

### 千层云发卡网

```
com.qianceng.yunfaka.MainActivity               单页 WebView 外壳
com.qianceng.yunfaka.MainActivity$1..$5         内部回调（页面加载、返回键等）
R / R$*                                         资源索引
```

组件：1 个 Activity，**0 个 Service**。无 `lib/`。加载目标 `https://trbxy.sbs`。

---

## 附三：配套检测工具的校验机制

为防止"改个包名冒充白名单应用"，配套的检测工具自 v3.6（versionCode 28）起，
白名单不再只看包名，而是**包名 + 整包 SHA-256 双重校验**：

- 包名与哈希同时匹配 → 豁免，不计分、不打标签
- 包名匹配但哈希不符 → 判定为"白名单包名冒用（哈希不符）"，加 40 分
- 哈希计算带 `路径 + 大小 + 修改时间` 缓存，同一份包不会重复读盘

也就是说，把官方包改一个字节再重打包，白名单立即失效并转为可疑。

具体条目不在本文件中列出，此处仅说明校验机制。
