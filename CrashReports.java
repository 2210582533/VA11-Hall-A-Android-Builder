package net.perfectdreams.butterscotch.android;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.util.Log;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;

final class CrashReports {
 private static final String TAG="VAReport";
 private static SharedPreferences session;
 private static File dir;
 private static volatile String notes="";
 private static volatile boolean checked;

 static synchronized void install(Activity a){
  if(session!=null)return;
  Context app=a.getApplicationContext();
  dir=new File(app.getNoBackupFilesDir(),"reports");
  dir.mkdirs();
  session=app.getSharedPreferences("diagnostic_session",0);
  Thread.UncaughtExceptionHandler system=Thread.getDefaultUncaughtExceptionHandler();
  Thread.setDefaultUncaughtExceptionHandler((t,e)->{
   try{
    long now=System.currentTimeMillis();
    String report=header(app,now,"Java 异常")+"线程："+t.getName()+"\n"+stack(e)+"\n最近操作\n"+notes;
    write(new File(dir,"pending.txt"),report);
   }catch(Throwable ignored){
    // Even a reporting failure must not interfere with Android's crash handler.
   }finally{if(system!=null)system.uncaughtException(t,e);}
  });
 }
 static String time(long ms){
  return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ROOT).format(new Date(ms));
 }
 static void note(String event){
  if(session==null)return;
  String previous=notes;
  int cut=previous.indexOf('\n',Math.max(0,previous.length()-500));
  if(previous.length()>500)previous=previous.substring(cut+1);
  notes=previous+time(System.currentTimeMillis())+"  "+event+"\n";
  session.edit().putString("notes",notes).apply();
 }
 static String header(Context c,long ms,String type){
  return type+"  "+time(ms)+"\n"+Build.MANUFACTURER+" "+Build.MODEL+
   " · Android "+Build.VERSION.RELEASE+" · API "+Build.VERSION.SDK_INT+
   "\nporthub-7 · "+(c.getSharedPreferences("controls",0).getBoolean("optimized",true)?"触屏优化":"原版")+"\n";
 }
 static String stack(Throwable e){
  StringWriter text=new StringWriter();
  e.printStackTrace(new PrintWriter(text));
  String s=text.toString();
  return s.length()>24000?s.substring(0,12000)+"\n…\n"+s.substring(s.length()-12000):s;
 }
 static void write(File f,String body)throws IOException{
  File tmp=File.createTempFile("report",".tmp",dir);
  Files.write(tmp.toPath(),body.getBytes(StandardCharsets.UTF_8));
  Files.move(tmp.toPath(),f.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
 }
 static String read(File f)throws IOException{
  return new String(Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8);
 }
 static File[] files(){
  File[] list=dir.listFiles((d,n)->n.startsWith("exit-")&&n.endsWith(".txt"));
  if(list==null)return new File[0];
  Arrays.sort(list,Collections.reverseOrder());
  return list;
 }
 static void save(long when,String body)throws IOException{
  write(new File(dir,"exit-"+when+".txt"),body);
  File[] list=files();
  for(int i=10;i<list.length;i++)Files.deleteIfExists(list[i].toPath());
 }
 static void failure(Context c,Throwable e){
  long now=System.currentTimeMillis();
  try{save(now,header(c,now,"启动失败")+stack(e)+"\n最近操作\n"+notes);}
  catch(Exception ex){Log.w(TAG,"Cannot save report",ex);}
 }
 static String tail(Context c,long since){
  File[] games=new File(c.getFilesDir(),"butterscotch/games/data").listFiles();
  if(games!=null)for(File g:games){
   File log=new File(g,"logs/latest.log");
   if(!log.isFile()||log.lastModified()<since||log.length()==0)continue;
   try(RandomAccessFile r=new RandomAccessFile(log,"r")){
    int n=(int)Math.min(8192,r.length());
    r.seek(r.length()-n);
    byte[] buf=new byte[n];r.readFully(buf);
    return "\n运行器日志末尾（最多 8 KiB）\n"+new String(buf,StandardCharsets.UTF_8);
   }catch(IOException ignored){}
  }
  return "\n未取得本次运行器日志。";
 }
 static class Exit {
  long time;String type,detail;
  Exit(long t,String title,String text){time=t;type=title;detail=text;}
 }
 // Isolate Android 11 APIs so older Android releases can still show Java reports.
 static class Android11 {
  static Exit previous(Context c,int pid,long since){
   if(pid<=0||since<=0)return null;
   for(ApplicationExitInfo e:c.getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(null,pid,5)){
    if(e.getTimestamp()<since||!c.getPackageName().equals(e.getProcessName()))continue;
    String kind;
    switch(e.getReason()){
     case ApplicationExitInfo.REASON_CRASH:kind="Java 崩溃";break;
     case ApplicationExitInfo.REASON_CRASH_NATIVE:kind="原生代码崩溃";break;
     case ApplicationExitInfo.REASON_ANR:kind="应用无响应（ANR）";break;
     case ApplicationExitInfo.REASON_LOW_MEMORY:kind="系统因内存不足结束进程";break;
     default:return null;
    }
    String details="系统记录："+e.getDescription()+"\n退出状态："+e.getStatus()+"，最近 RSS："+e.getRss()+" KiB\n";
    if(e.getReason()==ApplicationExitInfo.REASON_CRASH_NATIVE){
     switch(e.getStatus()){
      case 11:details+="SIGSEGV：访问了无效的内存地址。\n";break;
      case 6:details+="SIGABRT：原生代码中止运行。\n";break;
      case 4:details+="SIGILL：执行了非法指令。\n";break;
      case 7:details+="SIGBUS：内存访问发生总线错误。\n";break;
     }
     details+="信号本身无法确定出错函数，请结合运行器日志排查。\n";
    }
    if(e.getReason()==ApplicationExitInfo.REASON_ANR){
     try(InputStream in=e.getTraceInputStream()){
      if(in!=null){
       byte[] buf=new byte[16384];int n=in.read(buf);
       if(n>0)details+="ANR 线程信息\n"+new String(buf,0,n,StandardCharsets.UTF_8)+"\n";
      }
     }catch(Exception ignored){}
    }
    return new Exit(e.getTimestamp(),kind,details);
   }
   return null;
  }
 }
 static String collect(Context c)throws IOException{
  File pending=new File(dir,"pending.txt");
  long since=session.getLong("start",0);
  Exit exit=null;
  try{
   if(Build.VERSION.SDK_INT>=30)exit=Android11.previous(c,session.getInt("pid",0),since);
  }catch(Exception ex){Log.w(TAG,"No system exit information",ex);}
  boolean java=pending.isFile();
  if(!java&&exit==null)return null;
  long when=java?pending.lastModified():exit.time;
  String body=java?read(pending):header(c,when,exit.type)+"最近操作\n"+session.getString("notes","");
  if(exit!=null)body+="\n"+exit.detail;
  body+=tail(c,since)+"\n\n最近操作仅供排查，不能单独证明故障原因。";
  save(when,body);
  if(java)Files.deleteIfExists(pending.toPath());
  return body;
 }
 static void check(Activity a,Runnable start){
  if(checked){start.run();return;}
  new Thread(()->{
   String result=null;
   try{result=collect(a);}catch(Exception ex){Log.w(TAG,"Cannot collect exit information",ex);}
   session.edit().putLong("start",System.currentTimeMillis()).putInt("pid",android.os.Process.myPid()).remove("notes").commit();
   checked=true;
   final String report=result;
   a.runOnUiThread(()->{
    if(a.isFinishing()||a.isDestroyed())return;
    if(report==null){start.run();return;}
    AlertDialog prompt=new AlertDialog.Builder(a).setTitle("上次运行异常退出")
     .setMessage(report.split("\n",2)[0]+"\n报告已保存到「操作 → 崩溃日志」。")
     .setPositiveButton("继续游戏",(d,k)->start.run())
     .setNeutralButton("查看详情",null).setNegativeButton("复制报告",null).setCancelable(false).show();
    prompt.getButton(-3).setOnClickListener(v->details(a,report));
    prompt.getButton(-2).setOnClickListener(v->copy(a,report));
   });
  },"VAReports").start();
 }
 static void copy(Activity a,String text){
  a.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("VA-11",text));
  Toast.makeText(a,"报告已复制",Toast.LENGTH_SHORT).show();
 }
 static void details(Activity a,String text){
  new AlertDialog.Builder(a).setTitle("诊断详情").setMessage(text)
   .setPositiveButton("返回",null).setNeutralButton("复制",(d,k)->copy(a,text))
   .setNegativeButton("导出",(d,k)->{
    Intent share=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text);
    a.startActivity(Intent.createChooser(share,"选择保存或分享报告的应用"));
   }).show();
 }
 static void history(Activity a){
  File[] list=files();
  AlertDialog.Builder dialog=new AlertDialog.Builder(a).setTitle("崩溃日志 · 最近 10 条").setPositiveButton("返回",null);
  if(list.length==0)dialog.setMessage("暂无异常记录。日志仅保存在本机。");
  else{
   String[] reports=new String[list.length],titles=new String[list.length];
   for(int i=0;i<list.length;i++){
    try{reports[i]=read(list[i]);}catch(IOException e){reports[i]="无法读取报告";}
    titles[i]=reports[i].split("\n",2)[0];
   }
   dialog.setItems(titles,(d,k)->details(a,reports[k]));
  }
  dialog.setNeutralButton("查看示例",(d,k)->details(a,"【示例，未发生崩溃，不计入历史】\n"+
   header(a,System.currentTimeMillis(),"Java 异常")+stack(new IllegalStateException("模拟异常，仅用于检查报告格式"))+"\n最近操作\n"+notes));
  dialog.show();
 }
}
