package com.crazycoins.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.graphics.Color;
import android.view.Gravity;

public class MainActivity extends Activity {
    private WebView webView;
    private ProgressBar progress;
    private TextView error;
    private static final String HOME = "https://crazy-coins.vercel.app/";

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(Color.rgb(16,24,45));
        getWindow().setNavigationBarColor(Color.rgb(16,24,45));
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(16,24,45));
        webView = new WebView(this);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadsImagesAutomatically(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setUserAgentString(s.getUserAgentString() + " CrazyCoinsAndroid/1.0");
        webView.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String host = r.getUrl().getHost();
                if (host != null && (host.equals("crazy-coins.vercel.app") || host.endsWith(".supabase.co"))) return false;
                return false;
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, android.webkit.WebResourceError e) {
                if (r.isForMainFrame()) error.setVisibility(View.VISIBLE);
            }
            @Override public void onPageFinished(WebView v, String url) { progress.setVisibility(View.GONE); error.setVisibility(View.GONE); }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int p) { progress.setProgress(p); if (p >= 100) progress.setVisibility(View.GONE); else progress.setVisibility(View.VISIBLE); }
        });
        root.addView(webView, new FrameLayout.LayoutParams(-1,-1));
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(-1, 5, Gravity.TOP);
        root.addView(progress, pp);
        error = new TextView(this);
        error.setText("Unable to load Crazy Coins. Check your internet connection and try again.");
        error.setTextColor(Color.WHITE); error.setGravity(Gravity.CENTER); error.setPadding(32,32,32,32);
        error.setBackgroundColor(Color.rgb(16,24,45)); error.setVisibility(View.GONE);
        root.addView(error, new FrameLayout.LayoutParams(-1,-1));
        setContentView(root);
        if (saved == null) webView.loadUrl(HOME); else webView.restoreState(saved);
    }
    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); webView.saveState(out); }
    @Override public void onBackPressed() { if (webView != null && webView.canGoBack()) webView.goBack(); else super.onBackPressed(); }
    @Override protected void onDestroy() { if (webView != null) webView.destroy(); super.onDestroy(); }
}
