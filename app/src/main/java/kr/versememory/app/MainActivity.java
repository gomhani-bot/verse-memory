package kr.versememory.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.webkit.JavascriptInterface;
import java.util.ArrayList;
import java.util.Locale;
import org.json.JSONObject;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Collections;

public class MainActivity extends Activity {
    private static final String ORIGIN = "https://appassets.androidplatform.net";
    private static final String PAGE = ORIGIN + "/index.html";
    private WebView webView;
    private boolean hasResumed;
    private TextToSpeech tts;
    private boolean koreanVoiceReady;
    private boolean recognizing;
    private static final int SPEECH_REQUEST = 21;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        webView = new WebView(this);
        webView.setBackgroundColor(Color.rgb(250, 249, 247));
        webView.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            | (Build.VERSION.SDK_INT >= 26 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
        webView.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets safe = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                        | WindowInsets.Type.ime());
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            }
            return insets;
        });
        setContentView(webView);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setAllowFileAccess(false);
        webView.getSettings().setAllowContentAccess(false);
        webView.getSettings().setMediaPlaybackRequiresUserGesture(false);
        webView.addJavascriptInterface(new VerseVoice(), "VerseVoice");
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS && tts != null) {
                koreanVoiceReady = tts.setLanguage(Locale.KOREAN) >= TextToSpeech.LANG_AVAILABLE;
            }
        });
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !PAGE.equals(request.getUrl().toString());
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                String asset;
                String mime;
                switch (url) {
                    case PAGE: asset = "index.html"; mime = "text/html"; break;
                    case ORIGIN + "/verses.json": asset = "verses.json"; mime = "application/json"; break;
                    case ORIGIN + "/enhance.js": asset = "enhance.js"; mime = "text/javascript"; break;
                    case ORIGIN + "/frame.jpg": asset = "frame.jpg"; mime = "image/jpeg"; break;
                    case ORIGIN + "/voice.js": asset = "voice.js"; mime = "text/javascript"; break;
                    case ORIGIN + "/records.js": asset = "records.js"; mime = "text/javascript"; break;
                    default:
                        if (url.matches(ORIGIN.replace(".", "\\.") + "/armor/[1-6]\\.png")) {
                            asset = request.getUrl().getPath().substring(1);
                            mime = "image/png";
                            break;
                        }
                        if (url.matches(ORIGIN.replace(".", "\\.") + "/audio/[1-6]\\.mp3")) {
                            asset = request.getUrl().getPath().substring(1);
                            mime = "audio/mpeg";
                            break;
                        }
                        if (!"appassets.androidplatform.net".equals(request.getUrl().getHost())) return null;
                        return missing();
                }
                try {
                    return new WebResourceResponse(mime, mime.startsWith("image/") ? null : "UTF-8",
                        getAssets().open(asset));
                } catch (IOException ex) {
                    return missing();
                }
            }
        });
        webView.loadUrl(PAGE);
    }

    private final class VerseVoice {
        @JavascriptInterface
        public void listen() {
            runOnUiThread(() -> {
                if (recognizing || !PAGE.equals(webView.getUrl())) return;
                tts.stop();
                Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR");
                intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
                intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "성경 구절을 말해 주세요");
                try {
                    startActivityForResult(intent, SPEECH_REQUEST);
                    recognizing = true;
                } catch (ActivityNotFoundException ex) {
                    speechResult("", "이 기기에서 한국어 음성 인식 앱을 열 수 없어요.");
                }
            });
        }

        @JavascriptInterface
        public void read(String text) {
            runOnUiThread(() -> {
                if (!PAGE.equals(webView.getUrl()) || text == null || text.isEmpty()) return;
                if (!koreanVoiceReady || tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "verse") == TextToSpeech.ERROR) {
                    webView.evaluateJavascript("toast('한국어 음성 읽기를 사용할 수 없어요.')", null);
                }
            });
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != SPEECH_REQUEST) return;
        recognizing = false;
        if (resultCode != RESULT_OK || data == null) {
            speechResult("", "음성 입력이 끝나지 않았어요.");
            return;
        }
        ArrayList<String> matches = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        String text = matches == null || matches.isEmpty() ? "" : matches.get(0);
        speechResult(text, text.trim().isEmpty() ? "말한 내용을 인식하지 못했어요." : "");
    }

    private void speechResult(String text, String message) {
        webView.evaluateJavascript("window.receiveVerseSpeech?.("
            + JSONObject.quote(text) + "," + JSONObject.quote(message) + ")", null);
    }

    @Override
    protected void onDestroy() {
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }

    private static WebResourceResponse missing() {
        return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
            Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasResumed) {
            webView.evaluateJavascript("if(window.refreshVerseCatalog) refreshVerseCatalog(true)", null);
        }
        hasResumed = true;
    }
}
