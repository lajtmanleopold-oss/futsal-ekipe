package hr.futsal.ekipe;

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Message;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.OutputStream;

/**
 * Futsal Ekipe: the whole app is the page in assets/index.html, run in a phone window.
 * Data lives in this phone (WebView storage). Native extras: share the team picture
 * and text (WhatsApp, Viber, ...) and save backups to Downloads.
 */
public class MainActivity extends Activity {

    private static final int FILE_REQUEST = 7;
    private static final int STORAGE_REQUEST = 8;

    private WebView web;
    private String home;
    private ValueCallback<Uri[]> fileCallback;
    private String pendingImage;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        home = "file:///android_asset/index.html";
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#E3F1E6"));
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setUserAgentString(s.getUserAgentString() + " FutsalEkipeApp");
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);

        web.addJavascriptInterface(new Bridge(), "FutsalApp");
        web.setWebViewClient(new Client());
        web.setWebChromeClient(new Chrome());

        if (state != null) {
            web.restoreState(state);
        } else {
            web.loadUrl(home);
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
        // leaving the app: write any pending change to the phone's storage right away
        web.evaluateJavascript("window.__fePause && window.__fePause()", null);
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    /* ---------- links: the app page stays inside, everything else opens its own app ---------- */

    private boolean staysInside(Uri u) {
        return "file".equals(u.getScheme()) && String.valueOf(u.getPath()).startsWith("/android_asset/");
    }

    private void openOutside(Uri u) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, u);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            String scheme = u.getScheme() == null ? "" : u.getScheme();
            Toast.makeText(this, scheme.equals("viber") ? "Viber nije instaliran." : "Nema aplikacije za otvaranje ove poveznice.", Toast.LENGTH_SHORT).show();
        }
    }

    private class Client extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri u = request.getUrl();
            if (staysInside(u)) return false;
            openOutside(u);
            return true;
        }

        @Override
        public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (request.isForMainFrame()) {
                String page = "<html><head><meta name=viewport content='width=device-width,initial-scale=1'></head>"
                        + "<body style='font-family:sans-serif;background:#E3F1E6;color:#0F1A15;display:flex;flex-direction:column;align-items:center;justify-content:center;height:90vh;text-align:center;padding:24px'>"
                        + "<h2>Aplikacija se nije učitala</h2><p>Zatvori je i otvori ponovno.</p>"
                        + "</body></html>";
                view.loadDataWithBaseURL(null, page, "text/html", "utf-8", null);
            }
        }
    }

    private class Chrome extends WebChromeClient {
        @Override
        public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
            WebView temp = new WebView(MainActivity.this);
            temp.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                    Uri u = r.getUrl();
                    if (staysInside(u)) web.loadUrl(u.toString());
                    else openOutside(u);
                    v.destroy();
                    return true;
                }
            });
            WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
            transport.setWebView(temp);
            resultMsg.sendToTarget();
            return true;
        }

        @Override
        public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
            if (fileCallback != null) fileCallback.onReceiveValue(null);
            fileCallback = callback;
            try {
                startActivityForResult(params.createIntent(), FILE_REQUEST);
            } catch (Exception e) {
                fileCallback = null;
                return false;
            }
            return true;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_REQUEST && fileCallback != null) {
            fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data));
            fileCallback = null;
        }
    }

    /* ---------- bridge used by the web page: window.FutsalApp ---------- */

    private class Bridge {
        @JavascriptInterface
        public void shareText(final String text) {
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT, text);
                startActivity(Intent.createChooser(i, "Podijeli"));
            });
        }

        @JavascriptInterface
        public void shareImage(final String base64, final String name) {
            runOnUiThread(() -> saveAndShare(base64));
        }

        @JavascriptInterface
        public void saveFile(final String text, final String name) {
            runOnUiThread(() -> saveBackup(text, name));
        }
    }

    /** Backup goes to Downloads/Futsal and the share sheet opens, so it can go straight to Google Drive or e-mail. */
    private void saveBackup(String text, String name) {
        try {
            byte[] bytes = text.getBytes("UTF-8");
            Uri uri;
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
                cv.put(MediaStore.Downloads.MIME_TYPE, "application/json");
                cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Futsal");
                uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) throw new IllegalStateException("no uri");
                OutputStream os = getContentResolver().openOutputStream(uri);
                if (os == null) throw new IllegalStateException("no stream");
                os.write(bytes);
                os.close();
                Toast.makeText(this, "Kopija je spremljena u Preuzimanja/Futsal.", Toast.LENGTH_SHORT).show();
            } else {
                uri = null;
            }
            Intent i = new Intent(Intent.ACTION_SEND);
            i.putExtra(Intent.EXTRA_SUBJECT, "Futsal Ekipe – sigurnosna kopija");
            if (uri != null) {
                i.setType("application/json");
                i.putExtra(Intent.EXTRA_STREAM, uri);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } else {
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT, text);
            }
            startActivity(Intent.createChooser(i, "Spremi kopiju (Google Disk, e-mail…)"));
        } catch (Exception e) {
            Toast.makeText(this, "Kopija se nije mogla spremiti.", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveAndShare(String base64) {
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            pendingImage = base64;
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, STORAGE_REQUEST);
            return;
        }
        try {
            byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, "futsal-ekipe-" + System.currentTimeMillis() + ".jpg");
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            if (Build.VERSION.SDK_INT >= 29) cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Futsal");
            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new IllegalStateException("no uri");
            OutputStream os = getContentResolver().openOutputStream(uri);
            if (os == null) throw new IllegalStateException("no stream");
            os.write(bytes);
            os.close();
            Toast.makeText(this, "Slika je spremljena u Galeriju (Futsal).", Toast.LENGTH_SHORT).show();
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("image/jpeg");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Podijeli ekipe"));
        } catch (Exception e) {
            Toast.makeText(this, "Slika se nije mogla spremiti.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == STORAGE_REQUEST && pendingImage != null) {
            String img = pendingImage;
            pendingImage = null;
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) saveAndShare(img);
            else Toast.makeText(this, "Bez dopuštenja slika se ne može spremiti.", Toast.LENGTH_SHORT).show();
        }
    }
}
