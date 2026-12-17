package kr.gmbubu.implant;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.window.OnBackInvokedDispatcher;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner;
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * 앱 첫 화면. 임플란트 수첩 화면(assets/www/index.html)을 띄우고,
 * 화면 쪽 자바스크립트가 부를 수 있는 기능(Android.xxx)을 붙입니다.
 */
public class MainActivity extends Activity {

    private static final int REQ_NOTI = 10;
    private WebView web;
    private boolean pageReady = false;
    private String pendingLink = null;   // 치과 QR 주소로 앱이 열렸을 때 넘길 기록 주소

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getActionBar() != null) getActionBar().hide();  // 화면 쪽에 자체 머리글이 있음
        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);      // 수첩 기록을 휴대폰 안에 저장
        s.setAllowFileAccess(true);
        s.setTextZoom(100);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                pageReady = true;
                deliverLink();
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if ("file".equals(u.getScheme())) return false;
                openExternal(u);
                return true;
            }
        });
        // 안드로이드 15 이상: 화면이 상태바·내비게이션바 밑까지 그려지므로 그만큼 여백을 줌
        if (Build.VERSION.SDK_INT >= 30) {
            web.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets b = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                v.setPadding(b.left, b.top, b.right, b.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        // 안드로이드 13 이상: 새 방식의 뒤로 가기
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                    () -> { if (web.canGoBack()) web.goBack(); else finish(); });
        }
        web.addJavascriptInterface(new Bridge(), "Android");
        takeLink(getIntent());
        web.loadUrl("file:///android_asset/www/index.html");

        askNotificationPermission();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        takeLink(intent);
        deliverLink();
    }

    /** 홈페이지 /app/#d=... 주소로 열렸으면 기록 부분을 기억해 둠 (우리 홈페이지 주소만 받음) */
    private void takeLink(Intent intent) {
        if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction())) return;
        Uri u = intent.getData();
        if (u == null || !"https".equals(u.getScheme()) || !Clinic.HOMEPAGE_HOST.equals(u.getHost())) return;
        String frag = u.getEncodedFragment();
        if (frag != null && frag.startsWith("d=")) pendingLink = u.toString();
    }

    /** 수첩 화면이 준비되면 기록 주소를 window.onQr 로 넘김 (QR을 앱 안에서 찍은 것과 같게 처리) */
    private void deliverLink() {
        if (!pageReady || pendingLink == null || web == null) return;
        String link = pendingLink;
        pendingLink = null;
        web.evaluateJavascript("window.onQr&&window.onQr(" + JSONObject.quote(link) + ")", null);
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTI);
        }
    }

    private void openExternal(Uri u) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, u));
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    /** 화면(자바스크립트)에서 window.Android.메서드() 로 부르는 기능들 */
    private class Bridge {

        @JavascriptInterface
        public String clinic() {
            JSONObject o = new JSONObject();
            try {
                o.put("name", Clinic.NAME);
                o.put("url", Clinic.HOMEPAGE_URL);
                o.put("phone", Clinic.PHONE);
            } catch (JSONException ignored) {
            }
            return o.toString();
        }

        @JavascriptInterface
        public void openHomepage(String path) {
            runOnUiThread(() -> {
                Intent i = new Intent(MainActivity.this, HomepageActivity.class);
                String url = Clinic.HOMEPAGE_URL;
                if (path != null && !path.isEmpty()) url = url.replaceAll("/+$", "") + "/" + path.replaceAll("^/+", "");
                i.putExtra(HomepageActivity.EXTRA_URL, url);
                startActivity(i);
            });
        }

        @JavascriptInterface
        public void call() {
            if (Clinic.PHONE.isEmpty()) return;
            runOnUiThread(() -> openExternal(Uri.parse("tel:" + Clinic.PHONE)));
        }

        @JavascriptInterface
        public void share(String text) {
            runOnUiThread(() -> {
                Intent send = new Intent(Intent.ACTION_SEND);
                send.setType("text/plain");
                send.putExtra(Intent.EXTRA_TEXT, text);
                startActivity(Intent.createChooser(send, "임플란트 기록 보내기"));
            });
        }

        /** 치과 QR 읽기: 구글 Play 서비스의 QR 스캐너를 띄우고, 읽은 글자를 화면의 window.onQr 로 넘깁니다. */
        @JavascriptInterface
        public void scanQr() {
            runOnUiThread(() -> {
                GmsBarcodeScannerOptions opts = new GmsBarcodeScannerOptions.Builder()
                        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                        .build();
                GmsBarcodeScanner scanner = GmsBarcodeScanning.getClient(MainActivity.this, opts);
                scanner.startScan()
                        .addOnSuccessListener(b -> {
                            String raw = b.getRawValue();
                            if (raw == null) raw = "";
                            web.evaluateJavascript("window.onQr&&window.onQr(" + JSONObject.quote(raw) + ")", null);
                        })
                        .addOnFailureListener(e -> web.evaluateJavascript(
                                "window.onQrError&&window.onQrError('QR을 읽지 못했어요. 다시 해 주세요.')", null));
            });
        }

        /** json: [{"t":알림시각(밀리초),"title":"...","body":"..."}] */
        @JavascriptInterface
        public void scheduleRecalls(String json) {
            RecallScheduler.save(MainActivity.this, json);
            RecallScheduler.apply(MainActivity.this);
        }
    }
}
