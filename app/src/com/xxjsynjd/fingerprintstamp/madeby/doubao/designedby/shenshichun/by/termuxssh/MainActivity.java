package com.xxjsynjd.fingerprintstamp.madeby.doubao.designedby.shenshichun.by.termuxssh;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.util.Base64;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/**
 * 指印工坊 Android 壳：WebView 载入 assets/index.html，
 * 用系统相机/相册取图，用 MediaStore 把成品写进 “Pictures/指印工坊”。
 */
public class MainActivity extends Activity {

    private static final int REQ_PICK = 1001;

    private WebView web;
    private ValueCallback<Uri[]> pendingCallback;
    private Uri cameraUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window w = getWindow();
        w.setStatusBarColor(Color.parseColor("#0F1114"));
        w.setNavigationBarColor(Color.parseColor("#0F1114"));

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#0F1114"));

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setTextZoom(100);
        s.setSupportZoom(false);

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> cb,
                                             FileChooserParams params) {
                if (pendingCallback != null) {
                    pendingCallback.onReceiveValue(null);
                    pendingCallback = null;
                }
                pendingCallback = cb;
                return openChooser();
            }
        });

        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Bridge(), "AndroidBridge");

        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    /** 相册 + 相机二选一 */
    private boolean openChooser() {
        Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
        pick.setType("image/*");
        pick.addCategory(Intent.CATEGORY_OPENABLE);

        Intent cam = null;
        cameraUri = null;
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                cameraUri = newCameraUri();
                if (cameraUri != null) {
                    Intent c = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
                    c.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, cameraUri);
                    c.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    if (c.resolveActivity(getPackageManager()) != null) cam = c;
                }
            } catch (Exception e) {
                cam = null;
            }
        }

        Intent chooser = Intent.createChooser(pick, "拍一张，或从相册选");
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (cam != null) {
            chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{cam});
        }

        try {
            startActivityForResult(chooser, REQ_PICK);
            return true;
        } catch (Exception e) {
            pendingCallback = null;
            toast("打不开相机/相册");
            return false;
        }
    }

    /** 相机输出位置：Pictures/指印工坊 */
    private Uri newCameraUri() {
        String name = "FP_" + System.currentTimeMillis() + ".jpg";
        ContentValues cv = new ContentValues();
        cv.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name);
        cv.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        cv.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/指印工坊");
        cv.put(android.provider.MediaStore.Images.Media.IS_PENDING, 1);
        return getContentResolver().insert(
                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req != REQ_PICK) {
            super.onActivityResult(req, res, data);
            return;
        }
        Uri[] out = null;
        Uri picked = (data != null) ? data.getData() : null;
        if (res == RESULT_OK) {
            if (picked != null) {
                out = new Uri[]{picked};
            } else if (cameraUri != null) {
                out = new Uri[]{cameraUri};
            }
        }
        // 相机：收尾（成功则落地，取消则删掉空记录）
        if (cameraUri != null) {
            try {
                if (res == RESULT_OK) {
                    ContentValues cv = new ContentValues();
                    cv.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0);
                    getContentResolver().update(cameraUri, cv, null, null);
                } else {
                    getContentResolver().delete(cameraUri, null, null);
                }
            } catch (Exception ignored) {
            }
            cameraUri = null;
        }
        if (pendingCallback != null) {
            pendingCallback.onReceiveValue(out);
            pendingCallback = null;
        }
    }

    /** 网页调原生存图：AndroidBridge.saveImage(dataUrl, filename) */
    class Bridge {
        @JavascriptInterface
        public String saveImage(String dataUrl, String filename) {
            if (dataUrl == null || dataUrl.length() < 32) return "";
            try {
                int comma = dataUrl.indexOf(',');
                String b64 = (comma >= 0) ? dataUrl.substring(comma + 1) : dataUrl;
                byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                boolean jpg = dataUrl.startsWith("data:image/jpeg");
                final String path = writeMedia(bytes, filename, jpg ? "image/jpeg" : "image/png");
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        toast(path == null ? "保存失败" : "已保存：" + path);
                    }
                });
                return path == null ? "" : path;
            } catch (Exception e) {
                return "";
            }
        }
    }

    private String writeMedia(byte[] bytes, String filename, String mime) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, filename);
                cv.put(android.provider.MediaStore.Images.Media.MIME_TYPE, mime);
                cv.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/指印工坊");
                Uri uri = getContentResolver().insert(
                        android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) return null;
                OutputStream os = getContentResolver().openOutputStream(uri);
                if (os == null) return null;
                os.write(bytes);
                os.close();
                return "Pictures/指印工坊/" + filename;
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_PICTURES), "指印工坊");
                if (!dir.exists() && !dir.mkdirs()) return null;
                File f = new File(dir, filename);
                FileOutputStream fo = new FileOutputStream(f);
                fo.write(bytes);
                fo.close();
                return f.getAbsolutePath();
            }
        } catch (Exception e) {
            return null;
        }
    }

    private void toast(String m) {
        Toast.makeText(this, m, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
