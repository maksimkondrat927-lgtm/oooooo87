package ua.geocat.field;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.webkit.*;
import android.widget.Toast;
import android.util.Base64;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> chooser;
    private byte[] pending;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        setContentView(web);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        web.addJavascriptInterface(this,"GeoFiles");
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}
            @Override public void onPageFinished(WebView w,String url){
                if(!url.equals("file:///android_asset/index.html"))return;
                w.evaluateJavascript("if(!window.gcHook){window.gcHook=true;document.addEventListener('click',async e=>{let a=e.target.closest('a[download]');if(!a||!a.href.startsWith('blob:'))return;e.preventDefault();try{let b=await(await fetch(a.href)).blob(),r=new FileReader();r.onload=()=>GeoFiles.writeFile(a.download,b.type,r.result.split(',')[1]);r.onerror=()=>alert('Помилка експорту');r.readAsDataURL(b)}catch(err){alert('Помилка експорту')}} ,true)}",null);
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onShowFileChooser(WebView w,ValueCallback<Uri[]> callback,FileChooserParams params){
                if(chooser!=null)chooser.onReceiveValue(null);
                chooser=callback;
                try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),1);}
                catch(Exception e){chooser=null;callback.onReceiveValue(null);}
                return true;
            }
        });
        web.loadUrl("file:///android_asset/index.html");
    }
    @JavascriptInterface public void writeFile(String name,String mime,String data){
        runOnUiThread(()->{
            if(pending!=null)return;
            try{
                pending=Base64.decode(data,Base64.DEFAULT);
                Intent out=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE);
                out.setType(mime.split(";")[0].contains("/")?mime.split(";")[0]:"application/octet-stream");
                startActivityForResult(out.putExtra(Intent.EXTRA_TITLE,name),2);
            }catch(Exception e){pending=null;message("Помилка експорту");}
        });
    }
    private void message(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override protected void onActivityResult(int code,int result,Intent intent){
        super.onActivityResult(code,result,intent);
        Uri uri=result==RESULT_OK && intent!=null?intent.getData():null;
        if(code==1 && chooser!=null){
            chooser.onReceiveValue(uri==null?null:new Uri[]{uri});
            chooser=null;
        }
        if(code==2){
            byte[] bytes=pending;
            pending=null;
            if(uri==null||bytes==null)return;
            new Thread(()->{
                try{
                    try(OutputStream os=getContentResolver().openOutputStream(uri,"wt")){os.write(bytes);}
                    runOnUiThread(()->message("Файл збережено"));
                }catch(Exception e){runOnUiThread(()->message("Помилка запису"));}
            }).start();
        }
    }
    @Override public void onBackPressed(){
        web.evaluateJavascript("(()=>{let d=document.querySelector('dialog[open]');if(d){d.close();return true}return false})()",r->{if(!"true".equals(r))moveTaskToBack(true);});
    }
}
