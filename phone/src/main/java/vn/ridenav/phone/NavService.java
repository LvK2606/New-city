package vn.ridenav.phone;
import android.app.*;import android.content.*;import android.os.*;import android.location.*;import android.speech.tts.TextToSpeech;import java.util.*;import java.util.concurrent.*;import vn.ridenav.core.Geometry;import vn.ridenav.core.Geometry.Pt;import vn.ridenav.core.RouteProgress;
public class NavService extends Service implements LocationListener {
 static volatile Router.Route planned;static volatile Pt target;static volatile String mode="motor_scooter",endpoint="https://valhalla1.openstreetmap.de/route",status="Chưa dẫn đường";static volatile Pt current;static volatile boolean active=false,ended=false;static volatile int meters=-1,seconds=-1;static volatile double speed=-1,remaining=-1;
 private LocationManager lm;private TextToSpeech tts;private boolean speechReady=false,arrived=false;private int segment=0,lastSpoken=-1,off=0,generation=0;private double along=0;private long lastReroute=0,lastFixElapsed=0;private boolean routing=false,rerouteFailed=false;private RouteProgress progress;private final ExecutorService worker=Executors.newSingleThreadExecutor();private final Handler main=new Handler(Looper.getMainLooper());
 @Override public IBinder onBind(Intent i){return null;}
 @Override public void onCreate(){super.onCreate();lm=getSystemService(LocationManager.class);getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("nav","Dẫn đường",NotificationManager.IMPORTANCE_LOW));tts=new TextToSpeech(this,s->{if(s==TextToSpeech.SUCCESS&&tts!=null){int result=tts.setLanguage(Locale.forLanguageTag("vi-VN"));speechReady=result>=0;}});}
 private Notification note(String text){PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,NavService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);return new Notification.Builder(this,"nav").setSmallIcon(android.R.drawable.ic_menu_directions).setContentTitle("RideNav").setContentText(text).setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null,"Dừng",stop).build()).build();}
 private void reset(Router.Route r){progress=new RouteProgress(r.points);segment=0;along=0;off=0;lastSpoken=-1;lastFixElapsed=0;rerouteFailed=false;remaining=progress.total();}
 @Override public int onStartCommand(Intent intent,int flags,int id){if(intent!=null&&"stop".equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}if(active)return START_NOT_STICKY;startForeground(12,note("Đang chờ GPS"));if(planned==null){stopSelf();return START_NOT_STICKY;}active=true;ended=false;arrived=false;generation++;reset(planned);meters=-1;seconds=-1;speed=-1;status="Đang chờ GPS";try{lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,this);}catch(Exception e){status="GPS không khả dụng";stopSelf();}return START_NOT_STICKY;}
 @Override public void onLocationChanged(Location l){
  if(!active||planned==null)return;
  long elapsed=SystemClock.elapsedRealtime();
  if(l.getElapsedRealtimeNanos()>0&&elapsed-l.getElapsedRealtimeNanos()/1000000>10000)return;
  Pt p=new Pt(l.getLatitude(),l.getLongitude());current=p;speed=l.hasSpeed()?Math.max(0,l.getSpeed()*3.6):-1;
  if(!l.hasAccuracy()||l.getAccuracy()>60){status="GPS yếu — chờ tín hiệu";meters=-1;seconds=-1;publish(p,planned);return;}
  Router.Route r=planned;double dt=lastFixElapsed==0?10:Math.min(30,Math.max(1,(elapsed-lastFixElapsed)/1000.0));lastFixElapsed=elapsed;
  RouteProgress.Match match=progress.project(p,segment,along,Math.max(160,dt*Math.max(12,speed/3.6+10)+80));
  if(match.error>Math.max(65,l.getAccuracy()*1.8)){
   off++;meters=-1;seconds=-1;status=rerouteFailed?"Không thể tính lại đường — chờ kết nối":"Ngoài tuyến — đang kiểm tra";
   if(off>=3&&elapsed-lastReroute>15000&&!routing&&target!=null){
    routing=true;lastReroute=elapsed;final int g=generation;Pt dest=target;String m=mode,url=endpoint;
    worker.execute(()->{try{Router.requireNetwork(this);Router.Route next=Router.route(p,dest,m,url);main.post(()->{if(active&&generation==g){planned=next;reset(next);routing=false;}});}catch(Exception e){main.post(()->{if(active&&generation==g){routing=false;rerouteFailed=true;status="Không thể tính lại đường — chờ kết nối";publish(p,planned);}});}});
   }publish(p,r);return;
  }
  off=0;rerouteFailed=false;if(match.along>=along){along=match.along;segment=match.segment;}remaining=progress.remaining(along);
  if(target!=null&&Geometry.distance(p,target)<30&&remaining<35){arrived=true;status="Đã đến nơi";meters=0;seconds=0;remaining=0;publish(p,r);if(speechReady)tts.speak(status,TextToSpeech.QUEUE_FLUSH,null,"arrival");stopSelf();return;}
  int k=0;while(k<r.steps.size()-1&&progress.at(r.steps.get(k).at)<=along+8)k++;
  Router.Step step=r.steps.get(k);meters=(int)Math.round(Math.max(0,progress.at(step.at)-along));seconds=(int)Math.round(r.seconds*remaining/Math.max(1,progress.total()));status=step.text;
  if(speechReady&&k!=lastSpoken&&meters<=180){lastSpoken=k;tts.speak(status,TextToSpeech.QUEUE_FLUSH,null,"step"+k);}publish(p,r);
 }
 private void publish(Pt p,Router.Route r){getSystemService(NotificationManager.class).notify(12,note(status+(meters>=0?" · "+meters+" m":"")));int from=Math.min(segment,r.points.size()-1);int stride=Math.max(1,(r.points.size()-from+119)/120);ArrayList<Double> a=new ArrayList<>();for(int i=from;i<r.points.size();i+=stride){Pt q=r.points.get(i);a.add(q.lat);a.add(q.lon);}if((r.points.size()-1-from)%stride!=0){Pt end=r.points.get(r.points.size()-1);a.add(end.lat);a.add(end.lon);}double[] arr=new double[a.size()];for(int i=0;i<arr.length;i++)arr[i]=a.get(i);Bridge.send(this,status,meters,seconds,true,arr,p.lat,p.lon,speed,remaining);}
 @Override public void onProviderDisabled(String p){status="GPS đã tắt";meters=-1;seconds=-1;Bridge.send(this,status,-1,-1,true,new double[0],0,0);}
 @Override public void onProviderEnabled(String p){} @Override public void onStatusChanged(String p,int s,Bundle b){}
 @Override public void onDestroy(){active=false;ended=true;generation++;if(lm!=null)lm.removeUpdates(this);if(tts!=null){if(arrived){TextToSpeech engine=tts;main.postDelayed(engine::shutdown,2500);}else tts.shutdown();}worker.shutdownNow();if(!arrived&&!status.equals("GPS không khả dụng"))status="Đã dừng";Bridge.send(this,status,arrived?0:-1,arrived?0:-1,false,new double[0],0,0);stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}
