# 指印工坊 / FingerprintStudio

把**真实指纹脊线**拍下来，处理成印泥质感的透明底指印，配上手写签名，贴到承诺函一类的表格上导出。

给华为 / vivo / 应用宝这类应用市场的「单机承诺函」「授权书」素材准备用的。

作者：沈诗淳（[@xxjsynjd](https://github.com/xxjsynjd)）· 豆包制作 · 经 Termux + SSH 构建

---

> ## ⚠️ 使用声明
>
> **此工具仅作为绝境时使用。**
>
> 正式材料（单机承诺函、授权书、合同、证明等）应当优先走纸面原件：打印 → 手写签名 → 印泥按手印 → 拍照/扫描上传。
>
> 只有在确实没有打印机、没有印泥、身边也没有第二台设备，且提交期限已经压到眼前的情况下，才用本工具合成一张顶上去。
>
> 合成出来的指印纹理是你自己的真实脊线，但它终究是数字拼贴，不是纸上的墨；一旦对方要求核验原件，它顶不住。**能按真手印的时候，永远按真手印。**

---

## 先说清楚边界

**安卓的指纹传感器取不到指纹图像。** `BiometricPrompt` 只回一个通过/不通过，模板放在 TEE 里，任何第三方应用都拿不到灰度图。所以本项目不做「按传感器出图」，它做的是：

1. 用后摄贴近指腹、**侧光**拍一张；
2. 局部自适应二值化（Sauvola）+ 覆盖率掩膜，只保留密集成片的脊线，背景与光滑皮肤自动清掉；
3. 输出**透明底 PNG 指印**，墨色、浓度、斑驳、羽化可调；
4. 手写签名板 → 自动裁掉四周空白；
5. 叠到承诺函/A4 上，导出 JPG（A4@150dpi 约 60KB，远低于 5MB 上限）。

纹理是你的真实指纹，但**它不是纸上的墨**。正式材料如果能打印+印泥按，仍以纸面原件最稳；本工具解决的是手边没有印泥、只有手机的场景。


## 平台

| 平台 | 产物 | 说明 |
| --- | --- | --- |
| Android | `dist/FingerprintStudio-1.0.0.apk`（125 KB） | WebView 壳，minSdk 21 / targetSdk 34，仅 1 个权限（且仅 Android 9 及以下） |
| HarmonyOS | `dist/FingerprintStudio-1.0.0-harmonyos-unsigned.hap`（99.7 KB） | Stage 模型，API 18 / SDK 5.1.0，**0 权限**；构建说明见 [harmonyos/README.md](harmonyos/README.md) |

两个平台的页面是同一份 `index.html`，改算法时 `app/assets/index.html` 与 `harmonyos/fingerprint/entry/src/main/resources/rawfile/index.html` 要同步。

## 功能

| 页 | 做什么 |
| --- | --- |
| ① 指印 | 选图 → 拖框选指腹 → 实时出印；脊线粗细 / 去杂 / 羽化 / 浓度 / 斑驳可调，黑、蓝、红三色 + 取色器，一键脊线反相 |
| ② 签名 | 手写板，笔宽可调、可撤销，收下后自动裁白边 |
| ③ 合成 | 上传承诺函或铺空白 A4，指印与签名可拖动、缩放、旋转、调透明度，导出 JPG / PNG |

存图位置：**相册 / Pictures/指印工坊**（Android 10+ 走 MediaStore，不申请存储权限）。

## 构建

不依赖 Gradle，纯命令行：`aapt2 → javac → d8 → zipalign → apksigner`。

```bash
ANDROID_HOME=$HOME/android-sdk JAVA_HOME=$HOME/jdk17 bash build.sh
# 产出 out/FingerprintStudio-<ver>.apk
```

依赖：Android SDK Build-Tools 34.0.0、platform android-34、JDK 17。

## 包名

```
com.xxjsynjd.fingerprintstamp.madeby.doubao.designedby.shenshichun.by.termuxssh
```

后缀含义：`madeby.doubao` 豆包制作 · `designedby.shenshichun` 沈诗淳设计 · `by.termuxssh` 经 Termux + SSH 构建。
（本规范自 2026-12 起只用于**新软件**；已发版上架的包名不改，否则无法覆盖升级。）

## 技术栈

- 壳：`WebView` + 原生 `AndroidBridge.saveImage()`（`data:` URL → MediaStore）
- 页面：单文件 HTML + Canvas 2D，零第三方依赖
- 取图：`ACTION_GET_CONTENT` 与 `ACTION_IMAGE_CAPTURE` 组成的 chooser
- 算法：`Sauvola` 阈值（积分图算局部均值/标准差）→ 覆盖率掩膜 → 抗锯齿软化 → 印泥斑驳调制 → 自动 trim 透明边

## 许可

GNU General Public License v2.0 or later，见 [LICENSE](LICENSE)。
