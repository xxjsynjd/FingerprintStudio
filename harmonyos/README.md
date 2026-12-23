# HarmonyOS 版构建说明

指印工坊的 HarmonyOS（Stage 模型，API 18 / SDK 5.1.0）工程。页面与安卓版**同源**：`fingerprint/entry/src/main/resources/rawfile/index.html` 就是从 `app/assets/index.html` 拷过来的那一份，改算法时两处要同步。

## 一、装命令行工具链（不需要 DevEco Studio）

DevEco Studio 没有 Linux 版，但官方的 **Command Line Tools** 内置了 HarmonyOS SDK、hvigor、ohpm、hdc，Linux 上能直接编 HAP。

```bash
cd ~
curl -L -o clt.zip \
  https://repo.huaweicloud.com/harmonyos/ohpm/5.1.0/commandline-tools-linux-x64-5.1.0.840.zip
mkdir -p harmonyos && cd harmonyos
unzip ../clt.zip          # 解出来约 6.5 GB
```

解压后目录形如 `command-line-tools/{tool,sdk,hvigor,bin}`。

## 二、编

```bash
export TOOLS="$HOME/harmonyos/command-line-tools"
export NODE_HOME="$TOOLS/tool/node"
export DEVECO_SDK_HOME="$TOOLS/sdk"
export PATH="$NODE_HOME/bin:$TOOLS/hvigor/bin:$TOOLS/sdk/default/openharmony/toolchains:$TOOLS/bin:$PATH"

cd harmonyos/fingerprint
hvigorw assembleHap --mode module -p product=default -p buildMode=debug --no-daemon
```

产物：

```
entry/build/default/outputs/default/entry-default-unsigned.hap
```

## 三、装不上真机是正常的

产出的 HAP 是 **unsigned** 的。HarmonyOS NEXT 的设备只认华为根签发的证书链 + 通过 AGC 申请的 profile（`.p7b`），本机自签的包会被安装器直接拒绝。要装真机/上架，只有两条路：

1. **DevEco Studio 自动签名**（Windows/Mac）：登录华为开发者账号 → `Project Structure → Signing Configs → Automatically generate signature`，会替你向 AGC 申请调试证书和 profile；
2. **手动签名**：AGC 后台建应用 → 申请证书与 profile → 用工具链里的 `hap-sign-tool.jar` 签：

```bash
java -jar $TOOLS/sdk/default/openharmony/toolchains/lib/hap-sign-tool.jar \
  sign-app -mode localSign \
  -keyAlias "<alias>" -signAlg "SHA256withECDSA" \
  -appCertFile "<cert.pem>" -profileFile "<profile.p7b>" \
  -inFile "entry-default-unsigned.hap" -outFile "FingerprintStudio-1.0.0.hap" \
  -keystoreFile "<store.p12>" -keystorePwd "<pwd>" -keyPwd "<pwd>"
```

## 四、和安卓版的差异

| | 安卓 | HarmonyOS |
| --- | --- | --- |
| 页面 | `app/assets/index.html` | `resources/rawfile/index.html`（同一份） |
| 取图 | `ACTION_GET_CONTENT` + `ACTION_IMAGE_CAPTURE` | `photoAccessHelper.PhotoViewPicker`（系统图库选择器） |
| 存图 | `MediaStore` → `Pictures/指印工坊` | 先落 `cacheDir`，再弹 `DocumentViewPicker` 另存为 |
| 权限 | 1 个（且仅 ≤Android 9） | **0 个**，全程走系统选择器 |
| JS 桥 | `AndroidBridge.saveImage(dataUrl, name)` | 同名同签名，页面代码零改动 |

## 五、已知限制

- 工程按 `deviceTypes: ["phone", "tablet"]` 编的，没做平板分栏适配，大屏上就是一张竖向长页。
- 页面里的 `<input type="file">` 在鸿蒙侧走 `onShowFileSelector`；只接了"从图库选"，**没有接相机**——鸿蒙这边要拍照得申请 CAMERA 权限并起相机 Ability，为保持 0 权限先没做。
- 没有真机验证。构建在 Linux 命令行完成，HAP 结构（module.json / resources.index / ets/modules.abc / rawfile）已核对。
