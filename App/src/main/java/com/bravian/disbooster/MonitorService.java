package com.bravian.dlsbooster;
import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.net.*;
import android.net.wifi.WifiManager;
import android.os.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MonitorService extends Service {
 static final String GAME="com.firsttouchgames.dls7";
 static volatile boolean running,boost,gameOn;
 static volatile int ping=-1,dns=-1,sent,lost,max,count; static volatile long sum,boostStart;
 static volatile String lastTest="never";
 static final ArrayList<Integer> history=new ArrayList<Integer>();
 private Thread worker; private boolean manual,dismissed,warned; private int bad; private long lastEvent;

 public IBinder onBind(Intent i){return null;}

 public int onStartCommand(Intent i,int f,int id){
  String a=i==null?null:i.getAction();
  if("QUIT".equals(a)){stopSelf();return START_NOT_STICKY;}
  NotificationManager n=getSystemService(NotificationManager.class);
  n.createNotificationChannel(new NotificationChannel("m","Monitoring",NotificationManager.IMPORTANCE_LOW));
  n.createNotificationChannel(new NotificationChannel("a","Alerts",NotificationManager.IMPORTANCE_DEFAULT));
  startForeground(1,note("m","Watching for DLS 26"));
  if("START".equals(a)){manual=true;start();}
  if("STOP".equals(a)){manual=false;dismissed=true;end();}
  if(worker==null){running=true;lastEvent=System.currentTimeMillis()-60000;
   worker=new Thread(){public void run(){loop();}};worker.start();}
  return START_STICKY;
 }

 Notification note(String ch,String text){
  PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
  PendingIntent go=PendingIntent.getService(this,1,new Intent(this,MonitorService.class).setAction("START"),PendingIntent.FLAG_IMMUTABLE);
  Notification.Builder b=new Notification.Builder(this,ch).setSmallIcon(R.drawable.icon).setContentTitle("DLS 26 Booster").setContentText(text).setContentIntent(open);
  if(!boost)b.addAction(new Notification.Action.Builder(null,"START BOOST",go).build());
  return b.build();
 }

 void checkGame(){
  long now=System.currentTimeMillis();
  UsageEvents ev=getSystemService(UsageStatsManager.class).queryEvents(lastEvent,now);
  UsageEvents.Event e=new UsageEvents.Event();
  while(ev!=null&&ev.hasNextEvent()){ev.getNextEvent(e);
   if(e.getEventType()==UsageEvents.Event.ACTIVITY_RESUMED)gameOn=GAME.equals(e.getPackageName());}
  lastEvent=now;
 }

 synchronized void start(){
  if(boost)return;
  boost=true;sent=lost=max=count=0;sum=0;bad=0;boostStart=System.currentTimeMillis();
  synchronized(history){history.clear();}
 }

 synchronized void end(){
  if(!boost)return;
  boost=false;
  if(sent==0)return;
  SharedPreferences p=getSharedPreferences("p",0);
  String row=new SimpleDateFormat("dd MMM HH:mm",Locale.US).format(new Date())+"  "+(System.currentTimeMillis()-boostStart)/60000+" min | avg "+(count>0?sum/count:0)+" ms | max "+max+" ms | failed "+(100*lost/sent)+"%\n";
  p.edit().putString("log",row+p.getString("log","")).apply();
 }

 static int connect(){
  long t=System.nanoTime();
  try(Socket s=new Socket()){s.connect(new InetSocketAddress("1.1.1.1",443),1500);return (int)((System.nanoTime()-t)/1000000);}
  catch(Exception e){return -1;}
 }

 void loop(){
  boolean was=false; NotificationManager n=getSystemService(NotificationManager.class);
  while(running){
   checkGame();
   if(gameOn&&!was){dismissed=false;
    if(getSharedPreferences("p",0).getBoolean("auto",false))start();
    else if(!boost)n.notify(2,note("a","DLS 26 opened. Start Gaming Mode?"));}
   if(!gameOn&&was){manual=false;end();}
   was=gameOn;
   if(boost){
    int r=connect();ping=r;sent++;
    if(r<0)lost++;else{sum+=r;count++;max=Math.max(max,r);}
    synchronized(history){history.add(r);if(history.size()>60)history.remove(0);}
    if(sent%10==1){long t=System.nanoTime();
     try{InetAddress.getByName("example.com");dns=(int)((System.nanoTime()-t)/1000000);}catch(Exception e){dns=-1;}}
    lastTest=new SimpleDateFormat("HH:mm:ss",Locale.US).format(new Date());
    bad=(r<0||r>200)?bad+1:0;
    if(bad==3&&!warned){warned=true;n.notify(3,note("a",r<0?"Connection lost. Check Wi-Fi or try mobile data.":"High latency. Move closer to the router."));}
    if(bad==0)warned=false;
   }
   try{Thread.sleep(boost?2000:3000);}catch(InterruptedException e){return;}
  }
 }

 public void onDestroy(){end();running=false;gameOn=false;if(worker!=null)worker.interrupt();}
}
