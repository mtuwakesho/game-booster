package com.bravian.dlsbooster;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.*;
import android.net.wifi.WifiManager;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.InputStream;
import java.net.URL;

public class MainActivity extends Activity {
 LinearLayout page; TextView stats,speed; Button big; View graph; String tab="Dashboard";
 final Handler h=new Handler(Looper.getMainLooper());
 final Runnable tick=new Runnable(){public void run(){refresh();h.postDelayed(this,1000);}};

 protected void onCreate(Bundle b){super.onCreate(b);
  if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);
  show("Dashboard");}
 protected void onResume(){super.onResume();h.post(tick);}
 protected void onPause(){super.onPause();h.removeCallbacks(tick);}

 TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(24,20,24,20);page.addView(t);return t;}
 GradientDrawable bg(int c){GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(32);return g;}
 Button button(String s,int color,final Runnable r){Button x=new Button(this);x.setText(s);x.setTextColor(Color.WHITE);x.setBackground(bg(color));
  x.setOnClickListener(new View.OnClickListener(){public void onClick(View v){r.run();}});
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,10,0,10);page.addView(x,p);return x;}
 void nav(final String name){button(name,0xFF12233D,new Runnable(){public void run(){show(name);}});}
 void send(String a){startForegroundService(new Intent(this,MonitorService.class).setAction(a));}

 void show(String name){
  tab=name;stats=null;big=null;graph=null;
  ScrollView s=new ScrollView(this);s.setFitsSystemWindows(true);
  page=new LinearLayout(this);page.setOrientation(1);page.setPadding(32,32,32,32);s.addView(page);setContentView(s);
  text(name.equals("Dashboard")?"⚡ DLS 26 BOOSTER":name,24,0xFF00E676);
  if(name.equals("Dashboard")){
   stats=text("",16,Color.WHITE);stats.setBackground(bg(0xFF0D1522));
   big=button("START BOOST",0xFF1565C0,new Runnable(){public void run(){send(MonitorService.boost?"STOP":"START");}});
   big.setTextSize(24);big.setMinHeight(220);
   text("Latency, last 60 tests (to 1.1.1.1, not the DLS server)",12,Color.GRAY);
   graph=new View(this){Paint p=new Paint();protected void onDraw(Canvas c){
    synchronized(MonitorService.history){float w=getWidth()/60f;int i=0;
     for(int v:MonitorService.history){p.setColor(v<0?Color.RED:0xFF00B0FF);float top=v<0?0:getHeight()-Math.min(v,400)*getHeight()/400f;c.drawRect(i*w,top,i*w+w-3,getHeight(),p);i++;}}}};
   page.addView(graph,new LinearLayout.LayoutParams(-1,260));
   button("LAUNCH DLS 26",0xFF00703A,new Runnable(){public void run(){Intent i=getPackageManager().getLaunchIntentForPackage(MonitorService.GAME);
    if(i!=null)startActivity(i);else Toast.makeText(MainActivity.this,"DLS 26 not found",0).show();}});
   nav("Speed Test");nav("History");nav("Settings");nav("About");
   refresh();return;
  }
  if(name.equals("Speed Test")){
   speed=text("Downloads about 5 MB (uses data). Don't run during a match.",16,Color.WHITE);
   button("RUN TEST",0xFF1565C0,new Runnable(){public void run(){speedTest();}});
  }else if(name.equals("History")){
   text(getSharedPreferences("p",0).getString("log","No sessions yet."),14,Color.WHITE);
   button("CLEAR HISTORY",0xFF7F1D1D,new Runnable(){public void run(){getSharedPreferences("p",0).edit().remove("log").apply();show("History");}});
  }else if(name.equals("Settings")){
   Switch a=new Switch(this);a.setText("Automatic boost when DLS 26 opens");a.setTextColor(Color.WHITE);
   a.setChecked(getSharedPreferences("p",0).getBoolean("auto",false));
   a.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){public void onCheckedChanged(CompoundButton c,boolean on){getSharedPreferences("p",0).edit().putBoolean("auto",on).apply();}});
   page.addView(a);
   button("1. Allow Usage Access",0xFF12233D,open(Settings.ACTION_USAGE_ACCESS_SETTINGS));
   button("2. Start game detection",0xFF00703A,new Runnable(){public void run(){send("WATCH");}});
   button("Stop all monitoring",0xFF7F1D1D,new Runnable(){public void run(){startService(new Intent(MainActivity.this,MonitorService.class).setAction("QUIT"));}});
   button("Data Saver (limit background data)",0xFF12233D,open("android.settings.DATA_USAGE_SETTINGS"));
   button("Wi-Fi settings",0xFF12233D,open(Settings.ACTION_WIFI_SETTINGS));
  }else text("Monitors your connection for DLS 26 only. It cannot raise internet speed, control your router or close other apps.\n\nUnstable? Move closer to the router, use 5 GHz when near it, pause downloads and updates, restart the router, or try mobile data.",16,Color.WHITE);
  nav("Dashboard");
 }

 Runnable open(final String action){return new Runnable(){public void run(){try{startActivity(new Intent(action));}catch(Exception e){startActivity(new Intent(Settings.ACTION_SETTINGS));}}};}

 void refresh(){
  if(!tab.equals("Dashboard")||stats==null)return;
  ConnectivityManager cm=getSystemService(ConnectivityManager.class);
  NetworkCapabilities c=cm.getNetworkCapabilities(cm.getActiveNetwork());
  boolean wifi=c!=null&&c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
  String net=c==null?"Disconnected":wifi?"Wi-Fi":c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)?"Mobile data":"Other";
  boolean online=c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
  String signal=wifi?((WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE)).getConnectionInfo().getRssi()+" dBm":"n/a";
  String down=c==null?"n/a":c.getLinkDownstreamBandwidthKbps()/1000+" Mbps (Android estimate)";
  boolean installed=getPackageManager().getLaunchIntentForPackage(MonitorService.GAME)!=null;
  int sent=MonitorService.sent,count=MonitorService.count,failed=sent>0?100*MonitorService.lost/sent:0;
  long avg=count>0?MonitorService.sum/count:0,secs=(System.currentTimeMillis()-MonitorService.boostStart)/1000;
  String quality=sent==0?"not tested":failed>5||avg>200?"Poor":failed>1||avg>100?"Fair":"Good";
  stats.setText("DLS 26: "+(installed?"Installed":"Not found")+"\nGame: "+(MonitorService.running?(MonitorService.gameOn?"Running":"Not in foreground"):"Detection off")
   +"\nNetwork: "+net+(online?" (internet OK)":" (no internet)")+"\nSignal: "+signal+"\nBandwidth: "+down
   +"\nPing: "+(MonitorService.ping<0?"--":MonitorService.ping+" ms")+"  Avg: "+avg+"  Max: "+MonitorService.max
   +"\nFailed connections (loss estimate): "+failed+"%\nDNS lookup: "+(MonitorService.dns<0?"--":MonitorService.dns+" ms")+"\nStability: "+quality
   +"\nGaming Mode: "+(MonitorService.boost?"ON "+secs/60+"m "+secs%60+"s":"OFF")+"\nLast test: "+MonitorService.lastTest);
  big.setText(MonitorService.boost?"STOP BOOST":"START BOOST");graph.invalidate();
 }

 void speedTest(){
  speed.setText("Testing...");final TextView out=speed;
  new Thread(){public void run(){String r;
   try{long t=System.nanoTime(),total=0;byte[] buf=new byte[16384];int n;
    try(InputStream in=new URL("https://speed.cloudflare.com/__down?bytes=5000000").openStream()){while((n=in.read(buf))>0)total+=n;}
    r=String.format("Download: %.1f Mbps",total*8000.0/(System.nanoTime()-t));
   }catch(Exception e){r="Test failed: check your connection.";}
   final String result=r;h.post(new Runnable(){public void run(){out.setText(result);}});}}.start();
 }
}
