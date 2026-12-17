package io.github.malekakhaled.intelligences;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.DownloadListener;
import android.webkit.URLUtil;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

/** Opens the website inside the app, with full-screen video and downloads. */
public class MainActivity extends Activity {

    private static final String HOST = "maleka-khaled.github.io";
    private static final String HOME = "https://" + HOST + "/multiple-intelligences-world/";
    private static final String PPTX =
            "application/vnd.openxmlformats-officedocument.presentationml.presentation";

    private WebView web;
    private View fullView;
    private WebChromeClient.CustomViewCallback fullCallback;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);

        web.setWebViewClient(new Client());
        web.setWebChromeClient(new Chrome());
        web.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String agent, String disposition,
                                        String mime, long length) {
                download(url, disposition, mime);
            }
        });

        if (state == null || web.restoreState(state) == null) {
            web.loadUrl(HOME);
        }
    }

    private void openOutside(Uri uri) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException e) {
            toast("مفيش تطبيق يفتح الرابط ده");
        }
    }

    private void download(String url, String disposition, String mime) {
        Uri uri = Uri.parse(url);
        if (!URLUtil.isNetworkUrl(url)) {
            return;
        }
        // Before Android 10 saving to Downloads needs a storage permission, so use the browser.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            openOutside(uri);
            return;
        }
        String last = uri.getLastPathSegment();
        boolean pptx = last != null && last.toLowerCase().endsWith(".pptx");
        String name = pptx ? last : URLUtil.guessFileName(url, disposition, mime);
        try {
            DownloadManager.Request r = new DownloadManager.Request(uri);
            r.setTitle(name);
            r.setMimeType(pptx ? PPTX : mime);
            r.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            ((DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(r);
            toast("جاري تحميل " + name + "، هتلاقيه في Downloads");
        } catch (RuntimeException e) {
            openOutside(uri);
        }
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    private void closeFullScreen() {
        if (fullView == null) {
            return;
        }
        ((ViewGroup) getWindow().getDecorView()).removeView(fullView);
        fullView = null;
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        if (fullCallback != null) {
            fullCallback.onCustomViewHidden();
            fullCallback = null;
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (fullView != null) {
            closeFullScreen();
        } else if (web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onDestroy() {
        ((ViewGroup) web.getParent()).removeView(web);
        web.destroy();
        super.onDestroy();
    }

    private class Client extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            String path = uri.getPath();
            if (path != null && path.toLowerCase().endsWith(".pptx")) {
                download(uri.toString(), null, PPTX);
                return true;
            }
            if (!request.isForMainFrame() || HOST.equals(uri.getHost())) {
                return false;
            }
            openOutside(uri);
            return true;
        }

        @Override
        public void onReceivedError(WebView view, WebResourceRequest request,
                                    WebResourceError error) {
            if (!request.isForMainFrame()) {
                return;
            }
            String url = request.getUrl().toString();
            String html = "<!DOCTYPE html><html lang='ar' dir='rtl'><head><meta name='viewport' "
                    + "content='width=device-width,initial-scale=1'></head>"
                    + "<body style='font-family:sans-serif;text-align:center;padding:35vh 20px 0;"
                    + "background:#f4f4f4;color:#2c3e50'><h2>مفيش اتصال بالإنترنت</h2>"
                    + "<p>اتأكد من النت وجرب تاني</p><a href='" + TextUtils.htmlEncode(url)
                    + "' style='display:inline-block;background:#f39c12;color:#fff;"
                    + "padding:12px 30px;border-radius:10px;text-decoration:none'>حاول تاني</a>"
                    + "</body></html>";
            view.loadDataWithBaseURL(url, html, "text/html", "utf-8", url);
        }
    }

    private class Chrome extends WebChromeClient {
        @Override
        public void onShowCustomView(View view, CustomViewCallback callback) {
            if (fullView != null) {
                callback.onCustomViewHidden();
                return;
            }
            fullView = view;
            fullCallback = callback;
            view.setBackgroundColor(Color.BLACK);
            ViewGroup decor = (ViewGroup) getWindow().getDecorView();
            decor.addView(view, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        }

        @Override
        public void onHideCustomView() {
            closeFullScreen();
        }
    }
}
