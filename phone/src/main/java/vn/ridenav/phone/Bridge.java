package vn.ridenav.phone;
import vn.ridenav.core.PathCodec;import android.content.Context;import com.google.android.gms.wearable.*;
final class Bridge {
 static void send(Context c,String text,int meters,int seconds,boolean active,double[] path,double lat,double lon){
  send(c,text,meters,seconds,active,path,lat,lon,-1,-1);
 }
 static void send(Context c,String text,int meters,int seconds,boolean active,double[] path,double lat,double lon,double speed,double remaining){
  PutDataMapRequest req=PutDataMapRequest.create("/ridenav/session");DataMap m=req.getDataMap();m.putString("instruction",text);m.putInt("meters",meters);m.putInt("seconds",seconds);m.putBoolean("active",active);byte[] payload;try{payload=PathCodec.encode(path);}catch(IllegalArgumentException e){android.util.Log.w("RideNav","Invalid route payload",e);payload=new byte[0];}m.putByteArray("path_v3",payload);m.putDouble("lat",lat);m.putDouble("lon",lon);m.putDouble("speed",speed);m.putDouble("remaining",remaining);m.putInt("protocol",3);m.putLong("time",System.currentTimeMillis());Wearable.getDataClient(c).putDataItem(req.asPutDataRequest().setUrgent()).addOnFailureListener(e->android.util.Log.w("RideNav","Wear sync failed",e));
 }
}
