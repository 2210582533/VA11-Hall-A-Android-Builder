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
  if(!registered){registered=true;getApplication().registerActivityLifecycleCallbacks(this);}
  TextView t=new TextView(this);t.setGravity(Gravity.CENTER);t.setText("VA-11 HALL-A\n正在准备本地资源…");setContentView(t);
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
   }catch(Exception e){runOnUiThread(()->t.setText(e.toString()));}
  }).start();
 }
 public void onActivityResumed(Activity a){
  if(!a.getClass().getName().equals(base+"GameActivity"))return;
  Window w=a.getWindow();Window.Callback original=w.getCallback();
  if(Proxy.isProxyClass(original.getClass()))return;
  Touch h=new Touch(a,original);
  w.setCallback((Window.Callback)Proxy.newProxyInstance(getClassLoader(),new Class[]{Window.Callback.class},h));
  TextView opt=new TextView(a);opt.setText("操作");opt.setTextSize(12);opt.setTextColor(Color.WHITE);opt.setGravity(Gravity.CENTER);opt.setBackgroundColor(0x66000000);
  int d=(int)(42*a.getResources().getDisplayMetrics().density);
  a.addContentView(opt,new FrameLayout.LayoutParams(d,d,Gravity.LEFT|Gravity.TOP));
  opt.setOnClickListener(v->new AlertDialog.Builder(a).setTitle("操作模式").setSingleChoiceItems(new String[]{"触屏优化 · 人物区推进 / 直接拖动","原版 · 保留原始点击与拖动"},h.enabled()?0:1,(dialog,k)->{h.p.edit().putBoolean("optimized",k==0).apply();dialog.dismiss();}).setNegativeButton("返回",null).show());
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
  boolean dialogue(){
   int white=0;for(int i=382;i<=391;i++)for(int j=257;j<=264;j++)if(light(i,j)>165)white++;
   return white>=5 && light(100,30)<150 && light(300,30)<150 && light(310,252)<75 && light(330,220)<75 && light(370,252)<75;
  }
  void send(int action,float u,float v){
   long now=SystemClock.uptimeMillis();if(action==0)start=now;
   MotionEvent e=MotionEvent.obtain(start,now,action,u,v,0);e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
   try{cb.dispatchTouchEvent(e);}finally{e.recycle();}
  }
  void begin(){if(!drag||held)return;held=true;send(0,x,y);}
  boolean touch(MotionEvent e){
   int k=e.getActionMasked();float u=e.getX(),v=e.getY();
   if(k==0&&enabled()&&frame!=null&&SystemClock.uptimeMillis()-stamp<550){
    int[] loc=new int[2];s.getLocationInWindow(loc);float w=s.getWidth(),h=s.getHeight();
    float X=(u-loc[0])*620/w,Y=(v-loc[1])*284/h;
    if(X>60&&X<330&&Y>25&&Y<209&&dialogue()){
     x=u;y=v;lastX=loc[0]+w*0.39f;lastY=loc[1]+h*0.82f;held=true;drag=false;return true;
    }
    if(X>375&&X<515&&Y>108&&Y<190&&Color.red(c(382,115))>150&&Color.green(c(382,115))<130&&
      ((Math.abs(X-385)<12||Math.abs(X-503)<12)&&(Math.abs(Y-125)<17||Math.abs(Y-172)<17)||Math.abs(X-444)<12&&Math.abs(Y-125)<17)){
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
   if(held){
    if(k==1||k==3){held=false;if(k==1&&Math.hypot(x-u,y-v)<a.getResources().getDisplayMetrics().density*16){send(0,lastX,lastY);ui.postDelayed(()->send(1,lastX,lastY),80);}}
    return true;
   }
   return cb.dispatchTouchEvent(e);
  }
  public Object invoke(Object proxy,Method m,Object[] args)throws Throwable{
   if(m.getName().equals("dispatchTouchEvent"))return touch((MotionEvent)args[0]);
   try{return m.invoke(cb,args);}catch(InvocationTargetException e){throw e.getCause();}
  }
 }
}
