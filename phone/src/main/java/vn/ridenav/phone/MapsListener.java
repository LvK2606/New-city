package vn.ridenav.phone;
import android.service.notification.*;import android.app.Notification;import android.os.Bundle;import android.content.Context;
public class MapsListener extends NotificationListenerService {
 @Override public void onNotificationPosted(StatusBarNotification sbn){if(!"com.google.android.apps.maps".equals(sbn.getPackageName())||NavService.active||!getSharedPreferences("settings",MODE_PRIVATE).getBoolean("maps",false))return;Notification n=sbn.getNotification();if(!Notification.CATEGORY_NAVIGATION.equals(n.category))return;Bundle b=n.extras;CharSequence title=b.getCharSequence(Notification.EXTRA_TITLE),text=b.getCharSequence(Notification.EXTRA_TEXT);if(title!=null)Bridge.send(this,title+(text==null?"":" · "+text),-1,-1,true,new double[0],0,0);}
 @Override public void onNotificationRemoved(StatusBarNotification sbn){if("com.google.android.apps.maps".equals(sbn.getPackageName())&&!NavService.active&&getSharedPreferences("settings",MODE_PRIVATE).getBoolean("maps",false)&&Notification.CATEGORY_NAVIGATION.equals(sbn.getNotification().category))Bridge.send(this,"Google Maps đã kết thúc",-1,-1,false,new double[0],0,0);}
}
