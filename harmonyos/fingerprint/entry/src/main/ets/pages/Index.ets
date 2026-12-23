import webview from '@ohos.web.webview';
import common from '@ohos.app.ability.common';
import fs from '@ohos.file.fs';
import util from '@ohos.util';
import picker from '@ohos.file.picker';
import photoAccessHelper from '@ohos.file.photoAccessHelper';
import promptAction from '@ohos.promptAction';

/**
 * 注入到网页的 JS 桥。
 * 网页里判断 window.AndroidBridge 存在，就把 canvas 的 dataURL 交过来，
 * 原生落到 cacheDir，再弹“另存为”让用户选位置（无需任何权限）。
 */
class JsBridge {
  private ctx: common.UIAbilityContext | null = null;

  setContext(c: common.UIAbilityContext): void {
    this.ctx = c;
  }

  saveImage(dataUrl: string, name: string): string {
    if (this.ctx === null || dataUrl.length < 32) {
      return '';
    }
    const ctx: common.UIAbilityContext = this.ctx;
    try {
      const comma: number = dataUrl.indexOf(',');
      const b64: string = comma >= 0 ? dataUrl.substring(comma + 1) : dataUrl;
      const helper: util.Base64Helper = new util.Base64Helper();
      const buf: Uint8Array = helper.decodeSync(b64);
      const tmpPath: string = ctx.cacheDir + '/' + name;
      const file: fs.File = fs.openSync(tmpPath,
        fs.OpenMode.CREATE | fs.OpenMode.READ_WRITE | fs.OpenMode.TRUNC);
      fs.writeSync(file.fd, buf.buffer as ArrayBuffer);
      fs.closeSync(file);
      this.askSave(tmpPath, name);
      return 'ok';
    } catch (err) {
      promptAction.showToast({ message: '保存失败' });
      return '';
    }
  }

  private askSave(tmpPath: string, name: string): void {
    if (this.ctx === null) {
      return;
    }
    const options: picker.DocumentSaveOptions = new picker.DocumentSaveOptions();
    options.newFileNames = [name];
    const viewPicker: picker.DocumentViewPicker = new picker.DocumentViewPicker(this.ctx);
    viewPicker.save(options).then((uris: Array<string>) => {
      if (uris.length === 0) {
        return;
      }
      const stat: fs.Stat = fs.statSync(tmpPath);
      const readBuf: ArrayBuffer = new ArrayBuffer(stat.size);
      const rf: fs.File = fs.openSync(tmpPath, fs.OpenMode.READ_ONLY);
      fs.readSync(rf.fd, readBuf);
      fs.closeSync(rf);
      const df: fs.File = fs.openSync(uris[0], fs.OpenMode.WRITE_ONLY | fs.OpenMode.TRUNC);
      fs.writeSync(df.fd, readBuf);
      fs.closeSync(df);
      promptAction.showToast({ message: '已保存：' + name });
    }).catch(() => {
      promptAction.showToast({ message: '已取消保存' });
    });
  }
}

@Entry
@Component
struct Index {
  controller: webview.WebviewController = new webview.WebviewController();
  private bridge: JsBridge = new JsBridge();

  aboutToAppear(): void {
    this.bridge.setContext(getContext(this) as common.UIAbilityContext);
  }

  build() {
    Column() {
      Web({ src: $rawfile('index.html'), controller: this.controller })
        .javaScriptAccess(true)
        .domStorageAccess(true)
        .fileAccess(true)
        .imageAccess(true)
        .backgroundColor('#0F1114')
        .javaScriptProxy({
          object: this.bridge,
          name: 'AndroidBridge',
          methodList: ['saveImage'],
          controller: this.controller
        })
        .onShowFileSelector((event: OnShowFileSelectorEvent): boolean => {
          const opts: photoAccessHelper.PhotoSelectOptions = new photoAccessHelper.PhotoSelectOptions();
          opts.MIMEType = photoAccessHelper.PhotoViewMIMETypes.IMAGE_TYPE;
          opts.maxSelectNumber = 1;
          const p: photoAccessHelper.PhotoViewPicker = new photoAccessHelper.PhotoViewPicker();
          p.select(opts).then((res: photoAccessHelper.PhotoSelectResult) => {
            event.result.handleFileList(res.photoUris);
          }).catch(() => {
            event.result.handleFileList([]);
          });
          return true;
        })
        .width('100%')
        .height('100%')
    }
    .width('100%')
    .height('100%')
    .backgroundColor('#0F1114')
  }
}
