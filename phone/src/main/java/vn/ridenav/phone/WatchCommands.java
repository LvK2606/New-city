package vn.ridenav.phone;
import android.content.Intent;
import com.google.android.gms.wearable.*;
public final class WatchCommands extends WearableListenerService {
 @Override public void onMessageReceived(MessageEvent e){if("/ridenav/stop".equals(e.getPath())&&NavService.active)stopService(new Intent(this,NavService.class));}
}
