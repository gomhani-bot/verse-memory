package kr.versememory.app;

import android.app.Activity;
import android.Manifest;
import android.content.pm.PackageManager;
import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer;
import android.speech.RecognitionListener;
import android.speech.SpeechRecognizer;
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
    private SpeechRecognizer recognizer;
    private MediaPlayer narrationPlayer;
    private boolean waitingForMicrophone;
    private static final int MICROPHONE_REQUEST = 21;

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
                if (recognizer != null || waitingForMicrophone || !PAGE.equals(webView.getUrl())) return;
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    waitingForMicrophone = true;
                    requestPermissions(new String[] {Manifest.permission.RECORD_AUDIO}, MICROPHONE_REQUEST);
                } else {
                    startSpeech();
                }
            });
        }

        @JavascriptInterface
        public void stopListening() {
            runOnUiThread(() -> {
                if (recognizer != null) recognizer.stopListening();
            });
        }

        @JavascriptInterface
        public void cancelListening() {
            runOnUiThread(() -> {
                waitingForMicrophone = false;
                disposeSpeech();
            });
        }

        @JavascriptInterface
        public void read(String text, String filename) {
            runOnUiThread(() -> {
                if (!PAGE.equals(webView.getUrl()) || text == null || text.isEmpty()) return;
                stopNarration();
                if (tts != null) tts.stop();
                if (!playNarration(filename, text)) speakText(text);
            });
        }
    }

    private boolean playNarration(String filename, String fallbackText) {
        if (filename == null || !filename.matches("[a-z0-9_-]+[.]mp3")) return false;
        try (AssetFileDescriptor asset = getAssets().openFd("narration/" + filename)) {
            MediaPlayer player = new MediaPlayer();
            narrationPlayer = player;
            player.setDataSource(asset.getFileDescriptor(), asset.getStartOffset(), asset.getLength());
            player.setOnPreparedListener(ready -> {
                if (narrationPlayer == ready) ready.start();
            });
            player.setOnCompletionListener(done -> {
                if (narrationPlayer == done) stopNarration();
            });
            player.setOnErrorListener((failed, what, extra) -> {
                if (narrationPlayer == failed) {
                    stopNarration();
                    speakText(fallbackText);
                }
                return true;
            });
            player.prepareAsync();
            return true;
        } catch (IOException | IllegalArgumentException | IllegalStateException ex) {
            stopNarration();
            return false;
        }
    }

    private void speakText(String text) {
        if (!koreanVoiceReady || tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "verse") == TextToSpeech.ERROR) {
            webView.evaluateJavascript("toast('한국어 음성 읽기를 사용할 수 없어요.')", null);
        }
    }

    private void stopNarration() {
        MediaPlayer previous = narrationPlayer;
        narrationPlayer = null;
        if (previous != null) previous.release();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode != MICROPHONE_REQUEST || !waitingForMicrophone) return;
        waitingForMicrophone = false;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            startSpeech();
        } else {
            speechResult("", "말로 암송하려면 말씀 암송 앱의 마이크 권한을 허용해 주세요.");
        }
    }

    private void startSpeech() {
        stopNarration();
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            speechResult("", "이 기기에서 음성 인식 서비스를 사용할 수 없어요.");
            return;
        }
        if (tts != null) tts.stop();
        SpeechRecognizer session = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer = session;
        session.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle parameters) { speechProgress(session, ""); }
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float level) {}
            @Override public void onBufferReceived(byte[] buffer) {}
            @Override public void onEndOfSpeech() {
                if (recognizer == session) webView.evaluateJavascript("window.finishVerseSpeech?.()", null);
            }
            @Override public void onEvent(int type, Bundle parameters) {}

            @Override public void onPartialResults(Bundle results) {
                speechProgress(session, recognizedText(results));
            }

            @Override public void onResults(Bundle results) {
                if (recognizer != session) return;
                String text = recognizedText(results);
                disposeSpeech();
                speechResult(text, text.trim().isEmpty() ? "말한 내용을 인식하지 못했어요." : "");
            }

            @Override public void onError(int error) {
                if (recognizer != session) return;
                disposeSpeech();
                String message;
                switch (error) {
                    case SpeechRecognizer.ERROR_NETWORK:
                    case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                        message = "음성 인식 연결이 끊겼어요. 인터넷을 확인하고 다시 시도해 주세요.";
                        break;
                    case SpeechRecognizer.ERROR_NO_MATCH:
                    case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                        message = "말한 내용을 인식하지 못했어요. 다시 말해 주세요.";
                        break;
                    case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                        message = "말씀 암송 앱의 마이크 권한을 확인해 주세요.";
                        break;
                    default:
                        message = "음성 인식을 끝내지 못했어요. 다시 시도해 주세요.";
                }
                speechResult("", message);
            }
        });
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR");
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        session.startListening(intent);
    }

    private static String recognizedText(Bundle results) {
        ArrayList<String> matches = results == null ? null : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return matches == null || matches.isEmpty() || matches.get(0) == null ? "" : matches.get(0);
    }

    private void speechProgress(SpeechRecognizer session, String text) {
        if (recognizer == session) {
            webView.evaluateJavascript("window.showVerseSpeech?.(" + JSONObject.quote(text) + ")", null);
        }
    }

    private void disposeSpeech() {
        SpeechRecognizer previous = recognizer;
        recognizer = null;
        if (previous != null) previous.destroy();
    }

    @Override
    protected void onStop() {
        super.onStop();
        stopNarration();
        if (tts != null) tts.stop();
        if (recognizer != null) {
            disposeSpeech();
            speechResult("", "음성 입력이 중단됐어요. 다시 시도해 주세요.");
        }
    }

    private void speechResult(String text, String message) {
        webView.evaluateJavascript("window.receiveVerseSpeech?.("
            + JSONObject.quote(text) + "," + JSONObject.quote(message) + ")", null);
    }

    @Override
    protected void onDestroy() {
        disposeSpeech();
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
