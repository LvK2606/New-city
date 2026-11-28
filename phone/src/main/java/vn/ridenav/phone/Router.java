package vn.ridenav.phone;
import vn.ridenav.core.Geometry;
import vn.ridenav.core.Geometry.Pt;
import org.json.*;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import java.net.*;import java.io.*;import java.nio.charset.StandardCharsets;import java.util.*;
final class Router {
 static final class Step { final int at; final String text; Step(int a,String t){at=a;text=t;} }
 static final class Route { final List<Pt> points=new ArrayList<>(); final List<Step> steps=new ArrayList<>(); double seconds; }
 static boolean allowedEndpoint(String url){
  try{URL u=new URL(url);return "https".equalsIgnoreCase(u.getProtocol()) ||
    (BuildConfig.DEBUG && "http://10.0.2.2:8765/route".equals(url));}
  catch(Exception e){return false;}
 }
 static void requireNetwork(Context context)throws IOException{
  ConnectivityManager cm=context.getSystemService(ConnectivityManager.class);
  android.net.Network network=cm==null?null:cm.getActiveNetwork();
  NetworkCapabilities caps=network==null?null:cm.getNetworkCapabilities(network);
  if(caps==null||!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))throw new IOException("Không có kết nối mạng");
 }
 static String request(String url,String body)throws Exception{
  URL parsed=new URL(url);if(!allowedEndpoint(url))throw new IOException("HTTPS required");HttpURLConnection c=(HttpURLConnection)parsed.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(15000);c.setRequestProperty("User-Agent","RideNav-Prototype/0.1 (https://github.com/LvK2606/New-city)");
  try{if(body!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream o=c.getOutputStream()){o.write(body.getBytes(StandardCharsets.UTF_8));}}if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){out.write(buf,0,n);if(out.size()>8000000)throw new IOException("Response too large");}return out.toString("UTF-8");}}finally{c.disconnect();}
 }
 static Pt search(String query)throws Exception{
  String[] parts=query.trim().split(",");if(parts.length==2){try{double a=Double.parseDouble(parts[0].trim()),b=Double.parseDouble(parts[1].trim());if(Math.abs(a)<=90&&Math.abs(b)<=180)return new Pt(a,b);}catch(NumberFormatException ignored){}}
  JSONArray arr=new JSONArray(request("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&countrycodes=vn&q="+URLEncoder.encode(query,"UTF-8"),null));if(arr.length()==0)throw new IOException("Không tìm thấy địa điểm");JSONObject o=arr.getJSONObject(0);return new Pt(o.getDouble("lat"),o.getDouble("lon"));
 }
 static Route route(Pt start,Pt end,String costing,String endpoint)throws Exception{
  JSONArray locations=new JSONArray();for(Pt p:new Pt[]{start,end})locations.put(new JSONObject().put("lat",p.lat).put("lon",p.lon));
  JSONObject req=new JSONObject().put("locations",locations).put("costing",costing).put("units","kilometers").put("language","vi-VN");
  JSONObject trip=new JSONObject(request(endpoint,req.toString())).getJSONObject("trip");Route r=new Route();r.seconds=trip.getJSONObject("summary").getDouble("time");JSONArray legs=trip.getJSONArray("legs");
  for(int j=0;j<legs.length();j++){JSONObject leg=legs.getJSONObject(j);int offset=r.points.size();r.points.addAll(Geometry.decode(leg.getString("shape")));JSONArray ms=leg.getJSONArray("maneuvers");for(int k=0;k<ms.length();k++){JSONObject m=ms.getJSONObject(k);r.steps.add(new Step(offset+m.getInt("begin_shape_index"),m.optString("instruction","Tiếp tục")));}}
  for(Step step:r.steps)if(step.at<0||step.at>=r.points.size())throw new IOException("Chỉ dẫn không hợp lệ");if(r.points.size()<2||r.steps.isEmpty())throw new IOException("Tuyến đường không hợp lệ");return r;
 }
}
