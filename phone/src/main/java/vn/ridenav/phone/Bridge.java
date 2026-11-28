package vn.ridenav.phone;
import android.content.Context;import com.google.android.gms.wearable.*;
final class Bridge {
 static void send(Context c,String text,int meters,int seconds,boolean active,double[] path,double lat,double lon){
  PutDataMapRequest req=PutDataMapRequest.create("/ridenav/session");DataMap m=req.getDataMap();m.putString("instruction",text);m.putInt("meters",meters);m.putInt("seconds",seconds);m.putBoolean("active",active);m.putDoubleArray("path",path);m.putDouble("lat",lat);m.putDouble("lon",lon);m.putLong("time",System.currentTimeMillis());Wearable.getDataClient(c).putDataItem(req.asPutDataRequest().setUrgent()).addOnFailureListener(e->android.util.Log.w("RideNav","Wear sync failed",e));
 }
}
