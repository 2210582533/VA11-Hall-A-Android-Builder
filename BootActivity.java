package net.perfectdreams.butterscotch.android;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.zip.*;

public class BootActivity extends Activity implements Application.ActivityLifecycleCallbacks {
 static final String base="net.perfectdreams.butterscotch.android.";
 static boolean registered;
 public void onCreate(Bundle b){
  super.onCreate(b);
  CrashReports.install(this);
  if(!registered){registered=true;getApplication().registerActivityLifecycleCallbacks(this);}
  TextView t=new TextView(this);t.setGravity(Gravity.CENTER);t.setText("VA-11 HALL-A\n正在准备本地资源…");setContentView(t);
  CrashReports.check(this,()->prepare(t));
 }
 void prepare(TextView t){
  CrashReports.note("加载本地资源");
  new Thread(()->{
   try{
    File dir=new File(getFilesDir(),"bundle");
    File marker=new File(getFilesDir(),"ready1");
    if(!marker.exists()){
     dir.mkdirs();
     try(ZipInputStream z=new ZipInputStream(getAssets().open("local.zip"))){
      ZipEntry e;byte[] buf=new byte[131072];
      while((e=z.getNextEntry())!=null){
       File f=new File(dir,e.getName());
       if(!f.getCanonicalPath().startsWith(dir.getCanonicalPath()+"/"))throw new IOException();
       f.getParentFile().mkdirs();
       try(OutputStream o=new FileOutputStream(f)){int n;while((n=z.read(buf))>0)o.write(buf,0,n);}
      }
     }
     if(!new File(dir,"data.win").isFile())throw new IOException("data.win");
     marker.createNewFile();
    }
    Intent i=new Intent().setClassName(this,base+"PortHubLaunchActivity")
     .putExtra("porthub_game_path",dir.getAbsolutePath()).putExtra("porthub_title","VA-11 HALL-A")
     .putExtra("porthub_saves_path",new File(getFilesDir(),"Saves").getAbsolutePath())
     .putExtra("porthub_layout","[{\"type\":\"Menu\",\"positionX\":0.96,\"positionY\":0.065,\"scale\":0.10},{\"type\":\"FastForward\",\"positionX\":0.9,\"positionY\":0.065,\"scale\":0.10,\"speed\":2.0,\"toggle\":true}]");
    runOnUiThread(()->{if(!isDestroyed()){startActivity(i);finish();}});
   }catch(Exception e){CrashReports.failure(this,e);runOnUiThread(()->{
    t.setText("资源加载失败，点击查看报告\n"+e);t.setOnClickListener(v->CrashReports.history(this));
   });}
  }).start();
 }
 public void onActivityResumed(Activity a){
  if(!a.getClass().getName().equals(base+"GameActivity"))return;
  CrashReports.note("进入游戏");
  Window w=a.getWindow();Window.Callback original=w.getCallback();
  if(Proxy.isProxyClass(original.getClass()))return;
  Touch h=new Touch(a,original);
  w.setCallback((Window.Callback)Proxy.newProxyInstance(getClassLoader(),new Class[]{Window.Callback.class},h));
  TextView opt=new TextView(a);opt.setText("操作");opt.setTextSize(12);opt.setTextColor(Color.WHITE);opt.setGravity(Gravity.CENTER);opt.setBackgroundColor(0x66000000);
  float density=a.getResources().getDisplayMetrics().density;
  int d=Math.round(48*density),pad=Math.round(24*density);
  FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(d,d,Gravity.LEFT|Gravity.TOP);
  lp.setMargins(pad,pad,0,0);
  a.addContentView(opt,lp);
  h.options=opt;
  opt.setOnApplyWindowInsetsListener((view,insets)->{
   int left=insets.getSystemWindowInsetLeft(),top=insets.getSystemWindowInsetTop();
   if(Build.VERSION.SDK_INT>=28&&insets.getDisplayCutout()!=null){
    left=Math.max(left,insets.getDisplayCutout().getSafeInsetLeft());
    top=Math.max(top,insets.getDisplayCutout().getSafeInsetTop());
   }
   // Keep the full target clear of the title screen's small '+' control.
   int safeLeft=Math.max(pad,left+Math.round(4*density));
   if(lp.leftMargin!=safeLeft||lp.topMargin!=top+pad){
    lp.setMargins(safeLeft,top+pad,0,0);view.setLayoutParams(lp);
   }
   return insets;
  });
  opt.requestApplyInsets();
  opt.setOnClickListener(v->new AlertDialog.Builder(a).setTitle("操作模式")
   .setSingleChoiceItems(new String[]{"触屏优化 · 人物区推进 / 直接拖动","原版 · 保留原始点击与拖动"},h.enabled()?0:1,
    (dialog,k)->{h.p.edit().putBoolean("optimized",k==0).apply();CrashReports.note("切换至"+(k==0?"触屏优化":"原版"));dialog.dismiss();})
   .setNeutralButton("崩溃日志",(dialog,k)->CrashReports.history(a)).setNegativeButton("返回",null).show());
 }
 public void onActivityCreated(Activity a,Bundle b){}
 public void onActivityStarted(Activity a){}
 public void onActivityPaused(Activity a){}
 public void onActivityStopped(Activity a){}
 public void onActivityDestroyed(Activity a){}
 public void onActivitySaveInstanceState(Activity a,Bundle b){}
 static class Touch implements InvocationHandler{
  final Activity a;final Window.Callback cb;final SharedPreferences p;
  final Handler ui=new Handler(Looper.getMainLooper());
  View options;
  boolean optionGesture;
  SurfaceView s; Bitmap frame; long stamp;boolean pending,held,drag;float x,y,lastX,lastY;long start;
  Touch(Activity a,Window.Callback cb){this.a=a;this.cb=cb;p=a.getSharedPreferences("controls",0);ui.post(this::sample);}
  boolean enabled(){return p.getBoolean("optimized",true);}
  SurfaceView find(View v){if(v instanceof SurfaceView)return (SurfaceView)v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){SurfaceView r=find(g.getChildAt(i));if(r!=null)return r;}}return null;}
  void sample(){
   if(a.isDestroyed()||a.isFinishing())return;
   ui.postDelayed(this::sample,240);
   if(!a.hasWindowFocus()||!enabled()||pending)return;
   s=find(a.getWindow().getDecorView());if(s==null||!s.getHolder().getSurface().isValid())return;
   Bitmap b=Bitmap.createBitmap(620,284,Bitmap.Config.ARGB_8888);
   try{pending=true;PixelCopy.request(s,b,r->{pending=false;if(r==0){frame=b;stamp=SystemClock.uptimeMillis();}},ui);}catch(Exception e){pending=false;}
  }
  int c(int x,int y){return frame.getPixel(x,y);}
  int light(int x,int y){int v=c(x,y);return Math.min(Color.red(v),Math.min(Color.green(v),Color.blue(v)));}
  // Pinned porthub-7 DEX: GameActivity.runner -> inputChannel.trySend.
  // Use the render queue for both MousePosition and Key, never the JNI thread.
  Object queue,down,up;
  Method offer;
  Constructor<?> cursor;
  boolean failed,pressed,tracking,cancelled;
  float ox,oy;
  boolean moveCursor(float u,float v){
   if(failed)return false;
   try{
    if(queue==null){
     Field z=a.getClass().getDeclaredField("z");z.setAccessible(true);
     Object runner=z.get(a);if(runner==null)return false;
     Field n=runner.getClass().getDeclaredField("n");n.setAccessible(true);
     Object target=n.get(runner);
     offer=target.getClass().getDeclaredMethod("x",Object.class);offer.setAccessible(true);
     cursor=Class.forName("ak").getDeclaredConstructor(float.class,float.class);
     cursor.setAccessible(true);
     Constructor<?> key=Class.forName("yj").getDeclaredConstructor(int.class,boolean.class);
     key.setAccessible(true);
     down=key.newInstance(32,true);up=key.newInstance(32,false);
     if(!cursor.newInstance(0f,0f).toString().startsWith("MousePosition(")||
        !down.toString().startsWith("Key(code=32,"))throw new IllegalStateException("Input type mismatch");
     queue=target;
    }
    int[] loc=new int[2];s.getLocationInWindow(loc);
    offer.invoke(queue,cursor.newInstance((u-loc[0])/s.getWidth(),(v-loc[1])/s.getHeight()));
    return true;
   }catch(Exception ex){failed=true;android.util.Log.e("VAInput","Input unavailable",ex);return false;}
  }
  final Runnable release=this::releaseKey;
  void releaseKey(){
   ui.removeCallbacks(release);
   if(!pressed)return;
   try{offer.invoke(queue,up);}catch(Exception ex){android.util.Log.e("VAInput","Release failed",ex);}
   pressed=false;
  }
  void advance(){
   CrashReports.note("人物区推进");
   releaseKey();
   try{offer.invoke(queue,down);pressed=true;ui.postDelayed(release,65);}
   catch(Exception ex){android.util.Log.e("VAInput","Space failed",ex);}
  }
  boolean dialogue(){
   // Require the bar logo and dark dialogue panel. Text remains visible
   // while the continue arrow blinks. Exclude the open recipe book.
   int dark=0,ink=0,arrow=0,guide=0,logo=0;
   for(int i=70;i<390;i+=3)for(int j=219;j<267;j+=2){
    int l=light(i,j);
    if(l<55)dark++;else if(l>130&&i<365&&j<251)ink++;
    if(i>=382&&j>=257&&l>160)arrow++;
   }
   for(int i=76;i<320;i+=6)if(light(i,30)>180)guide++;
   if(guide>14||dark<2050)return false;
   for(int i=402;i<546;i+=2)for(int j=24;j<65;j+=2){
    int rgb=c(i,j);if(Color.red(rgb)>160&&Color.green(rgb)<100)logo++;
   }
   return logo>35&&(ink>=6||arrow>=2);
  }
  void send(int action,float u,float v){
   long now=SystemClock.uptimeMillis();if(action==0)start=now;
   MotionEvent e=MotionEvent.obtain(start,now,action,u,v,0);e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
   try{cb.dispatchTouchEvent(e);}finally{e.recycle();}
  }
  void begin(){if(!drag||held)return;held=true;send(0,x,y);}
  // A toggle reads the previous step's hover target. Move first, then
  // deliver one click after the finger lifts and the cursor has settled.
  boolean barGesture,barCancelled,barDown;
  float barX,barY;
  long hoverTime;
  final Runnable barRelease=this::releaseBar;
  final Runnable barPress=this::pressBar;
  void releaseBar(){
   ui.removeCallbacks(barRelease);
   if(barDown){barDown=false;send(MotionEvent.ACTION_UP,barX,barY);}
  }
  void pressBar(){
   if(!a.hasWindowFocus()||!enabled())return;
   barDown=true;
   send(MotionEvent.ACTION_DOWN,barX,barY);
   ui.postDelayed(barRelease,72);
  }
  void cancelBar(){
   ui.removeCallbacks(barPress);
   releaseBar();
   barGesture=false;
  }
  boolean barButton(float X,float Y){
   boolean toggle=X>=335&&X<372&&Y>=95&&Y<190;
   boolean action=Y>=192&&Y<213&&((X>=375&&X<431)||(X>=494&&X<550));
   if(!toggle&&!action)return false;
   // The orange reset button remains visible even during blending.
   int rgb=c(396,201);
   return Color.red(rgb)>155&&Color.green(rgb)>75&&Color.blue(rgb)<115;
  }
  boolean touch(MotionEvent e){
   int k=e.getActionMasked();float u=e.getX(),v=e.getY();
   if(k==0){
    cancelBar();
    int[] pos=new int[2];options.getLocationInWindow(pos);
    optionGesture=u>=pos[0]&&u<pos[0]+options.getWidth()&&v>=pos[1]&&v<pos[1]+options.getHeight();
   }
   if(optionGesture){
    if(k==1||k==3)optionGesture=false;
    return cb.dispatchTouchEvent(e);
   }
   if(barGesture){
    if(e.getPointerCount()>1||Math.hypot(u-barX,v-barY)>16*a.getResources().getDisplayMetrics().density)barCancelled=true;
    if(k==MotionEvent.ACTION_CANCEL)cancelBar();
    else if(k==MotionEvent.ACTION_UP){
     barGesture=false;
     if(!barCancelled)ui.postAtTime(barPress,hoverTime+85);
    }
    return true;
   }
   if(k==0)tracking=false;
   if(tracking){
    if(e.getPointerCount()>1||Math.hypot(u-ox,v-oy)>16*a.getResources().getDisplayMetrics().density)cancelled=true;
    if(k==1||k==2)moveCursor(u,v);
    if(k==1||k==3){
     tracking=false;
     if(k==1&&!cancelled&&enabled()&&a.hasWindowFocus())advance();
    }
    return true;
   }
   if(k==0&&enabled()&&frame!=null&&SystemClock.uptimeMillis()-stamp<550){
    int[] loc=new int[2];s.getLocationInWindow(loc);float w=s.getWidth(),h=s.getHeight();
    float X=(u-loc[0])*620/w,Y=(v-loc[1])*284/h;
    if(barButton(X,Y)&&moveCursor(u,v)){
     barGesture=true;barCancelled=false;barX=u;barY=v;
     hoverTime=SystemClock.uptimeMillis();
     return true;
    }
    if(X>60&&X<330&&Y>25&&Y<209&&dialogue()&&moveCursor(u,v)){
     ox=u;oy=v;tracking=true;cancelled=false;return true;
    }
    if(X>375&&X<515&&Y>108&&Y<190&&Color.red(c(382,115))>150&&Color.green(c(382,115))<130&&
      ((Math.abs(X-385)<12||Math.abs(X-503)<12)&&(Math.abs(Y-125)<17||Math.abs(Y-172)<17)||Math.abs(X-444)<12&&Math.abs(Y-125)<17)){
     CrashReports.note("开始拖动原料");
     drag=true;held=false;x=u;y=v;lastX=u;lastY=v;
     send(0,x,y);ui.postDelayed(()->{if(drag&&!held)send(1,x,y);},50);
     ui.postDelayed(this::begin,105);return true;
    }
   }
   if(drag){
    if(k==2){lastX=u;lastY=v;if(held)send(2,u,v);}
    if(k==1||k==3){if(held){send(2,u,v);send(k,u,v);}else send(3,x,y);drag=held=false;}
    return true;
   }
   return cb.dispatchTouchEvent(e);
  }
  public Object invoke(Object proxy,Method m,Object[] args)throws Throwable{
   if(m.getName().equals("onWindowFocusChanged")&&Boolean.FALSE.equals(args[0])){tracking=false;releaseKey();cancelBar();}
   if(m.getName().equals("dispatchTouchEvent"))return touch((MotionEvent)args[0]);
   try{return m.invoke(cb,args);}catch(InvocationTargetException e){throw e.getCause();}
  }
 }
}
