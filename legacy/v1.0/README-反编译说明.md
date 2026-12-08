# v1.0 源码（反编译还原）

`versionCode 1` · `versionName 1.0` · 3 个 Java 文件 1,092 行

**这不是原始源码，是从安装包里拆出来的。**

v1.0 时期的工程目录没有留档，能拿到手的只有 `antilock-v1.0-original.apk`。所以这份源码是：

- **代码**：jadx 1.5.0 反编译 `classes.dex` 得到，能原样编译回去
- **清单与资源**：apktool 2.9.3 还原，`versionCode`/`versionName` 需要从 `apktool.yml` 补回清单
- **签名**：同一把 key

反编译能还原逻辑，还原不了原文：变量名、局部变量顺序、`switch` 与 `if` 的写法都是反编译器的推测，注释全部丢失。所以读起来会比原始代码生硬。

## 能编回去吗

能。同一份 `build.sh`，编出来 29,173 字节，`versionCode 1`，签名 SHA-256 `bbe975…6435`——和原始产物一致。

```bash
bash build.sh
```

## 这一版有什么

三个类：

| 文件 | 行数 | 干什么 |
|---|---|---|
| `MainActivity.java` | 531 | 单 Activity，全部 UI 用代码搭，扫描、渲染列表、强停 |
| `FloatService.java` | 408 | 前台服务 + 悬浮球，把名单调出来 |
| `RiskScanner.java` | 153 | 枚举应用、按悬浮窗/设备信息打分 |

## 一个当时没发现的 bug

`MainActivity` 里 import 了 `NfcAdapter`、`Tag`、`Ndef`、`NdefMessage`，清单里也声明了 `NDEF_DISCOVERED` 的 intent-filter：

```xml
<intent-filter>
    <action android:name="android.nfc.action.NDEF_DISCOVERED"/>
    <data android:scheme="antilock" android:host="check"/>
</intent-filter>
```

但整个清单**没有申请 `android.permission.NFC`**。

也就是说 v1.0 已经写好了读卡的意图，权限没跟上——真机上贴卡什么也不会发生。这四条权限是全部：

```
SYSTEM_ALERT_WINDOW
FOREGROUND_SERVICE
QUERY_ALL_PACKAGES
KILL_BACKGROUND_PROCESSES
```

`NFC` 权限一直到 v2.6 才补上（v1.3 那份也还没有）。所以 v1.0 的 NFC 代码是一段死代码，直到好几个版本后才活过来。

这种错只有拆包才能看出来：代码里明明在用，清单里没有，编译不报错，装上也不崩，只是永远不生效。
