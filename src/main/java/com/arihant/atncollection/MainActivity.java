package com.arihant.atncollection;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.provider.ContactsContract;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final int REQ_PICK_CONTACT = 1001;
    private static final int REQ_FILE_CHOOSER = 1002;
    private static final int REQ_READ_CONTACTS = 1003;
    private static final String KEY_CONTACT_TARGET = "pending_contact_target";
    private static final String APP_VERSION = "9.1";

    private WebView webView;
    private String pendingContactTarget = "party";
    private ValueCallback<Uri[]> filePathCallback = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0f766e"));
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#f1f5f9"));
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        root.addView(webView);
        setContentView(root);

        // Handle Android 15/16 edge-to-edge & keyboard insets cleanly
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                Insets ime = insets.getInsets(WindowInsets.Type.ime());
                int bottom = Math.max(bars.bottom, ime.bottom);
                v.setPadding(bars.left, bars.top, bars.right, bottom);
            } else {
                v.setPadding(
                        insets.getSystemWindowInsetLeft(),
                        insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(),
                        insets.getSystemWindowInsetBottom()
                );
            }
            return insets;
        });

        configureWebView();

        if (savedInstanceState != null) {
            pendingContactTarget = savedInstanceState.getString(KEY_CONTACT_TARGET, "party");
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl("file:///android_asset/index.html");
        }
    }

    private void configureWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setTextZoom(100);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);

        webView.addJavascriptInterface(new AndroidBridge(), "ATNAndroid");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                return handleExternalUri(uri);
            }

            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleExternalUri(Uri.parse(url));
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("ATN Collection")
                        .setMessage(message)
                        .setPositiveButton("ठीक है", (dialog, which) -> result.confirm())
                        .setOnCancelListener(dialog -> result.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("पुष्टि करें")
                        .setMessage(message)
                        .setPositiveButton("हाँ", (dialog, which) -> result.confirm())
                        .setNegativeButton("नहीं", (dialog, which) -> result.cancel())
                        .setOnCancelListener(dialog -> result.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                try {
                    Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("*/*");
                    String[] mimeTypes = {"application/json", "text/plain", "application/octet-stream"};
                    intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
                    startActivityForResult(Intent.createChooser(intent, "बैकअप फ़ाइल चुनें"), REQ_FILE_CHOOSER);
                } catch (ActivityNotFoundException e) {
                    filePathCallback = null;
                    Toast.makeText(MainActivity.this, "फ़ाइल मैनेजर उपलब्ध नहीं है", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }
        });
    }

    private boolean handleExternalUri(Uri uri) {
        if (uri == null) return false;
        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase() : "";
        if ("file".equals(scheme) || "about".equals(scheme) || "data".equals(scheme)) {
            return false;
        }
        openExternalUrl(uri.toString());
        return true;
    }

    private void openExternalUrl(String url) {
        runOnUiThread(() -> {
            try {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (Exception e) {
                Toast.makeText(MainActivity.this, "इसे खोलने के लिए ऐप नहीं मिला", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void launchContactPicker(String target) {
        pendingContactTarget = (target != null && !target.isEmpty()) ? target : "party";
        runOnUiThread(() -> {
            try {
                Intent intent = new Intent(Intent.ACTION_PICK);
                intent.setDataAndType(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE
                );
                if (intent.resolveActivity(getPackageManager()) != null) {
                    startActivityForResult(intent, REQ_PICK_CONTACT);
                    return;
                }
                Intent fallback = new Intent(Intent.ACTION_PICK, ContactsContract.Contacts.CONTENT_URI);
                startActivityForResult(fallback, REQ_PICK_CONTACT);
            } catch (SecurityException se) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, REQ_READ_CONTACTS);
                } else {
                    Toast.makeText(MainActivity.this, "Contacts अनुमति आवश्यक है", Toast.LENGTH_SHORT).show();
                }
            } catch (Exception e) {
                Toast.makeText(MainActivity.this, "Phonebook नहीं खुल सका, नंबर हाथ से भरें", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_READ_CONTACTS) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                launchContactPicker(pendingContactTarget);
            } else {
                Toast.makeText(this, "Contacts की अनुमति नहीं मिली, नंबर हाथ से भरें", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void shareTextFile(String rawFilename, String content, String mimeType) {
        runOnUiThread(() -> {
            try {
                String safeName = (rawFilename == null || rawFilename.isEmpty())
                        ? "atn_export.csv"
                        : rawFilename.replaceAll("[^a-zA-Z0-9._-]", "_");
                File dir = new File(getCacheDir(), "exports");
                if (!dir.exists()) {
                    dir.mkdirs();
                }
                File outFile = new File(dir, safeName);
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    fos.write((content != null ? content : "").getBytes(StandardCharsets.UTF_8));
                    fos.flush();
                }

                Uri uri = ShareFileProvider.getUriForCacheFile(safeName);
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType(mimeType != null && !mimeType.isEmpty() ? mimeType : "text/csv");
                share.putExtra(Intent.EXTRA_STREAM, uri);
                share.putExtra(Intent.EXTRA_SUBJECT, safeName);
                share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(share, "फ़ाइल शेयर / सेव करें"));
            } catch (Exception e) {
                Toast.makeText(MainActivity.this, "फ़ाइल शेयर नहीं हो सकी: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void printCurrentPage(String jobName) {
        runOnUiThread(() -> {
            try {
                PrintManager printManager = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                if (printManager == null) {
                    Toast.makeText(MainActivity.this, "Print सेवा उपलब्ध नहीं है", Toast.LENGTH_SHORT).show();
                    return;
                }
                String title = (jobName != null && !jobName.isEmpty()) ? jobName : "ATN_Collection_Report";
                printManager.print(
                        title,
                        webView.createPrintDocumentAdapter(title),
                        new PrintAttributes.Builder().build()
                );
            } catch (Exception e) {
                Toast.makeText(MainActivity.this, "PDF प्रिंट शुरू नहीं हो सका", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQ_PICK_CONTACT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri contactUri = data.getData();
            String name = "";
            String number = "";
            String contactId = null;

            try (Cursor cursor = getContentResolver().query(contactUri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME);
                    int numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER);
                    int idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID);
                    if (nameIdx >= 0) name = cursor.getString(nameIdx);
                    if (numIdx >= 0) number = cursor.getString(numIdx);
                    if (idIdx >= 0) contactId = cursor.getString(idIdx);
                }
            } catch (SecurityException se) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, REQ_READ_CONTACTS);
                    return;
                }
            } catch (Exception e) {
                Toast.makeText(this, "संपर्क पढ़ने में दिक्कत आई", Toast.LENGTH_SHORT).show();
            }

            // Fallback: if Contacts.CONTENT_URI was returned without NUMBER column, query Phone table
            if ((number == null || number.trim().isEmpty()) && contactId != null) {
                try (Cursor phoneCursor = getContentResolver().query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER},
                        ContactsContract.CommonDataKinds.Phone.CONTACT_ID + " = ?",
                        new String[]{contactId},
                        null
                )) {
                    if (phoneCursor != null && phoneCursor.moveToFirst()) {
                        int nIdx = phoneCursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER);
                        if (nIdx >= 0) number = phoneCursor.getString(nIdx);
                    }
                } catch (Exception ignored) {
                }
            }

            if ((name == null || name.isEmpty()) && (number == null || number.isEmpty())) {
                Toast.makeText(this, "इस संपर्क में फ़ोन नंबर नहीं मिला", Toast.LENGTH_SHORT).show();
                return;
            }

            String js = "window.onAndroidContactPicked("
                    + JSONObject.quote(pendingContactTarget != null ? pendingContactTarget : "party") + ","
                    + JSONObject.quote(name != null ? name : "") + ","
                    + JSONObject.quote(number != null ? number : "") + ");";
            webView.evaluateJavascript(js, null);
        } else if (requestCode == REQ_FILE_CHOOSER) {
            if (filePathCallback != null) {
                Uri[] results = null;
                if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
                filePathCallback.onReceiveValue(results);
                filePathCallback = null;
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_CONTACT_TARGET, pendingContactTarget);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (webView != null) {
            webView.evaluateJavascript("typeof window.handleAndroidBack === 'function' ? window.handleAndroidBack() : false", value -> {
                if (!"true".equals(value)) {
                    runOnUiThread(MainActivity.super::onBackPressed);
                }
            });
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private class AndroidBridge {
        @JavascriptInterface
        public void pickContact(String target) {
            launchContactPicker(target);
        }

        @JavascriptInterface
        public void openUrl(String url) {
            openExternalUrl(url);
        }

        @JavascriptInterface
        public void printPage(String jobName) {
            printCurrentPage(jobName);
        }

        @JavascriptInterface
        public void shareCsv(String filename, String content) {
            shareTextFile(filename, content, "text/csv");
        }

        @JavascriptInterface
        public void shareFile(String filename, String content, String mimeType) {
            shareTextFile(filename, content, mimeType);
        }

        @JavascriptInterface
        public void showToast(String message) {
            runOnUiThread(() -> Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show());
        }

        @JavascriptInterface
        public String getAppVersion() {
            return APP_VERSION;
        }
    }
}
