package online.mintea.teaenglish;

import android.Manifest;
import android.animation.*;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private WebView web;
    private FrameLayout root;
    private LinearLayout cover;
    private LessonStore store;
    private Voice voice;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private boolean busy, ready, foreground, fullScreen;
    private int theme;
    private long start, nextCheck;
    private boolean micPrompt, micResult;
    private static final int AUDIO=5;

    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        start=SystemClock.elapsedRealtime();
        if(Build.VERSION.SDK_INT<35)getWindow().setDecorFitsSystemWindows(false);
        root=new FrameLayout(this);
        setContentView(root);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|
                    WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            return WindowInsets.CONSUMED;
        });
        if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,this::back);
        splash();
        worker.execute(()->{
            try{
                LessonStore loaded=new LessonStore(getApplicationContext());
                loaded.clearUnused();
                ApkUpdate.clean(getApplicationContext(),loaded.build);
                main.post(()->{if(!isDestroyed()){store=loaded;openApp();}});
            }catch(Exception e){
                main.post(()->fail("Không xác minh được nội dung. Hãy cài đè bản APK chính thức của TeaEnglish."));
            }
        });
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void splash(){
        cover=new LinearLayout(this);
        cover.setGravity(Gravity.CENTER);
        cover.setOrientation(LinearLayout.VERTICAL);
        cover.setBackgroundColor(0xfffff9ed);
        ImageView mascot=new ImageView(this);
        mascot.setImageResource(R.drawable.mascot);
        cover.addView(mascot,dp(150),dp(150));
        LinearLayout brand=new LinearLayout(this);
        brand.setGravity(Gravity.CENTER);
        TextView name=new TextView(this);
        name.setText("TeaEnglish");
        name.setTextSize(31);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setLetterSpacing(-.04f);
        name.setTextColor(0xff17482d);
        brand.addView(name);
        ImageView sprout=new ImageView(this);
        sprout.setImageResource(R.drawable.sprout);
        brand.addView(sprout,dp(34),dp(34));
        cover.addView(brand);
        root.addView(cover,-1,-1);
        if(ValueAnimator.areAnimatorsEnabled()&&getPreferences(0).getBoolean("motion",true)){
            ObjectAnimator.ofFloat(mascot,"translationY",dp(8),-dp(4),0).setDuration(650).start();
            sprout.setPivotX(dp(16));
            sprout.setPivotY(dp(30));
            ObjectAnimator.ofFloat(sprout,"rotation",-24,19,-9,0).setDuration(760).start();
        }
    }
    private void fail(String message){
        if(isDestroyed())return;
        new AlertDialog.Builder(this).setTitle("TeaEnglish").setMessage(message)
            .setPositiveButton("Thử lại",(d,i)->recreate()).setNegativeButton("Đóng",(d,i)->finish()).show();
    }
    private void openApp(){
        web=new WebView(this);
        web.setBackgroundColor(0xfffff9ed);
        root.addView(web,0,new FrameLayout.LayoutParams(-1,-1));
        WebSettings settings=web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setGeolocationEnabled(false);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        voice=new Voice(this,this::eval);
        web.addJavascriptInterface(new Device(),"TeaAndroid");
        web.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
                return store.serve(req);
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest req){
                Uri u=req.getUrl();
                if(req.isForMainFrame()&&req.hasGesture()&&"https".equals(u.getScheme())&&
                    ("commons.wikimedia.org".equals(u.getHost())||"github.com".equals(u.getHost())||
                    "creativecommons.org".equals(u.getHost())))external(u);
                return true;
            }
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail detail){
                root.removeView(v);web=null;v.destroy();recreate();return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public void onPermissionRequest(PermissionRequest req){
                if(!foreground || !req.getOrigin().toString().replaceAll("/$","").equals(LessonStore.ORIGIN)
                        || req.getResources().length!=1 ||
                        !PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(req.getResources()[0]) || !hasMic()){
                    req.deny();return;
                }
                req.grant(req.getResources());
            }
        });
        web.loadUrl(LessonStore.ORIGIN+"/index.html");
        main.postDelayed(()->{if(!ready)fail("Chưa mở được bài học. Hãy cập nhật Android System WebView và thử lại.");},90000);
    }
    private boolean hasMic(){return checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED;}
    // Android can send the permission result before it resumes the Activity.
    private void finishMicPrompt(){
        if(!micResult || !foreground)return;
        micResult=false;
        micPrompt=false;
        eval("window.TeaDevice?.micAccess("+hasMic()+")");
    }
    @Override public void onRequestPermissionsResult(int id,String[] permissions,int[] results){
        super.onRequestPermissionsResult(id,permissions,results);
        if(id!=AUDIO)return;
        micResult=true;
        finishMicPrompt();
    }
    private void external(Uri u){
        try {startActivity(new Intent(Intent.ACTION_VIEW,u));}
        catch(ActivityNotFoundException e){toast("Không có trình duyệt để mở liên kết.");}
    }
    void eval(String code){main.post(()->{if(web!=null&&!isDestroyed())web.evaluateJavascript(code,null);});}
    private void toast(String s){if(!isDestroyed())Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private void back(){
        if(web==null || !ready){finish();return;}
        web.evaluateJavascript("window.TeaDevice && TeaDevice.back()",s->{
            if(!"true".equals(s))moveTaskToBack(true);
        });
    }
    @Override public void onBackPressed(){back();}
    private void systemBars(){
        boolean dark=theme==2 || (theme==0 && (getResources().getConfiguration().uiMode &
                Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES);
        int bg=dark?Color.BLACK:0xfff5f8f7;
        root.setBackgroundColor(bg);
        if(web!=null)web.setBackgroundColor(bg);
        WindowInsetsController controller=getWindow().getInsetsController();
        if(controller==null)return;
        int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        controller.setSystemBarsAppearance(dark?0:mask,mask);
        controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        if(fullScreen)controller.hide(WindowInsets.Type.systemBars());
        else controller.show(WindowInsets.Type.systemBars());
    }
    @Override public void onConfigurationChanged(Configuration config){
        super.onConfigurationChanged(config);
        systemBars();
        eval("window.TeaDevice?.refreshTheme()");
    }
    @Override protected void onResume(){
        super.onResume();foreground=true;
        if(web!=null){web.onResume();systemBars();}
        finishMicPrompt();
        if(staged!=null){launchInstaller();return;}
        if(ready && SystemClock.elapsedRealtime()>=nextCheck)check(false);
    }
    @Override protected void onPause(){
        foreground=false;
        if(voice!=null)voice.pause();
        if(web!=null){eval("window.TeaDevice?.pause()");web.onPause();}
        super.onPause();
    }
    @Override protected void onDestroy(){
        main.removeCallbacksAndMessages(null);
        if(downloading!=null)downloading.cancel();
        if(progressDialog!=null)progressDialog.dismiss();
        worker.shutdownNow();
        if(voice!=null)voice.destroy();
        if(web!=null){root.removeView(web);web.destroy();web=null;}
        super.onDestroy();
    }

    private void check(boolean manual){
        if(!foreground || isDestroyed())return;
        if(busy){if(manual)toast("Đang kiểm tra phiên bản…");return;}
        nextCheck=SystemClock.elapsedRealtime()+TimeUnit.MINUTES.toMillis(30);
        busy=true;
        if(manual)toast("Đang kiểm tra phiên bản…");
        worker.execute(()->{
            try{
                LessonStore.Release update=store.latest();
                main.post(()->{busy=false;if(foreground&&!isDestroyed())offer(update,manual);else nextCheck=0;});
            }catch(Exception e){
                main.post(()->{
                    busy=false;
                    nextCheck=SystemClock.elapsedRealtime()+TimeUnit.MINUTES.toMillis(5);
                    if(manual)toast("Không kiểm tra được bản cập nhật. Thử lại khi có mạng.");
                });
            }
        });
    }
    private void offer(LessonStore.Release update,boolean manual){
        boolean apk=update.apkBuild>store.build || update.minBuild>store.build;
        if(!apk && update.revision<=store.active.revision){
            if(manual)toast("Bạn đang dùng bản mới nhất.");
            return;
        }
        String key=update.revision+"-"+update.apkBuild;
        if(!manual && key.equals(getPreferences(0).getString("later","")) &&
                System.currentTimeMillis()<getPreferences(0).getLong("remind",0))return;
        if(apk && !new ApkUpdate(update,store.build).valid()){
            if(manual)toast("Thông tin bản cài chưa hợp lệ. Hãy thử lại sau.");
            return;
        }
        String details=apk?"TeaEnglish "+store.appVersion+" → "+update.apkVersion+"  ·  "+
                String.format(java.util.Locale.US,"%.1f MB",update.apkBytes/1000000.0):
                "Bài học "+store.active.version+" → "+update.version;
        AlertDialog.Builder prompt=new AlertDialog.Builder(this)
            .setTitle(apk?"Có phiên bản mới":"Có bài học mới")
            .setMessage(details+"\n\n"+update.notes+"\n\n"+(apk?
                "Sau khi tải và kiểm tra, Android sẽ hỏi bạn xác nhận. Tiến độ học được giữ nguyên.":
                "Ứng dụng sẽ mở lại trang chủ và giữ tiến độ học."))
            .setNegativeButton("Để sau",(d,i)->getPreferences(0).edit().putString("later",key)
                .putLong("remind",System.currentTimeMillis()+86400000L).apply())
            .setPositiveButton("Cập nhật",(d,i)->{
                if(apk)download(update);else install(update);
            });
        prompt.show();
    }

    private ApkUpdate downloading;
    private java.io.File staged;
    private AlertDialog progressDialog;
    private boolean awaitingSettings;
    private static final int INSTALL_ACCESS=22;

    private void download(LessonStore.Release release){
        if(busy || !foreground)return;
        ApkUpdate task=new ApkUpdate(release,store.build);
        busy=true;
        downloading=task;
        ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setPadding(dp(24),0,dp(24),dp(6));
        AlertDialog dialog=new AlertDialog.Builder(this)
            .setTitle("Đang tải TeaEnglish "+release.apkVersion)
            .setMessage("0%")
            .setView(progress)
            .setCancelable(false)
            .setNegativeButton("Hủy",(d,i)->{
                task.cancel();
                downloading=null;busy=false;progressDialog=null;
                toast("Đã hủy tải. Bạn vẫn có thể học tiếp.");
            }).show();
        progressDialog=dialog;
        worker.execute(()->{
            try{
                java.io.File result=task.prepare(getApplicationContext(),percent->main.post(()->{
                    if(downloading!=task || isDestroyed())return;
                    progress.setProgress(percent);
                    dialog.setMessage(percent==100?"Đang kiểm tra bản cài…":percent+"%");
                }));
                main.post(()->{
                    if(isDestroyed() || downloading!=task)return;
                    busy=false;downloading=null;progressDialog=null;
                    dialog.dismiss();staged=result;
                    if(foreground)launchInstaller();
                });
            }catch(Exception failure){
                main.post(()->{
                    if(isDestroyed() || downloading!=task)return;
                    busy=false;downloading=null;progressDialog=null;
                    dialog.dismiss();
                    if(!foreground){nextCheck=0;return;}
                    String reason=failure instanceof SecurityException?
                        "Không xác minh được bản cài nên TeaEnglish đã dừng cập nhật.":
                        "Không tải được bản cài. Hãy kiểm tra kết nối và dung lượng trống.";
                    new AlertDialog.Builder(this).setTitle("Chưa cập nhật được")
                        .setMessage(reason+" Bạn vẫn có thể học với phiên bản hiện tại.")
                        .setPositiveButton("Thử lại",(d,i)->check(true))
                        .setNegativeButton("Đóng",null).show();
                });
            }
        });
    }
    private void launchInstaller(){
        if(!foreground || staged==null || awaitingSettings)return;
        java.io.File file=staged;
        if(!file.isFile()){
            staged=null;toast("Tệp đã bị dọn. Hãy kiểm tra cập nhật để tải lại.");return;
        }
        if(!getPackageManager().canRequestPackageInstalls()){
            awaitingSettings=true;
            new AlertDialog.Builder(this).setTitle("Cho phép cập nhật TeaEnglish")
                .setMessage("Android cần bạn cho phép TeaEnglish cài bản cập nhật. Chọn “Cho phép từ nguồn này” cho TeaEnglish rồi quay lại để xác nhận. Bạn có thể thu hồi quyền sau khi cài.")
                .setCancelable(false)
                .setPositiveButton("Mở cài đặt",(d,i)->{
                    try{
                        startActivityForResult(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:"+getPackageName())),INSTALL_ACCESS);
                    }catch(ActivityNotFoundException|SecurityException blocked){
                        staged=null;awaitingSettings=false;
                        toast("Android chưa cho phép cài đặt. Bản hiện tại vẫn hoạt động.");
                    }
                })
                .setNegativeButton("Để sau",(d,i)->{staged=null;awaitingSettings=false;}).show();
            return;
        }
        staged=null;
        try{
            Intent intent=new Intent(Intent.ACTION_VIEW)
                .setDataAndType(UpdateProvider.uri(file),UpdateProvider.APK_TYPE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        }catch(ActivityNotFoundException|SecurityException e){
            toast("Android không mở được trình cài đặt. Hãy kiểm tra quyền cài ứng dụng.");
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=INSTALL_ACCESS)return;
        awaitingSettings=false;
        if(!getPackageManager().canRequestPackageInstalls()){
            staged=null;
            toast("Bạn chưa cấp quyền. Có thể thử lại ở mục Kiểm tra cập nhật.");
        }else launchInstaller();
    }

    private void install(LessonStore.Release update){
        if(busy)return;
        busy=true;
        AlertDialog progress=new AlertDialog.Builder(this).setMessage("Đang cập nhật bài học…").setCancelable(false).show();
        worker.execute(()->{
            try{
                store.install(update);
                main.post(()->{
                    if(isDestroyed())return;
                    progress.dismiss();
                    recreate();
                });
            }catch(Exception error){
                main.post(()->{
                    busy=false;
                    if(isDestroyed())return;
                    progress.dismiss();toast("Chưa cập nhật được. Bạn vẫn có thể học tiếp với bản hiện tại.");
                });
            }
        });
    }
    private final class Device {
        @JavascriptInterface public String version(){return store.appVersion;}
        @JavascriptInterface public String lessons(){return store.active.version;}
        @JavascriptInterface public String notes(){return store.active.notes;}
        @JavascriptInterface public boolean dark(){
            return (getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        }
        @JavascriptInterface public void appearance(int mode,boolean full,boolean animate){
            main.post(()->{
                theme=mode;fullScreen=full;systemBars();
                getPreferences(0).edit().putBoolean("motion",animate).apply();
            });
        }
        @JavascriptInterface public void ready(){
            main.post(()->{
                if(ready)return;
                ready=true;
                long delay=getPreferences(0).getBoolean("motion",true)?Math.max(0,790-(SystemClock.elapsedRealtime()-start)):0;
                cover.animate().alpha(0).setStartDelay(delay).setDuration(140).withEndAction(()->root.removeView(cover)).start();
                main.postDelayed(()->{if(nextCheck==0)check(false);},delay+800);
            });
        }
        @JavascriptInterface public void checkUpdates(){main.post(()->check(true));}
        @JavascriptInterface public void feedback(boolean good){
            main.post(()->{if(web!=null&&foreground)web.performHapticFeedback(good?HapticFeedbackConstants.CONFIRM:HapticFeedbackConstants.REJECT);});
        }
        @JavascriptInterface public void clearCache(){
            main.post(()->{
                if(web==null || busy)return;
                web.clearCache(true);
                worker.execute(store::clearUnused);
                toast("Đã dọn bộ nhớ đệm. Tiến độ học vẫn được giữ.");
            });
        }
        @JavascriptInterface public void say(int id,String text,String locale,double rate){
            sayRole(id,text,locale,rate,0);
        }
        @JavascriptInterface public void sayRole(int id,String text,String locale,double rate,int role){
            if(text==null||text.length()>4000)return;
            main.post(()->{if(foreground)voice.say(id,text,locale,(float)rate,role);});
        }
        @JavascriptInterface public void quiet(){main.post(()->voice.quiet());}
        @JavascriptInterface public boolean canRecognize(){return voice.available;}
        @JavascriptInterface public void requestMic(){
            main.post(()->{
                if(micPrompt)return;
                if(!foreground || hasMic()){
                    eval("window.TeaDevice?.micAccess("+(foreground&&hasMic())+")");
                    return;
                }
                micPrompt=true;
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},AUDIO);
            });
        }
        @JavascriptInterface public void listen(int id,boolean uk){
            String ticket=id+":"+(uk?"en-GB":"en-US");
            main.post(()->{
                if(!foreground || !hasMic()){voice.denied(ticket);return;}
                voice.listen(ticket);
            });
        }
        @JavascriptInterface public void stopListening(boolean abort){
            main.post(()->voice.stop(abort));
        }
    }
}
