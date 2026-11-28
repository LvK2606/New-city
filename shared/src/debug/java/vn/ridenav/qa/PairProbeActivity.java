package vn.ridenav.qa;
import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.TextView;
import com.google.android.gms.wearable.*;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/** Debug-only QA: actual GMS DataClient + MessageClient; no substitute transport. */
public final class PairProbeActivity extends Activity implements DataClient.OnDataChangedListener, MessageClient.OnMessageReceivedListener {
 private static final String TAG="RideNavPairQA", DATA="/ridenav/qa/request", ACK="/ridenav/qa/ack";
 private static final Pattern NONCE=Pattern.compile("[a-f0-9]{32}");
 private String nonce,role;private TextView text;
 private final Handler h=new Handler(Looper.getMainLooper());private boolean acknowledged=false;
 private final Runnable pulse=new Runnable(){public void run(){
   Wearable.getNodeClient(PairProbeActivity.this).getConnectedNodes().addOnSuccessListener(nodes->{
    for(Node n:nodes)Log.i(TAG,"NODE "+role+" "+n.getId()+" nearby="+n.isNearby());
    if("phone".equals(role)&&!acknowledged&&!nodes.isEmpty()){
     PutDataMapRequest req=PutDataMapRequest.create(DATA);
     req.getDataMap().putString("nonce",nonce);req.getDataMap().putLong("stamp",System.currentTimeMillis());
     Wearable.getDataClient(PairProbeActivity.this).putDataItem(req.asPutDataRequest().setUrgent()).addOnSuccessListener(item->Log.i(TAG,"DATA_PUBLISHED "+nonce)).addOnFailureListener(e->Log.w(TAG,"publish failed",e));
    }
   }).addOnFailureListener(e->Log.w(TAG,"nodes failed",e));
   h.postDelayed(this,3000);
 }};
 @Override public void onCreate(Bundle b){super.onCreate(b);text=new TextView(this);text.setTextSize(18);setContentView(text);
  role=getIntent().getStringExtra("role");nonce=getIntent().getStringExtra("nonce");
  if(nonce==null||!NONCE.matcher(nonce).matches()||!("phone".equals(role)||"watch".equals(role))){finish();return;}
  text.setText("Pair QA: "+role);Wearable.getDataClient(this).addListener(this);Wearable.getMessageClient(this).addListener(this);h.post(pulse);
 }
 @Override public void onDataChanged(DataEventBuffer events){
  if(!"watch".equals(role))return;
  for(DataEvent event:events){DataItem item=event.getDataItem();if(event.getType()!=DataEvent.TYPE_CHANGED||!DATA.equals(item.getUri().getPath()))continue;
   String actual=DataMapItem.fromDataItem(item).getDataMap().getString("nonce");
   if(!nonce.equals(actual))continue;
   String node=item.getUri().getHost();if(node==null)continue;
   Log.i(TAG,"DATA_RECEIVED "+nonce+" source="+node);runOnUiThread(()->text.setText("Pair QA received "+nonce));
   Wearable.getMessageClient(this).sendMessage(node,ACK,nonce.getBytes(StandardCharsets.UTF_8)).addOnSuccessListener(id->Log.i(TAG,"ACK_SENT "+nonce)).addOnFailureListener(e->Log.w(TAG,"ack failed",e));
  }
 }
 @Override public void onMessageReceived(MessageEvent event){
  if("phone".equals(role)&&ACK.equals(event.getPath())&&nonce.equals(new String(event.getData(),StandardCharsets.UTF_8))){
   acknowledged=true;Log.i(TAG,"ACK_RECEIVED "+nonce+" source="+event.getSourceNodeId());runOnUiThread(()->text.setText("Pair QA PASS "+nonce));
  }
 }
 @Override public void onDestroy(){h.removeCallbacks(pulse);Wearable.getDataClient(this).removeListener(this);Wearable.getMessageClient(this).removeListener(this);super.onDestroy();}
}
