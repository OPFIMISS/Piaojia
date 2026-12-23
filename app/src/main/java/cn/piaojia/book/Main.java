package cn.piaojia.book;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.provider.MediaStore;
import android.text.*;
import android.util.Base64;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.webkit.*;
import android.widget.*;
import androidx.fragment.app.FragmentActivity;
import androidx.biometric.*;
import androidx.core.content.FileProvider;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;


public final class Main extends FragmentActivity {
    private static final String SITE="https://piaojia.local/";
    private final ExecutorService work=Executors.newSingleThreadExecutor();
    private final ExecutorService online=Executors.newCachedThreadPool();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Runnable refresh=()->send("refresh",new JSONObject());
    private WebView web;
    private FrameLayout frame;
    private Book book;
    private SharedPreferences local;
    private volatile boolean locked,ready,foreground,dead;
    private final java.util.concurrent.atomic.AtomicBoolean gettingPig=new java.util.concurrent.atomic.AtomicBoolean();
    private final List<Runnable> deferred=new ArrayList<>();
    private long backgroundAt;
    private int top,bottom;
    private String route="",picking="",pass="";
    private final Map<String,Uri> ocrInputs=new ConcurrentHashMap<>();
    private JSONObject staged;
    private Nearby nearby;
    private final BroadcastReceiver updates=new BroadcastReceiver(){
        @Override public void onReceive(Context ctx,Intent intent){
            if(intent.getBooleanExtra("connection",false)){
                if(foreground&&!dead){checkAccess();verifyConnections();}
                return;
            }
            ui.removeCallbacks(refresh);ui.postDelayed(refresh,110);
        }
    };
    public void onCreate(Bundle b){
        super.onCreate(b);book=Book.get(this);local=getSharedPreferences("local",MODE_PRIVATE);
        route=getIntent().getStringExtra("route");if(route==null)route="";
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        getWindow().setStatusBarColor(Color.TRANSPARENT);getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if(Build.VERSION.SDK_INT>=29)getWindow().setNavigationBarContrastEnforced(false);
        frame=new FrameLayout(this);setContentView(frame);
        frame.setOnApplyWindowInsetsListener((v,insets)->{
            int ime=0;
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());top=safe.top;bottom=safe.bottom;
                ime=insets.getInsets(WindowInsets.Type.ime()).bottom;
            }else{top=insets.getSystemWindowInsetTop();bottom=insets.getSystemWindowInsetBottom();}
            frame.setPadding(0,0,0,ime);if(ime>0)bottom=0;applyInsets();return insets;
        });
        if(Build.VERSION.SDK_INT>=33)registerReceiver(updates,new IntentFilter(Book.CHANGED),RECEIVER_NOT_EXPORTED);else registerReceiver(updates,new IntentFilter(Book.CHANGED));
        long updated=getPackageManagerTimestamp();
        if(updated>local.getLong("updateSeen",0)){
            AccessState.settling();
            SharedPreferences.Editor e=local.edit().putLong("updateSeen",updated);
            e.putBoolean("afterUpdate",true);
            e.apply();
        }
        Maintenance.schedule(this);
        Feedback.channel(this);
        if(Vault.has(this,"pin"))lock();else open();
    }
    private long getPackageManagerTimestamp(){
        try{
            PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),0);
            return info.lastUpdateTime>info.firstInstallTime?info.lastUpdateTime:0;
        }catch(PackageManager.NameNotFoundException ignored){return 0;}
    }
    private void applyInsets(){
        if(web==null||!ready)return;
        float density=getResources().getDisplayMetrics().density;
        web.evaluateJavascript("document.documentElement.style.setProperty('--safe','"+Math.ceil(top/density)+"px');document.documentElement.style.setProperty('--bottom','"+Math.ceil(bottom/density)+"px')",null);
    }
    private void open(){
        locked=false;frame.removeAllViews();
        if(web!=null){web.setVisibility(View.VISIBLE);frame.addView(web);applyInsets();send("refresh",new JSONObject());dispatch();for(Runnable r:new ArrayList<>(deferred))r.run();deferred.clear();return;}
        web=new WebView(this);frame.addView(web,new FrameLayout.LayoutParams(-1,-1));web.setBackgroundColor(Color.TRANSPARENT);
        WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(false);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setAllowFileAccessFromFileURLs(false);settings.setAllowUniversalAccessFromFileURLs(false);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);settings.setTextZoom(100);settings.setSupportMultipleWindows(false);settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        web.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){return true;}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest request){
                try{
                    Uri url=request.getUrl();if(!url.toString().startsWith(SITE))throw new IOException();
                    String path=url.getPath().substring(1);
                    if(path.contains("..")||!path.matches("[a-zA-Z0-9_./-]+"))throw new IOException();
                    if(path.endsWith(".woff2"))return new WebResourceResponse("font/woff2",null,getAssets().open(path));
                    if(path.endsWith(".webp"))return new WebResourceResponse("image/webp",null,getAssets().open(path));
                    if(path.endsWith(".png"))return new WebResourceResponse("image/png",null,getAssets().open(path));
                    if(path.startsWith("pighub/")&&path.endsWith(".jpg"))return new WebResourceResponse("image/jpeg",null,getAssets().open(path));
                    if(path.equals("media/wall")||path.equals("media/avatar"))return new WebResourceResponse("image/jpeg",null,openFileInput(path.substring(6)+".jpg"));
                    String mime=path.endsWith("html")?"text/html":path.endsWith("css")?"text/css":path.endsWith(".js")?"application/javascript":path.endsWith(".svg")?"image/svg+xml":"application/octet-stream";
                    return new WebResourceResponse(mime,"utf-8",getAssets().open(path));
                }catch(Exception e){return new WebResourceResponse("text/plain","utf-8",404,"Unavailable",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}
            }
        });
        web.addJavascriptInterface(new Bridge(),"Pocket");web.loadUrl(SITE+"index.html");
    }
    void send(String event,JSONObject data){
        ui.post(()->{
            if(locked&&!dead&&!event.equals("mask")&&!event.equals("refresh")&&!event.equals("sync")){
                deferred.add(()->send(event,data));return;
            }
            if(!dead&&ready&&!locked&&web!=null)web.evaluateJavascript("window.receive&&window.receive("+JSONObject.quote(event)+","+data+")",null);});
    }
    void fail(String message){send("error",Book.json("message",message));}
    void done(String message){send("done",Book.json("message",message));}
    private void dispatch(){
        if(!route.isEmpty()&&ready&&!locked){send("route",Book.json("route",route));route="";}
    }
    protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);route=i.getStringExtra("route");if(route==null)route="";dispatch();}
    public void onBackPressed(){if(locked||!ready)moveTaskToBack(true);else web.evaluateJavascript("window.back()",null);}
    public void onConfigurationChanged(Configuration cfg){super.onConfigurationChanged(cfg);send("refresh",new JSONObject());}
    private void checkAccess(){
        Book.io.execute(()->{
            if(!foreground||dead)return;
            JSONObject state=AccessState.check(getApplicationContext());
            if(!state.optBoolean("recheck"))ui.removeCallbacks(verifyBinding);
            if(foreground&&!dead&&ready&&!locked)send("access",state);
        });
    }
    private final Runnable recheck=this::checkAccess;
    private final Runnable verifyBinding=()->{if(foreground&&!dead&&(!PageService.bound||!Capture.bound))checkAccess();};
    private void verifyConnections(){
        ui.removeCallbacks(verifyBinding);
        if(!foreground||dead||Capture.bound&&PageService.bound)return;
        for(long wait:new long[]{650,2400,5100,8700,13500})ui.postDelayed(verifyBinding,wait);
    }
    protected void onResume(){
        super.onResume();foreground=true;
        if(!locked&&backgroundAt>0&&Vault.has(this,"pin")){
            int timeout=book.cfg().optInt("relock",0);
            if(timeout>=0&&SystemClock.elapsedRealtime()-backgroundAt>=timeout*1000L)lock();
        }
        if(!locked&&web!=null)web.setVisibility(View.VISIBLE);
        backgroundAt=0;send("refresh",new JSONObject());
        checkAccess();verifyConnections();
    }
    protected void onPause(){foreground=false;ui.removeCallbacks(recheck);ui.removeCallbacks(verifyBinding);send("mask",new JSONObject());super.onPause();}
    protected void onStop(){
        super.onStop();backgroundAt=SystemClock.elapsedRealtime();
        if(Vault.has(this,"pin")&&web!=null)web.setVisibility(View.INVISIBLE);
        if(nearby!=null){nearby.close();nearby=null;send("sync",Book.json("type","stopped"));}
    }
    protected void onDestroy(){
        dead=true;ocrInputs.clear();unregisterReceiver(updates);if(nearby!=null)nearby.close();work.shutdown();online.shutdown();
        if(web!=null){frame.removeAllViews();web.removeJavascriptInterface("Pocket");web.destroy();web=null;}
        super.onDestroy();
    }
    private void lock(){
        locked=true;frame.removeAllViews();getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout root=new LinearLayout(this);root.setGravity(Gravity.CENTER);root.setOrientation(LinearLayout.VERTICAL);int p=Feedback.dp(this,36);root.setPadding(p,p,p,p);root.setBackgroundColor(0xFFF8EFE7);
        TextView title=Feedback.text(this,"票夹",32,0xFF332824);title.setTypeface(null,Typeface.BOLD);root.addView(title);
        TextView caption=Feedback.text(this,"输入密码查看账本",15,0xFF826958);caption.setPadding(0,p/2,0,p/2);root.addView(caption);
        EditText pin=new EditText(this);pin.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);pin.setGravity(Gravity.CENTER);pin.setImeOptions(EditorInfo.IME_ACTION_DONE);pin.setFilters(new InputFilter[]{new InputFilter.LengthFilter(12)});root.addView(pin,new LinearLayout.LayoutParams(-1,-2));
        Button enter=new Button(this);enter.setText("解锁");root.addView(enter,new LinearLayout.LayoutParams(-1,-2));
        enter.setOnClickListener(v->{
            if(System.currentTimeMillis()<local.getLong("retry",0)){caption.setText("请稍后再试");return;}
            enter.setEnabled(false);String input=pin.getText().toString();
            work.execute(()->{try{boolean ok=Vault.check(this,input);ui.post(()->{
                if(!locked||dead)return;
                if(ok){local.edit().remove("bad").remove("retry").apply();open();}
                else{int n=local.getInt("bad",0)+1;local.edit().putInt("bad",n).putLong("retry",n>=5?System.currentTimeMillis()+30000:0).apply();caption.setText(n>=5?"请在 30 秒后重试":"密码不正确");pin.setText("");enter.setEnabled(true);}
            });}catch(Exception e){ui.post(()->caption.setText("本机密钥不可用"));}});
        });
        pin.setOnEditorActionListener((v,a,e)->{enter.performClick();return true;});
        if(book.cfg().optBoolean("biometric")){
            Button bio=new Button(this);bio.setText("使用生物识别");bio.setOnClickListener(v->biometric());root.addView(bio,new LinearLayout.LayoutParams(-1,-2));
        }
        frame.addView(root);
    }
    void biometric(){
        try{
            androidx.biometric.BiometricPrompt prompt=new androidx.biometric.BiometricPrompt(this,ui::post,new androidx.biometric.BiometricPrompt.AuthenticationCallback(){
                @Override public void onAuthenticationSucceeded(androidx.biometric.BiometricPrompt.AuthenticationResult r){if(locked&&foreground)open();}
            });
            prompt.authenticate(new androidx.biometric.BiometricPrompt.PromptInfo.Builder().setTitle("解锁票夹").setNegativeButtonText("使用密码").build());
        }catch(Exception ignored){}
    }
    private void bars(JSONObject a){
        boolean light=!a.optBoolean("dark");if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController c=getWindow().getInsetsController();
            if(c!=null)c.setSystemBarsAppearance(light?WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS:0,WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
        }else{
            View v=getWindow().getDecorView();int f=v.getSystemUiVisibility();v.setSystemUiVisibility(light?f|View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR:f&~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
        boolean secure=a.optBoolean("private");
        if(Build.VERSION.SDK_INT>=33)setRecentsScreenshotEnabled(!secure);
        if(a.optBoolean("secret")||secure&&Build.VERSION.SDK_INT<33)getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    JSONObject status(){
        JSONObject state=AccessState.read(this),ai=new JSONObject(),dav=new JSONObject();
        try{ai=Providers.active(Providers.read(this));}catch(Exception ignored){Book.put(state,"credentialsUnavailable",true);}
        try{dav=Book.obj(Vault.read(this,"dav"));}catch(Exception ignored){Book.put(state,"credentialsUnavailable",true);}
        boolean night=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        boolean bankAlerts=local.getBoolean("bankAlerts",false);
        return Book.put(state,"bankAlerts",bankAlerts,"bankAvailable",bankAlerts&&Capture.smsPackage(this)!=null,"lastBank",local.getLong("lastBank",0),
            "windowOcr",local.getBoolean("windowOcr",false),"windowPage",local.getBoolean("windowPage",false),"windowEarly",local.getBoolean("windowEarly",false),
            "dark",night,"pin",Vault.has(this,"pin"),"ai",ai.has("key"),"profileId",ai.optString("id"),"providerName",ai.optString("name"),"url",ai.optString("url"),"model",ai.optString("model"),"dir",Backup.dir(this)!=null,"auto",Vault.has(this,"auto"),"dav",dav.has("password"),"davUrl",dav.optString("url"),"davUser",dav.optString("user"),"lastBackup",local.getLong("lastBackup",0),"backupFailed",local.getBoolean("backupFailed",false),"manufacturer",Build.MANUFACTURER,"os",Build.VERSION.RELEASE);
    }
    private void permissions(String type){
        try{
            String pkg="package:"+getPackageName();Intent i;
            switch(type){
                case "channel":Feedback.channel(this);i=new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()).putExtra(Settings.EXTRA_CHANNEL_ID,Feedback.CH);break;
                case "post":if(Build.VERSION.SDK_INT>=33&&!getSystemService(NotificationManager.class).areNotificationsEnabled()&&(!local.getBoolean("askedPost",false)||shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS))){
                    local.edit().putBoolean("askedPost",true).apply();requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},90);return;}
                    i=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());break;
                case "overlay":i=new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse(pkg));break;
                case "notice":i=new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);break;
                case "page":i=new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);break;
                case "power":i=new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);break;
                default:i=new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse(pkg));
            }
            startActivity(i);
        }catch(Exception e){fail("请在系统设置中手动开启");}
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(request,permissions,grants);
        if(request==90){checkAccess();send("refresh",new JSONObject());}
    }
    private boolean launchPicturePicker(Intent intent){
        try{
            startActivityForResult(intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),772);
            return true;
        }catch(ActivityNotFoundException|SecurityException|IllegalArgumentException unavailable){return false;}
    }
    void choose(String type,String password,String source){
        if(!picking.isEmpty())return;
        picking=type;pass=password;
        Intent it;
        if(type.equals("dir"))it=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        else if(type.equals("backup")||type.equals("csv")){
            boolean csv=type.equals("csv");it=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(csv?"text/csv":"application/octet-stream").putExtra(Intent.EXTRA_TITLE,"票夹-"+java.time.LocalDate.now()+(csv?".csv":".pjb"));
        }else{
            boolean image=type.equals("wall")||type.equals("avatar")||type.equals("ocr");
            if(image&&!"files".equals(source)){
                boolean multiple=type.equals("ocr");
                if(Build.VERSION.SDK_INT>=33&&!"gallery".equals(source)){
                    Intent photos=new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*");
                    if(multiple)photos.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX,MediaStore.getPickImagesMaxLimit());
                    if(launchPicturePicker(photos))return;
                }
                Intent gallery=new Intent(Intent.ACTION_PICK).setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,"image/*");
                if(launchPicturePicker(gallery.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,multiple)))return;
                Intent imageApp=new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
                if(launchPicturePicker(imageApp.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,multiple)))return;
            }
            it=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(image?"image/*":"*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,type.equals("ocr")||type.equals("files"));
        }
        try{startActivityForResult(it,772);}catch(Exception e){picking="";pass="";fail("没有可用的文件选择器");}
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);if(code!=772)return;
        String type=picking,password=pass;pass="";picking="";
        if(type.isEmpty()){fail("页面已重新加载，请再次选择文件");return;}
        if(result!=RESULT_OK||data==null)return;
        ArrayList<Uri> uris=new ArrayList<>();
        if(data.getClipData()!=null){ClipData clip=data.getClipData();for(int i=0;i<clip.getItemCount();i++)uris.add(clip.getItemAt(i).getUri());}
        else if(data.getData()!=null)uris.add(data.getData());
        uris.removeIf(u->u==null||!"content".equals(u.getScheme()));if(uris.isEmpty()){fail("未读到文件，请换一个相册或从文件管理器选择");return;}
        Uri first=uris.get(0);
        if(type.equals("dir")){
            try{
                getContentResolver().takePersistableUriPermission(first,data.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION));local.edit().putString("dir",first.toString()).apply();send("dir",new JSONObject());
            }catch(Exception e){fail("无法保留目录权限");}return;
        }
        send("start",Book.json("title",type.equals("ocr")?"正在识别图片":"正在处理文件"));
        work.execute(()->{
            try{
                Reader helper=new Reader(this);
                if(type.equals("wall")||type.equals("avatar")){send("media",helper.photo(first,type));return;}
                if(type.equals("ocr")||type.equals("files")){
                    ocrInputs.clear();
                    LocalOcr engine=type.equals("ocr")?helper.recognizer():null;JSONArray docs=new JSONArray();int failed=0;
                    try{for(int i=0;i<uris.size();i++){
                        send("progress",Book.json("text","正在处理 "+(i+1)+" / "+uris.size()));
                        try{
                            Uri input=uris.get(i);
                            JSONObject doc=engine==null?helper.sheet(input):helper.image(input,engine);
                            if(engine!=null){
                                String key=Book.uuid();ocrInputs.put(key,input);doc.put("key",key);
                            }
                            docs.put(doc);
                        }catch(Exception e){failed++;}
                    }}finally{if(engine!=null)engine.close();}
                    send("imported",Book.json("docs",docs,"failed",failed,"target",password));return;
                }
                if(type.equals("restore")){try(InputStream in=helper.open(first)){preview(password,Vault.readAll(in,40*1024*1024));}return;}
                if(type.equals("backup")||type.equals("csv")){
                    byte[] bytes=type.equals("csv")?Backup.csv(this):Vault.seal(password,Backup.archive(this));
                    try(OutputStream out=getContentResolver().openOutputStream(first,"wt")){out.write(bytes);}
                    done(type.equals("csv")?"已导出 CSV":"已保存加密备份");
                }
            }catch(LinkageError|OutOfMemoryError e){ocrInputs.clear();fail("本机识别资源不足，请减少图片数量后重试");}
            catch(Exception e){fail(type.equals("restore")?"密码不正确或备份已损坏":"文件处理失败，请检查格式与目录权限");}
        });
    }
    void preview(String password,byte[] data)throws Exception{
        staged=Vault.unpack(password,data);send("backups",Book.json("count",staged.getJSONArray("rows").length(),"time",staged.optLong("saved")));
    }
    private void changeIcon(String style){
        PackageManager pm=getPackageManager();
        String selected=switch(style){case "ink"->"Ink";case "jade"->"Jade";default->"Apricot";};
        String base=getPackageName()+".";
        pm.setComponentEnabledSetting(new ComponentName(this,base+selected),PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP);
        for(String item:new String[]{"Apricot","Ink","Jade"})if(!item.equals(selected))
            pm.setComponentEnabledSetting(new ComponentName(this,base+item),PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP);
    }
    private JSONObject pigImage(JSONObject request,boolean share)throws Exception{
        String data=request.optString("data"),prefix="data:image/png;base64,";
        if(!data.startsWith(prefix)||data.length()>8*1024*1024)throw new IllegalArgumentException();
        byte[] bytes=Base64.decode(data.substring(prefix.length()),Base64.DEFAULT);
        if(bytes.length<128||bytes.length>4*1024*1024)throw new IllegalArgumentException();
        String title=request.optString("title","每日猪猪").replaceAll("[\\\\/:*?\"<>|\\r\\n]","_");
        if(title.isEmpty())title="每日猪猪";
        String name="票夹-每日猪猪-"+title+"-"+System.currentTimeMillis()+".png";
        if(share){
            File dir=new File(getCacheDir(),"shared");if(!dir.exists()&&!dir.mkdirs())throw new IOException();
            File file=new File(dir,name);try(FileOutputStream out=new FileOutputStream(file)){out.write(bytes);}
            Uri uri=FileProvider.getUriForFile(this,getPackageName()+".files",file);
            Intent intent=new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM,uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ui.post(()->{if(dead||locked)return;try{startActivity(Intent.createChooser(intent,"分享每日猪猪"));}catch(ActivityNotFoundException unavailable){fail("没有可用的分享应用");}});
            return Book.json("started",true);
        }
        if(Build.VERSION.SDK_INT>=29){
            ContentValues values=new ContentValues();values.put(MediaStore.Images.Media.DISPLAY_NAME,name);values.put(MediaStore.Images.Media.MIME_TYPE,"image/png");
            values.put(MediaStore.Images.Media.RELATIVE_PATH,Environment.DIRECTORY_PICTURES+"/票夹");values.put(MediaStore.Images.Media.IS_PENDING,1);
            Uri uri=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);if(uri==null)throw new IOException();
            try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException();out.write(bytes);}
            values.clear();values.put(MediaStore.Images.Media.IS_PENDING,0);getContentResolver().update(uri,values,null,null);
        }else{
            File dir=Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES+"/票夹");if(!dir.exists()&&!dir.mkdirs())throw new IOException();
            File file=new File(dir,name);try(FileOutputStream out=new FileOutputStream(file)){out.write(bytes);}
            MediaScannerConnection.scanFile(this,new String[]{file.getAbsolutePath()},new String[]{"image/png"},null);
        }
        return Book.json("saved",true);
    }
    public final class Bridge {
        @JavascriptInterface public String call(String name,String body){
            if(locked||dead)return "{\"error\":\"请先解锁\"}";
            try{JSONObject a=new JSONObject(body);JSONObject r=execute(name,a);return r==null?"{}":r.toString();}
            catch(IllegalArgumentException e){return Book.json("error","请核对填写的内容和 HTTPS 地址").toString();}
            catch(Exception e){return Book.json("error","操作失败，请检查设置和本机权限").toString();}
        }
    }
    private JSONObject execute(String op,JSONObject a)throws Exception{
        switch(op){
            case "read":
                JSONObject flags;
                try{flags=status();}catch(Exception ex){flags=Book.put(AccessState.read(this),"pin",Vault.has(this,"pin"),"credentialsUnavailable",true);}
                return Book.put(book.snapshot(false),"status",flags);
            case "checkAccess":
                ui.post(this::verifyConnections);
                return AccessState.check(getApplicationContext(),a.optBoolean("repair"));
            case "ackUpdate":local.edit().putBoolean("afterUpdate",false).apply();break;
            case "removePhoto":
                if("wall".equals(a.optString("type"))||"avatar".equals(a.optString("type")))deleteFile(a.getString("type")+".jpg");
                break;
            case "ready":
                ready=true;ui.post(this::applyInsets);
                // A service can connect between the initial snapshot and WebView readiness.
                checkAccess();
                String next=route;route="";return Book.json("route",next);
            case "assignAccount":return Book.json("saved",book.assignAccount(a));
            case "saveMerchant":return Book.json("saved",book.saveMerchant(a));
            case "saveMerchants":return Book.json("saved",book.saveMerchants(a.getJSONArray("items")));
            case "merchantDraft":
                return Book.json("n",MerchantDraft.forRow(book.getRow(a.getString("id")),System.currentTimeMillis()));
            case "pigGuest":
                if(!foreground||!gettingPig.compareAndSet(false,true))return Book.json("started",false);
                online.execute(()->{
                    try{send("pigGuest",PigGuest.today());}
                    catch(Exception|OutOfMemoryError unavailable){send("pigGuest",new JSONObject());}
                    finally{gettingPig.set(false);}
                });
                return Book.json("started",true);
            case "pigSite":
                ui.post(()->{
                    if(dead||locked||!foreground)return;
                    try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://pighub.top/#/")));}
                    catch(ActivityNotFoundException unavailable){fail("没有可用的浏览器");}
                });break;
            case "savePig":return pigImage(a,false);
            case "sharePig":return pigImage(a,true);
            case "recognitionLog":return RecognitionLog.read(this,a);
            case "copyAccess":
            case "copyLog":{
                String report=op.equals("copyAccess")?AccessState.report(this):
                        RecognitionLog.report(RecognitionLog.read(this,new JSONObject()).getJSONArray("events"),a.optString("id"));
                if(report.isEmpty())return Book.json("copied",false);
                ClipData clip=ClipData.newPlainText("票夹识别诊断","票夹 "+getPackageManager().getPackageInfo(getPackageName(),0).versionName+
                        " · Android "+Build.VERSION.SDK_INT+"\n"+report);
                if(Build.VERSION.SDK_INT>=33){
                    PersistableBundle extras=new PersistableBundle();
                    extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE,true);clip.getDescription().setExtras(extras);
                }
                getSystemService(android.content.ClipboardManager.class).setPrimaryClip(clip);
                return Book.json("copied",true);
            }
            case "update":{
                JSONObject prefs=a.optJSONObject("cfg"),old=prefs==null?null:book.cfg();
                book.update(a,false);
                if(prefs!=null&&(old.optBoolean("listen",true)!=prefs.optBoolean("listen",true)||
                        old.optBoolean("access",true)!=prefs.optBoolean("access",true))){
                    ui.post(()->{checkAccess();verifyConnections();});
                }
                break;
            }
            case "shield":ui.post(()->{if(a.optBoolean("visible"))getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);else if(!book.cfg().optBoolean("private")||Build.VERSION.SDK_INT>=33)getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);});break;
            case "bars":ui.post(()->bars(a));break;
            case "exit":ui.post(()->moveTaskToBack(true));break;
            case "tap":ui.post(()->{if(web!=null){if(a.optInt("level")>0)web.performHapticFeedback(a.optInt("level")==2?HapticFeedbackConstants.LONG_PRESS:HapticFeedbackConstants.KEYBOARD_TAP);if(a.optBoolean("sound"))web.playSoundEffect(SoundEffectConstants.CLICK);}});break;
            case "bankAlerts":
                local.edit().putBoolean("bankAlerts",a.optBoolean("enabled")).apply();break;
            case "windowOcr":
                if(Build.VERSION.SDK_INT<34)throw new IOException();
                local.edit().putBoolean("windowOcr",a.optBoolean("enabled"))
                    .putBoolean("windowPage",a.optBoolean("enabled")&&a.optBoolean("page"))
                    .putBoolean("windowEarly",a.optBoolean("enabled")&&a.optBoolean("early")).apply();break;
            case "checkOcr":
                work.execute(()->{
                    try{send("sampleOcr",new Reader(this).sample());}
                    catch(Exception|LinkageError|OutOfMemoryError e){send("sampleOcr",new JSONObject());}
                });break;
            case "testFeedback":Feedback.preview(getApplicationContext(),a.optString("mode","mini"),a.optInt("seconds",4),a.optBoolean("system"));ui.removeCallbacks(recheck);ui.postDelayed(recheck,800);break;
            case "permission":ui.post(()->permissions(a.optString("type")));break;
            case "dropScans":ocrInputs.clear();break;
            case "scanEvidence":{
                String key=a.optString("key");Uri uri=ocrInputs.get(key);if(uri==null)break;
                work.execute(()->{
                    if(!ocrInputs.containsKey(key))return;
                    try{
                        Reader helper=new Reader(this);
                        int name=a.optInt("merchantY"),total=a.optInt("amountY");
                        JSONObject reply=Book.json("token",a.optString("token"));
                        if(name>0&&total>0&&a.optBoolean("bank")){
                            Book.put(reply,"block",helper.evidence(uri,name,total));
                        }else{
                            if(name>0)Book.put(reply,"name",helper.evidence(uri,name,name));
                            if(total>0)Book.put(reply,"total",helper.evidence(uri,total,total));
                        }
                        if(ocrInputs.containsKey(key))send("scanEvidence",reply);
                    }catch(Exception ignored){send("scanEvidence",Book.json("token",a.optString("token")));}
                });break;
            }
            case "pick":ui.post(()->choose(a.optString("type"),a.optString("type").matches("ocr|files")?a.optString("target"):a.optString("pass"),a.optString("source","album")));break;
            case "restore":if(staged==null)throw new IOException();Backup.restore(this,staged);staged=null;done("已恢复账本");break;
            case "icon":changeIcon(a.optString("style"));break;
            case "pin":
                work.execute(()->{try{if(!Vault.check(this,a.optString("old"))){fail("原密码不正确");return;}Vault.pin(this,a.optString("pin"));TicketWidget.refresh(this);send("security",new JSONObject());}catch(Exception e){fail("无法保存密码");}});break;
            case "providers":return Providers.list(this);
            case "provider":return Providers.one(this,a.optString("id"));
            case "setAI":Providers.change(this,a);break;
            case "showKey":
                if(foreground)return Book.json("key",Providers.read(this).getJSONObject("profiles").getJSONObject(a.getString("id")).getString("key"));
                break;
            case "models":
                online.execute(()->{
                    JSONObject result=Book.json("token",a.optString("token"));
                    try{Book.put(result,"models",Providers.models(this,a));}
                    catch(Providers.ServiceError e){Book.put(result,"error",e.getMessage());}
                    catch(Exception e){Book.put(result,"error","未能获取列表，请检查地址、网络和接口类型，或手动输入模型 ID");}
                    send("models",result);
                });break;
            case "ask":
                online.execute(()->{try{send("ai",Providers.ask(this,a));}catch(Providers.ServiceError e){fail(e.getMessage());}catch(Exception e){fail("AI 请求未完成，请检查网络、模型和密钥");}});break;
            case "auto":
                if(!a.optString("pass").isEmpty())Vault.save(this,"auto",a.getString("pass"));
                if(a.optBoolean("dav")){
                    Network.endpoint(a.getString("url"));JSONObject prev=Book.obj(Vault.read(this,"dav"));
                    String password=a.optString("password");if(password.isEmpty()&&a.optString("url").equals(prev.optString("url"))&&a.optString("user").equals(prev.optString("user")))password=prev.optString("password");
                    if(password.isEmpty())throw new IllegalArgumentException();
                    Vault.save(this,"dav",Book.json("url",a.getString("url"),"user",a.getString("user"),"password",password).toString());
                }break;
            case "runBackup":online.execute(()->{try{Maintenance.maintain(this,true);done("已完成加密备份");}catch(Exception e){fail("备份未完成，请检查目录、密码或 WebDAV 地址");}});break;
            case "davFiles":online.execute(()->{try{send("davFiles",Book.json("files",new JSONArray(Network.files(this))));}catch(Exception e){fail("读取 WebDAV 目录失败");}});break;
            case "davGet":online.execute(()->{try{preview(a.optString("pass"),Network.download(this,a.optString("file")));}catch(Exception e){fail("请检查网络、备份文件和密码");}});break;
            case "sync":if(nearby!=null)nearby.close();nearby=new Nearby(this);nearby.start();break;
            case "syncConnect":online.execute(()->{try{nearby.connect(a.optString("id"),a.optString("code"));}catch(Exception e){fail("连接失败，请检查配对码和网络");}});break;
            case "syncMerge":if(nearby!=null)nearby.merge(a.optBoolean("newest"));break;
            case "syncStop":if(nearby!=null)nearby.close();nearby=null;break;
            default:throw new IllegalArgumentException();
        }
        return new JSONObject();
    }
}

