package mx.bibliapeshitta.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.webkit.*;
import android.widget.*;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewAssetLoader.AssetsPathHandler;
import androidx.webkit.WebViewClientCompat;
import androidx.webkit.WebResourceRequestCompat;
import androidx.webkit.WebResourceErrorCompat;
import android.webkit.WebResourceResponse;
import org.json.*;
import java.util.*;

public class MainActivity extends Activity {
    static final String HOME="https://appassets.androidplatform.net/assets/docs/index.html";
    WebView view;
    ValueCallback<android.net.Uri[]> fileCallback;
    final int FILE_PICK=721, NOTIFY_PERMISSION=722;
    String pendingAction="";
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("biblia", "Recordatorios Biblia Peshitta", NotificationManager.IMPORTANCE_DEFAULT));
        receiveIntent(getIntent());
        view=new WebView(this);
        view.setBackgroundColor(android.graphics.Color.rgb(250,250,247));
        view.getSettings().setJavaScriptEnabled(true);
        view.getSettings().setDomStorageEnabled(true);
        view.getSettings().setAllowFileAccess(false);
        view.getSettings().setAllowContentAccess(true);
        view.addJavascriptInterface(new Bridge(),"AndroidPeshitta");
        WebViewAssetLoader loader=new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/",new AssetsPathHandler(this)).build();
        view.setWebViewClient(new WebViewClientCompat(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,android.webkit.WebResourceRequest req){
                return loader.shouldInterceptRequest(req.getUrl());
            }
            @Override public void onPageFinished(WebView v,String url){
                if(!url.startsWith("https://appassets.androidplatform.net/"))return;
                runOnUiThread(()->v.evaluateJavascript("window.dispatchEvent(new Event('peshitta-android'))",null));
            }
        });
        view.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onShowFileChooser(WebView v,ValueCallback<android.net.Uri[]> callback,FileChooserParams params){
                if(fileCallback!=null)fileCallback.onReceiveValue(null);
                fileCallback=callback;
                Intent intent=new Intent(Intent.ACTION_GET_CONTENT);
                intent.setType("*/*");intent.addCategory(Intent.CATEGORY_OPENABLE);
                startActivityForResult(Intent.createChooser(intent,"Selecciona tu edición Peshitta"),FILE_PICK);
                return true;
            }
        });
        setContentView(view);
        view.loadUrl(HOME);
        if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFY_PERMISSION);
    }
    void receiveIntent(Intent i){
        if(i!=null&&i.hasExtra("peshitta-action")){
            JSONObject o=new JSONObject();
            try {o.put("accion",i.getStringExtra("peshitta-action"));o.put("ruta",i.getStringExtra("peshitta-route"));}catch(Exception ignored){}
            pendingAction=o.toString();
        }
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);receiveIntent(intent);
        if(view!=null)view.evaluateJavascript("window.dispatchEvent(new Event('peshitta-android'))",null);
    }
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);
        if(req==FILE_PICK&&fileCallback!=null){
            fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result,data));
            fileCallback=null;
        }
    }
    @Override public void onBackPressed(){
        if(view.canGoBack())view.goBack(); else super.onBackPressed();
    }
    public class Bridge {
        @JavascriptInterface public String permiso(){
            if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                return "denied";
            return "granted";
        }
        @JavascriptInterface public String tomarAccion(){String result=pendingAction;pendingAction="";return result;}
        @JavascriptInterface public void programar(String json){
            try{
                JSONArray arr=new JSONArray(json);
                getSharedPreferences("avisos",MODE_PRIVATE).edit().putString("plan",json).apply();
                AvisoReceiver.programar(MainActivity.this,arr);
            }catch(Exception e){android.util.Log.e("Peshitta","No se pudo programar",e);}
        }
        @JavascriptInterface public void detener(){
            getSharedPreferences("avisos",MODE_PRIVATE).edit().remove("plan").apply();
            AvisoReceiver.detener(MainActivity.this);
        }
    }
}
