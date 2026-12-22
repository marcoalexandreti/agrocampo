package br.com.agrocampo.offline;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public final class MainActivity extends Activity implements LocationListener {
    private WebView web;
    private LocationManager lm;
    private ValueCallback<Uri[]> chooser;
    private String pendingExport;
    private boolean gpsActive;
    private static final int LOCATION=1, EXPORT=2, PICK=3;
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(Color.rgb(24,67,46));
        getWindow().setNavigationBarColor(Color.rgb(24,67,46));
        lm=(LocationManager)getSystemService(Context.LOCATION_SERVICE);
        web=new WebView(this);
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true);
        s.setBlockNetworkLoads(true); s.setAllowFileAccess(false); s.setAllowContentAccess(true);
        web.addJavascriptInterface(new Bridge(),"AndroidBridge");
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r){return true;}
            @Override public boolean shouldOverrideUrlLoading(WebView v,String url){return true;}
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams p){
                if(chooser!=null)chooser.onReceiveValue(null);
                chooser=cb;
                try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK);return true;}
                catch(Exception e){chooser.onReceiveValue(null);chooser=null;return false;}
            }
            @Override public boolean onJsAlert(WebView v,String url,String msg,JsResult result){return super.onJsAlert(v,url,msg,result);}
        });
        setContentView(web);web.loadUrl("file:///android_asset/index.html");
    }
    private void js(String code){if(web!=null)web.evaluateJavascript(code,null);}
    private void error(String message){js("window.gpsError("+JSONObject.quote(message)+")");}
    private void startGps(){
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},LOCATION);return;
        }
        try{
            if(lm==null||!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)){js("window.gpsPaused()");error("Ative a localização precisa do Android.");return;}
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,this);
            gpsActive=true;
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }catch(Exception e){js("window.gpsPaused()");error("Não foi possível iniciar o GPS: "+e.getMessage());}
    }
    private void stopGps(boolean notify){
        if(gpsActive&&lm!=null)try{lm.removeUpdates(this);}catch(Exception ignored){}
        gpsActive=false;getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(notify)js("window.gpsPaused()");
    }
    @Override public void onLocationChanged(Location l){
        if(!gpsActive||!l.hasAccuracy())return;
        js("window.gpsUpdate("+l.getLatitude()+","+l.getLongitude()+","+l.getAccuracy()+","+l.getTime()+")");
    }
    @Override public void onProviderDisabled(String p){stopGps(true);error("GPS desligado no Android.");}
    @Override public void onProviderEnabled(String p){}
    @Override public void onStatusChanged(String p,int status,Bundle extras){}
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){
        super.onRequestPermissionsResult(r,p,g);
        if(r==LOCATION){if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)startGps();else{js("window.gpsPaused()");error("Conceda localização precisa para medir áreas.");}}
    }
    @Override protected void onPause(){super.onPause();if(gpsActive)stopGps(true);}
    @Override protected void onDestroy(){stopGps(false);mapGeneration++;mapWorkers.shutdownNow();fileWorker.shutdownNow();synchronized(mbLock){if(mbDb!=null){mbDb.close();mbDb=null;}}if(web!=null){web.removeJavascriptInterface("AndroidBridge");web.destroy();web=null;}super.onDestroy();}
    // Only the official authenticated World Imagery endpoint is contacted.
    // Tiles are returned in memory to the current visible viewport, never archived.
    private volatile int mapGeneration=0;
    private final java.util.concurrent.ExecutorService mapWorkers=java.util.concurrent.Executors.newFixedThreadPool(4);
    private final java.util.concurrent.ExecutorService fileWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private final Object mbLock=new Object();
    private android.database.sqlite.SQLiteDatabase mbDb;
    private String mbScheme="tms";
    private static final int MB_PICK=4;
    private static final long MB_MAX=1024L*1024*1024;
    private static final int TILE_MAX=4*1024*1024;

    private void tileReply(int generation,int id,String data,String error){
        if(generation!=mapGeneration)return;
        runOnUiThread(()->{if(generation==mapGeneration)js("window.hybridTileResult("+generation+","+id+","+JSONObject.quote(data)+","+JSONObject.quote(error)+")");});
    }
    private static byte[] limitedRead(java.io.InputStream in,int max) throws java.io.IOException{
        java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] b=new byte[8192];int n;
        while((n=in.read(b))!=-1){if(out.size()+n>max)throw new java.io.IOException("Imagem excede o limite");out.write(b,0,n);}return out.toByteArray();
    }
    private static String imageData(byte[] b){
        if(b==null||b.length<12||b.length>TILE_MAX)return null;
        String mime;
        if((b[0]&255)==0x89&&b[1]==0x50&&b[2]==0x4e&&b[3]==0x47)mime="image/png";
        else if((b[0]&255)==0xff&&(b[1]&255)==0xd8)mime="image/jpeg";
        else if(b[0]=='R'&&b[1]=='I'&&b[2]=='F'&&b[3]=='F'&&b[8]=='W'&&b[9]=='E'&&b[10]=='B'&&b[11]=='P')mime="image/webp";
        else return null;
        return "data:"+mime+";base64,"+android.util.Base64.encodeToString(b,android.util.Base64.NO_WRAP);
    }
    private void requestTile(String source,int z,int x,int y,String token,int generation,int id){
        if(generation!=mapGeneration)return;
        if(z<0||z>23||x<0||y<0||x>=(1<<z)||y>=(1<<z)){tileReply(generation,id,"","SEM_TILE");return;}
        if(!"esri".equals(source)&&!"mbtiles".equals(source)){tileReply(generation,id,"","Fonte inválida");return;}
        if("esri".equals(source)&&(token==null||token.trim().isEmpty()||token.length()>8192)){tileReply(generation,id,"","AUTORIZACAO");return;}
        mapWorkers.execute(()->{
            if(generation!=mapGeneration)return;
            try{
                byte[] bytes;
                if("mbtiles".equals(source)){
                    synchronized(mbLock){
                        if(mbDb==null){tileReply(generation,id,"","SEM_TILE");return;}
                        int row="xyz".equals(mbScheme)?y:(1<<z)-1-y;
                        try(android.database.Cursor c=mbDb.rawQuery("SELECT tile_data FROM tiles WHERE zoom_level=? AND tile_column=? AND tile_row=? LIMIT 1",new String[]{Integer.toString(z),Integer.toString(x),Integer.toString(row)})){
                            if(!c.moveToFirst()){tileReply(generation,id,"","SEM_TILE");return;}bytes=c.getBlob(0);
                        }
                    }
                }else{
                    String path="https://ibasemaps-api.arcgis.com/arcgis/rest/services/World_Imagery/MapServer/tile/"+z+"/"+y+"/"+x+"?token="+java.net.URLEncoder.encode(token,"UTF-8");
                    javax.net.ssl.HttpsURLConnection con=(javax.net.ssl.HttpsURLConnection)new java.net.URL(path).openConnection();
                    con.setConnectTimeout(6500);con.setReadTimeout(8500);con.setInstanceFollowRedirects(false);con.setUseCaches(false);con.setRequestProperty("Cache-Control","no-store, no-cache");con.setRequestProperty("Accept","image/*");con.setRequestProperty("User-Agent","AgroCampo/3.2 Android");
                    try{
                        int status=con.getResponseCode();
                        if(status==401||status==403||status==498||status==499){tileReply(generation,id,"","AUTORIZACAO");return;}
                        if(status==429){tileReply(generation,id,"","LIMITE");return;}
                        if(status==404){tileReply(generation,id,"","SEM_TILE");return;}
                        if(status!=200){tileReply(generation,id,"","SERVICO");return;}
                        try(java.io.InputStream in=con.getInputStream()){bytes=limitedRead(in,TILE_MAX);}
                    }finally{con.disconnect();}
                }
                String image=imageData(bytes);
                if(image==null){tileReply(generation,id,"","esri".equals(source)?"AUTORIZACAO":"SEM_TILE");return;}
                tileReply(generation,id,image,"");
            }catch(Exception e){tileReply(generation,id,"","INDISPONIVEL");}
        });
    }
    private java.io.File mbFile(){return new java.io.File(getFilesDir(),"offline.mbtiles");}
    private String mbMeta(android.database.sqlite.SQLiteDatabase db,String key,String fallback){
        try(android.database.Cursor c=db.rawQuery("SELECT value FROM metadata WHERE name=? LIMIT 1",new String[]{key})){return c.moveToFirst()?c.getString(0):fallback;}catch(Exception e){return fallback;}
    }
    private JSONObject inspectMB(android.database.sqlite.SQLiteDatabase db) throws Exception{
        String format=mbMeta(db,"format","").toLowerCase(java.util.Locale.ROOT);
        if(format.equals("pbf")||format.equals("mvt"))throw new Exception("Pacote vetorial não suportado. Use MBTiles raster.");
        if(!format.isEmpty()&&!format.equals("png")&&!format.equals("jpg")&&!format.equals("jpeg")&&!format.equals("webp"))throw new Exception("Formato raster MBTiles não suportado.");
        int min,max;try(android.database.Cursor c=db.rawQuery("SELECT min(zoom_level),max(zoom_level) FROM tiles",null)){
            if(!c.moveToFirst()||c.isNull(0)||c.isNull(1))throw new Exception("Pacote sem imagens.");min=c.getInt(0);max=c.getInt(1);
        }
        if(min<0||max>23||min>max)throw new Exception("Níveis de zoom incompatíveis.");
        try(android.database.Cursor c=db.rawQuery("SELECT tile_data FROM tiles LIMIT 1",null)){if(!c.moveToFirst()||imageData(c.getBlob(0))==null)throw new Exception("Pacote sem imagens PNG/JPEG/WebP válidas.");}
        String scheme=mbMeta(db,"scheme","tms").toLowerCase(java.util.Locale.ROOT);if(!scheme.equals("xyz"))scheme="tms";
        JSONObject info=new JSONObject();info.put("name",mbMeta(db,"name","Mapa offline"));info.put("minzoom",min);info.put("maxzoom",max);info.put("scheme",scheme);info.put("attribution",mbMeta(db,"attribution",""));
        String bounds=mbMeta(db,"bounds","");try{String[] b=bounds.split(",");if(b.length==4){org.json.JSONArray a=new org.json.JSONArray();for(String item:b)a.put(Double.parseDouble(item));if(a.getDouble(0)>=-180&&a.getDouble(2)<=180&&a.getDouble(1)>=-85.05112878&&a.getDouble(3)<=85.05112878&&a.getDouble(0)<a.getDouble(2)&&a.getDouble(1)<a.getDouble(3))info.put("bounds",a);}}catch(Exception ignored){}
        return info;
    }
    private void mbReply(boolean ok,String message,JSONObject details){runOnUiThread(()->js("window.mbtilesStatus("+ok+","+JSONObject.quote(message)+","+(details==null?"null":details.toString())+")"));}
    private void loadMB(){
        fileWorker.execute(()->{synchronized(mbLock){
            if(!mbFile().isFile()){mbReply(true,"Sem pacote",null);return;}
            try{if(mbDb!=null)mbDb.close();mbDb=android.database.sqlite.SQLiteDatabase.openDatabase(mbFile().getPath(),null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY|android.database.sqlite.SQLiteDatabase.NO_LOCALIZED_COLLATORS);JSONObject info=inspectMB(mbDb);mbScheme=info.getString("scheme");mbReply(true,"Pacote local carregado",info);}
            catch(Exception e){if(mbDb!=null){mbDb.close();mbDb=null;}mbReply(false,"Não foi possível abrir o MBTiles local: "+e.getMessage(),null);}
        }});
    }
    private void importMB(Uri uri){
        fileWorker.execute(()->{
            java.io.File tmp=new java.io.File(getFilesDir(),"offline-import.tmp");java.io.File old=new java.io.File(getFilesDir(),"offline-old.mbtiles");
            try{
                try(java.io.InputStream in=getContentResolver().openInputStream(uri);java.io.FileOutputStream out=new java.io.FileOutputStream(tmp)){
                    if(in==null)throw new Exception("Arquivo indisponível.");byte[] buf=new byte[65536];long total=0;int n;while((n=in.read(buf))!=-1){total+=n;if(total>MB_MAX)throw new Exception("Pacote excede 1 GB.");out.write(buf,0,n);}
                }
                JSONObject info;try(android.database.sqlite.SQLiteDatabase check=android.database.sqlite.SQLiteDatabase.openDatabase(tmp.getPath(),null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY|android.database.sqlite.SQLiteDatabase.NO_LOCALIZED_COLLATORS)){info=inspectMB(check);}
                synchronized(mbLock){
                    if(mbDb!=null){mbDb.close();mbDb=null;}
                    if(old.exists())old.delete();if(mbFile().exists()&&!mbFile().renameTo(old))throw new Exception("Não foi possível substituir pacote anterior.");
                    if(!tmp.renameTo(mbFile())){old.renameTo(mbFile());throw new Exception("Não foi possível salvar o pacote.");}
                    mbDb=android.database.sqlite.SQLiteDatabase.openDatabase(mbFile().getPath(),null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY|android.database.sqlite.SQLiteDatabase.NO_LOCALIZED_COLLATORS);
                    mbScheme=info.getString("scheme");old.delete();
                }
                mbReply(true,"Pacote MBTiles importado",info);
            }catch(Exception e){tmp.delete();mbReply(false,"Falha na importação: "+e.getMessage(),null);}
        });
    }
    private void deleteMB(){fileWorker.execute(()->{synchronized(mbLock){if(mbDb!=null){mbDb.close();mbDb=null;}if(mbFile().exists()&&!mbFile().delete()){mbReply(false,"Não foi possível remover o pacote.",null);return;}mbReply(true,"Pacote removido",null);}});}
    private final class Bridge {
        @JavascriptInterface public void cancelMapTiles(int generation){mapGeneration=generation;}
        @JavascriptInterface public void requestMapTile(String source,int z,int x,int y,String token,int generation,int id){requestTile(source,z,x,y,token,generation,id);}
        @JavascriptInterface public void getMBTilesInfo(){loadMB();}
        @JavascriptInterface public void removeMBTiles(){deleteMB();}
        @JavascriptInterface public void importMBTiles(){runOnUiThread(()->{try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,MB_PICK);mbReply(false,"Selecione o arquivo MBTiles; a importação pode levar alguns minutos.",null);}catch(Exception e){mbReply(false,"Não foi possível selecionar o pacote.",null);}});}

        @JavascriptInterface public void startGPS(){runOnUiThread(()->startGps());}
        @JavascriptInterface public void stopGPS(){runOnUiThread(()->stopGps(false));}
        @JavascriptInterface public String loadState(){return getSharedPreferences("agrocampo",MODE_PRIVATE).getString("state","null");}
        @JavascriptInterface public void saveState(String state){getSharedPreferences("agrocampo",MODE_PRIVATE).edit().putString("state",state).apply();}
        @JavascriptInterface public void exportFile(String name,String mime,String data){
            runOnUiThread(()->{if(pendingExport!=null){Toast.makeText(MainActivity.this,"Aguarde a exportação atual.",Toast.LENGTH_SHORT).show();return;}
            pendingExport=data;
            try{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(mime);i.putExtra(Intent.EXTRA_TITLE,name);startActivityForResult(i,EXPORT);}
            catch(Exception e){pendingExport=null;Toast.makeText(MainActivity.this,"Não foi possível abrir o salvamento.",Toast.LENGTH_LONG).show();}});
        }
    }
    @Override protected void onActivityResult(int r,int result,Intent data){
        super.onActivityResult(r,result,data);
        if(r==MB_PICK&&result==RESULT_OK&&data!=null&&data.getData()!=null){mbReply(false,"Importando pacote local…",null);importMB(data.getData());}
        if(r==PICK&&chooser!=null){chooser.onReceiveValue(result==RESULT_OK&&data!=null&&data.getData()!=null?new Uri[]{data.getData()}:null);chooser=null;}
        if(r==EXPORT){String contents=pendingExport;pendingExport=null;if(result==RESULT_OK&&data!=null&&data.getData()!=null&&contents!=null){
            try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){if(out==null)throw new Exception("Destino indisponível");out.write(contents.getBytes(StandardCharsets.UTF_8));Toast.makeText(this,"Arquivo salvo.",Toast.LENGTH_SHORT).show();}
            catch(Exception e){Toast.makeText(this,"Erro ao salvar: "+e.getMessage(),Toast.LENGTH_LONG).show();}
        }}
    }
}
