package com.x1y9.app;

import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.util.Log;
import java.util.*;

public final class PenBridgeService extends Service {
    private static final String TAG="LenovoPenV2", CH="pen_bridge";
    // BluetoothProfile.HID_HOST is a hidden constant, but its value is stable (4).
    private static final int HID_HOST_PROFILE=4;
    private static final String ACTION_HID_STATE="android.bluetooth.hid.profile.action.CONNECTION_STATE_CHANGED";
    private static final UUID COMMON=UUID.fromString("0000fe41-cc7a-482a-984a-7f2ed5b3e512");
    private static final UUID HAPTIC_SERVICE=UUID.fromString("00000000-000f-11e1-9ab4-0002a5d5c51b");
    private static final UUID HAPTIC_CON=UUID.fromString("00000006-000f-11e1-9ab4-0002a5d5c51b");
    private static final UUID HAPTIC_IMP=UUID.fromString("00000008-000f-11e1-9ab4-0002a5d5c51b");
    private static final UUID HAPTIC_SWITCH=UUID.fromString("0000000e-000f-11e1-9ab4-0002a5d5c51b");
    private static final UUID BATTERY_SERVICE=UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb");
    private static final UUID BATTERY_LEVEL=UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb");
    private static final UUID BATTERY_POWER_STATE=UUID.fromString("00002a1a-0000-1000-8000-00805f9b34fb");
    private static final UUID BATTERY_LEVEL_STATUS=UUID.fromString("00002a1b-0000-1000-8000-00805f9b34fb");
    private static final String ACTION_BATTERY_LEVEL="android.bluetooth.device.action.BATTERY_LEVEL_CHANGED";
    private final Handler h=new Handler(Looper.getMainLooper());
    private final ArrayDeque<byte[]> queue=new ArrayDeque<>();
    private BluetoothGatt gatt;
    private BluetoothGattCharacteristic common,hapticCon,hapticImp,hapticSwitch,batteryLevel,batteryPower,batteryStatus;
    private int penBattery=-1; private long batteryReadAt;
    private BatteryPopup popup;
    private boolean connecting, gattConnected, configuring, hapticEnabled, receiverRegistered;
    private int configGen;
    private Runnable pendingHaptic; private long pendingHapticAt;
    private boolean lastHidState;

    private final Runnable hidPoll=new Runnable(){
        @Override public void run(){ syncHidState(); h.postDelayed(this,1500); }
    };
    private final Runnable connectTask=new Runnable(){
        @Override public void run(){ connectIfAllowed(); }
    };
    private final Runnable connectTimeout=new Runnable(){
        @Override public void run(){
            if(connecting&&!gattConnected){
                logw("GATT attach timeout; will retry while HID stays connected");
                closeGatt();
                if(hidConnected()) scheduleConnect(2000);
            }
        }
    };
    private final BroadcastReceiver btReceiver=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(i!=null&&ACTION_BATTERY_LEVEL.equals(i.getAction())){
                logi("BT battery broadcast level="+i.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL",-1)+" dev="+i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE));
                return;
            }
            h.post(PenBridgeService.this::syncHidState);
        }
    };
    private final Runnable batteryPoll=new Runnable(){
        @Override public void run(){ readBattery(false); h.postDelayed(this,15000); }
    };

    public static void start(Context c){Intent i=new Intent(c,PenBridgeService.class);if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);}

    @Override public void onCreate(){
        super.onCreate();
        makeNotification();
        popup=new BatteryPopup(this);
        IntentFilter f=new IntentFilter();
        f.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        f.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction(ACTION_HID_STATE);
        f.addAction(ACTION_BATTERY_LEVEL);
        try{ registerReceiver(btReceiver,f); receiverRegistered=true; }catch(Throwable t){ loge("registerReceiver",t); }
        h.post(hidPoll);
        h.postDelayed(batteryPoll,15000);
        lastHidState=hidConnected();
        logi("service started, HID connected="+lastHidState);
        syncHidState();
    }

    @Override public int onStartCommand(Intent i,int f,int id){
        if(i!=null){
            String a=i.getAction();
            if("reconfigure".equals(a)){
                closeGatt();
                scheduleConnect(500);
            }else if("com.x1y9.probe.HAPTIC_IMPACT".equals(a)){
                impact(i.getIntExtra("wave",1),i.getIntExtra("level",3),i.getIntExtra("repeat",1));
            }else if("com.x1y9.probe.HAPTIC_CONTINUOUS".equals(a)){
                continuous(i.getIntExtra("wave",33),i.getIntExtra("level",3),i.getIntExtra("friction",1),i.getIntExtra("mode",1));
            }else if("com.x1y9.probe.HAPTIC_STOP".equals(a)){
                stopHaptic();
            }else if("com.x1y9.probe.PEN_ATTACHED".equals(a)){
                showPenAttachedPopup();
            }else if("com.x1y9.probe.PEN_DETACHED".equals(a)){
                onPenDetached(i);
            }else if("com.x1y9.probe.HID_REFRESH".equals(a)){
                refreshHid("manual");
            }
        }
        return START_STICKY;
    }
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onDestroy(){
        h.removeCallbacksAndMessages(null);
        if(receiverRegistered){ try{ unregisterReceiver(btReceiver); }catch(Throwable t){} receiverRegistered=false; }
        closeGatt();
        if(popup!=null)popup.dismiss();
        super.onDestroy();
    }

    private void logi(String s){ Log.i(TAG,s); appendLog("I",s); }
    private void logw(String s){ Log.w(TAG,s); appendLog("W",s); }
    private void loge(String s,Throwable t){ Log.e(TAG,s,t); appendLog("E",s+(t!=null?(": "+t):"")); }
    private void appendLog(String lvl,String s){
        try{
            java.io.File f=new java.io.File(getFilesDir(),"penbridge.log");
            if(f.length()>65536)f.delete();
            java.io.FileOutputStream fo=new java.io.FileOutputStream(f,true);
            String ts=new java.text.SimpleDateFormat("MM-dd HH:mm:ss.SSS",java.util.Locale.US).format(new java.util.Date());
            fo.write((ts+" "+lvl+" "+s+"\n").getBytes("UTF-8"));
            fo.close();
        }catch(Throwable ignored){}
    }
    private void makeNotification(){NotificationManager n=getSystemService(NotificationManager.class);if(Build.VERSION.SDK_INT>=26)n.createNotificationChannel(new NotificationChannel(CH,"联想手写笔适配",NotificationManager.IMPORTANCE_LOW));PendingIntent pi=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);Notification x=new Notification.Builder(this,CH).setSmallIcon(android.R.drawable.ic_menu_edit).setContentTitle("联想手写笔已适配").setContentText("原厂手势与防误触服务正在运行").setContentIntent(pi).setOngoing(true).build();startForeground(9,x);}
    private boolean btAllowed(){return Build.VERSION.SDK_INT<31||checkSelfPermission("android.permission.BLUETOOTH_CONNECT")==PackageManager.PERMISSION_GRANTED;}
    private BluetoothDevice findPairedPen(BluetoothAdapter adapter){
        for(BluetoothDevice device:adapter.getBondedDevices()){
            String name=device.getName();
            if(name!=null&&(name.equals("Lenovo Tab Pen Pro")||name.startsWith("Lenovo Tab Pen Pro ")))return device;
        }
        return null;
    }

    // The pen only accepts one LE link.  If this app opens its own GATT connection while the
    // system HOGP/HID host is down, the ACL is held by us and the HID host stops reconnecting,
    // leaving the pen's buttons/gestures dead until the user reconnects manually.
    // Therefore: only attach GATT after the system HID host is already connected, and release it
    // as soon as HID drops so the system's own auto-reconnect loop can bring the pen back.
    private boolean hidConnected(){
        try{
            BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();
            if(a==null||!a.isEnabled())return false;
            return a.getProfileConnectionState(HID_HOST_PROFILE)==BluetoothProfile.STATE_CONNECTED;
        }catch(Throwable t){ logw("hid state: "+t); return false; }
    }
    private void syncHidState(){
        boolean hid=hidConnected();
        if(hid!=lastHidState){ logi("HID state -> "+(hid?"CONNECTED":"DISCONNECTED")); lastHidState=hid; }
        if(hid){
            if(gatt==null&&!connecting) scheduleConnect(300);
        }else{
            h.removeCallbacks(connectTask);
            if(gatt!=null||connecting){ logi("HID down: releasing GATT so system HID can reconnect"); closeGatt(); }
        }
    }
    private void scheduleConnect(long delay){
        h.removeCallbacks(connectTask);
        h.postDelayed(connectTask,delay);
    }
    private void connectIfAllowed(){
        if(!btAllowed())return;
        if(!hidConnected())return;
        if(gatt!=null||connecting)return;
        try{
            BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();
            if(a==null||!a.isEnabled())return;
            BluetoothDevice d=findPairedPen(a);
            if(d==null){ logw("paired Lenovo Tab Pen Pro not found"); scheduleConnect(5000); return; }
            logi("HID connected: attaching GATT for haptics");
            connecting=true;
            BluetoothGatt ng=d.connectGatt(this,false,cb,BluetoothDevice.TRANSPORT_LE);
            if(gatt==null)gatt=ng;
            h.postDelayed(connectTimeout,4000);
        }catch(Throwable t){ loge("connect",t); connecting=false; scheduleConnect(3000); }
    }
    private void closeGatt(){
        h.removeCallbacks(connectTimeout);
        connecting=false; gattConnected=false; configuring=false; hapticEnabled=false;
        configGen++;
        common=null; hapticCon=null; hapticImp=null; hapticSwitch=null;
        batteryLevel=null; batteryPower=null; batteryStatus=null;
        queue.clear();
        if(gatt!=null){ try{ gatt.disconnect(); }catch(Throwable t){} try{ gatt.close(); }catch(Throwable t){} gatt=null; }
    }

    private boolean isCurrent(BluetoothGatt g){
        if(g==gatt)return true;
        if(gatt==null&&connecting){ gatt=g; return true; }
        return false;
    }
    private final BluetoothGattCallback cb=new BluetoothGattCallback(){
        @Override public void onConnectionStateChange(BluetoothGatt g,int st,int ns){
            logi("connection "+st+"/"+ns);
            if(!isCurrent(g))return;
            if(ns==BluetoothProfile.STATE_CONNECTED){
                connecting=false; gattConnected=true;
                h.removeCallbacks(connectTimeout);
                g.discoverServices();
            }else{
                closeGatt();
                if(hidConnected()) scheduleConnect(1500);
            }
        }
        @Override public void onServicesDiscovered(BluetoothGatt g,int st){
            if(!isCurrent(g))return;
            if(st!=BluetoothGatt.GATT_SUCCESS){ logw("discoverServices status="+st); closeGatt(); if(hidConnected()) scheduleConnect(1500); return; }
            BluetoothGattService hs=g.getService(HAPTIC_SERVICE);
            if(hs!=null){hapticCon=hs.getCharacteristic(HAPTIC_CON);hapticImp=hs.getCharacteristic(HAPTIC_IMP);hapticSwitch=hs.getCharacteristic(HAPTIC_SWITCH);}
            BluetoothGattService bs=g.getService(BATTERY_SERVICE);
            if(bs!=null){
                batteryLevel=bs.getCharacteristic(BATTERY_LEVEL);
                batteryPower=bs.getCharacteristic(BATTERY_POWER_STATE);
                batteryStatus=bs.getCharacteristic(BATTERY_LEVEL_STATUS);
                logi("battery service: level="+(batteryLevel!=null)+" power="+(batteryPower!=null)+" status="+(batteryStatus!=null));
            }
            for(BluetoothGattService s:g.getServices()){
                StringBuilder sb=new StringBuilder();
                for(BluetoothGattCharacteristic c:s.getCharacteristics()) sb.append(c.getUuid().toString().substring(4,8)).append(' ');
                logi("svc "+s.getUuid().toString().substring(4,8)+": "+sb);
            }
            for(BluetoothGattService s:g.getServices()){
                for(BluetoothGattCharacteristic c:s.getCharacteristics()){
                    if(COMMON.equals(c.getUuid())){
                        common=c;
                        g.setCharacteristicNotification(c,true);
                        BluetoothGattDescriptor d=c.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"));
                        if(d!=null){ d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE); g.writeDescriptor(d); return; }
                        configure(); return;
                    }
                }
            }
            logw("common characteristic not found"); closeGatt(); if(hidConnected()) scheduleConnect(1500);
        }
        @Override public void onDescriptorWrite(BluetoothGatt g,BluetoothGattDescriptor d,int st){ if(g==gatt) configure(); }
        @Override public void onCharacteristicWrite(BluetoothGatt g,BluetoothGattCharacteristic c,int st){ if(g==gatt) writeNext(); }
        @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c){ Log.d(TAG,"notify "+hex(c.getValue())); }
        @Override public void onCharacteristicRead(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] value,int st){ if(g==gatt) handleBatteryRead(c,value,st); }
        @Override public void onCharacteristicRead(BluetoothGatt g,BluetoothGattCharacteristic c,int st){ if(Build.VERSION.SDK_INT<33&&g==gatt) handleBatteryRead(c,c.getValue(),st); }
    };
    private void onPenDetached(Intent i){
        boolean need=i.getBooleanExtra("refresh",false);
        long docked=i.getLongExtra("docked_ms",0);
        logi("pen detached from charger: refresh="+need+" docked_ms="+docked+" hid="+hidConnected());
        if(need&&hidConnected()){
            // Pen firmware sometimes stops HID input reports after sitting on the charger:
            // the BLE/HOGP link stays "connected" but the pen sends no input until re-docked.
            // A HID disconnect + reconnect makes the pen resume reporting (same as re-plugging).
            h.postDelayed(()->refreshHid("pen picked up after charging"),400);
        }
    }
    private void refreshHid(final String reason){
        if(!btAllowed())return;
        final BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();
        if(a==null||!a.isEnabled())return;
        final BluetoothDevice d=findPairedPen(a);
        if(d==null)return;
        logi("HID refresh: "+reason);
        closeGatt();
        try{
            boolean ok=a.getProfileProxy(this,new BluetoothProfile.ServiceListener(){
                @Override public void onServiceConnected(final int profile,final BluetoothProfile proxy){
                    logi("HID proxy connected: "+proxy.getClass().getName());
                    try{
                        final java.lang.reflect.Method disc=proxy.getClass().getMethod("disconnect",BluetoothDevice.class);
                        final java.lang.reflect.Method conn=proxy.getClass().getMethod("connect",BluetoothDevice.class);
                        Object r1=disc.invoke(proxy,d);
                        logi("HID disconnect -> "+r1);
                        h.postDelayed(()->{
                            try{ Object r2=conn.invoke(proxy,d); logi("HID connect -> "+r2); }
                            catch(Throwable t){ loge("HID connect call",t); }
                        },700);
                        h.postDelayed(()->{ try{ a.closeProfileProxy(profile,proxy); }catch(Throwable t){} },3000);
                    }catch(Throwable t){
                        Throwable c=t.getCause()!=null?t.getCause():t;
                        loge("HID proxy call: "+c.getClass().getName()+": "+c.getMessage(),null);
                        try{ a.closeProfileProxy(profile,proxy); }catch(Throwable t2){}
                    }
                }
                @Override public void onServiceDisconnected(int profile){ logw("HID proxy disconnected"); }
            },HID_HOST_PROFILE);
            logi("getProfileProxy(HID_HOST) -> "+ok);
        }catch(Throwable t){ loge("getProfileProxy",t); }
    }
    private void showPenAttachedPopup(){
        int lvl=penBattery>=0?penBattery:getSharedPreferences("pen",0).getInt("last_battery",-1);
        logi("pen attached to magnet charger: show battery popup level="+lvl);
        if(popup!=null)popup.show(lvl,true);
        readBattery(true);
    }
    private void readBattery(boolean force){
        if(gatt==null||!gattConnected||!hapticEnabled)return;
        long now=SystemClock.elapsedRealtime();
        if(!force&&now-batteryReadAt<3000)return;
        batteryReadAt=now;
        try{
            BluetoothGattCharacteristic c=batteryLevel!=null?batteryLevel:(batteryStatus!=null?batteryStatus:batteryPower);
            if(c!=null&&gatt.readCharacteristic(c))logi("battery read requested "+c.getUuid().toString().substring(4,8));
        }catch(Throwable t){ logw("readBattery: "+t); }
    }
    private void handleBatteryRead(BluetoothGattCharacteristic c,byte[] v,int st){
        String u=c.getUuid().toString().substring(4,8);
        logi("battery read "+u+" status="+st+" val="+hex(v));
        if(st!=BluetoothGatt.GATT_SUCCESS||v==null||v.length==0)return;
        try{
            if(BATTERY_LEVEL.equals(c.getUuid())){
                penBattery=v[0]&0xFF; logi("pen battery="+penBattery+"%");
                getSharedPreferences("pen",0).edit().putInt("last_battery",penBattery).apply();
                final int lv=penBattery;
                h.post(()->{ if(popup!=null&&popup.isShowing())popup.update(lv,true); });
                BluetoothGattCharacteristic next=batteryStatus!=null?batteryStatus:batteryPower;
                if(next!=null&&gatt!=null)gatt.readCharacteristic(next);
            }else if(BATTERY_LEVEL_STATUS.equals(c.getUuid())&&batteryPower!=null&&gatt!=null){
                gatt.readCharacteristic(batteryPower);
            }
        }catch(Throwable t){ logw("battery handle: "+t); }
    }
    private void configure(){
        if(gatt==null||common==null)return;
        configuring=true; hapticEnabled=false; queue.clear();
        final int gen=++configGen;
        queue.add(new byte[]{5,5});queue.add(new byte[]{5,2});queue.add(new byte[]{5,7,1});queue.add(new byte[]{8,5});queue.add(new byte[]{8,4,3,(byte)(enabled("squeeze",true)?1:0)});queue.add(new byte[]{8,5,(byte)getSharedPreferences("pen",0).getInt("force",4)});int mask=(enabled("double_tap",true)?1:0)|(enabled("swipe",true)?12:0)|(enabled("squeeze",true)?16:0)|(enabled("tail",true)?32:0);queue.add(new byte[]{8,6,(byte)mask});queue.add(new byte[]{3,1,1,1});queue.add("070008".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        writeNext();
        h.postDelayed(()->{
            if(gatt==null||!gattConnected||gen!=configGen||hapticSwitch==null)return;
            writeHaptic(hapticSwitch,new byte[]{1});
            hapticEnabled=true;
            flushPendingHaptic();
            h.postDelayed(()->readBattery(true),600);
        },1800);
    }
    private void writeNext(){
        if(gatt==null||!gattConnected)return;
        byte[] b=queue.poll();
        if(b==null){ configuring=false; return; }
        if(common==null)return;
        try{ common.setValue(b); if(!gatt.writeCharacteristic(common))h.postDelayed(this::writeNext,150); }catch(Throwable t){ loge("write",t); }
    }
    private boolean enabled(String k,boolean d){return getSharedPreferences("pen",0).getBoolean(k,d);}

    private void impact(int wave,int level,int repeat){
        if(!ready()){ queuePending(()->doImpact(wave,level,repeat)); return; }
        doImpact(wave,level,repeat);
    }
    private void doImpact(int wave,int level,int repeat){ writeHaptic(hapticImp,new byte[]{(byte)wave,(byte)level,(byte)repeat,0,0,0}); }
    private void continuous(int wave,int level,int friction,int mode){
        if(!ready()){ queuePending(()->doContinuous(wave,level,friction,mode)); return; }
        doContinuous(wave,level,friction,mode);
    }
    private void doContinuous(int wave,int level,int friction,int mode){
        level=Math.max(0,Math.min(5,getSharedPreferences("pen",0).getInt(mode==0?"eraser_strength":"writing_strength",level)));
        if(level==0){ writeHaptic(hapticCon,new byte[]{0,0,0,0}); return; }
        writeHaptic(hapticCon,new byte[]{(byte)wave,(byte)level,(byte)friction,(byte)mode});
    }
    private void stopHaptic(){
        if(!ready()){ queuePending(this::doStop); return; }
        doStop();
    }
    private void doStop(){ writeHaptic(hapticCon,new byte[]{0,0,0,0}); }
    private boolean ready(){ return gatt!=null&&gattConnected&&!configuring&&hapticEnabled&&hapticCon!=null; }
    private void queuePending(Runnable r){ pendingHaptic=r; pendingHapticAt=SystemClock.elapsedRealtime(); }
    private void flushPendingHaptic(){
        Runnable r=pendingHaptic; long at=pendingHapticAt;
        pendingHaptic=null; pendingHapticAt=0;
        if(r==null)return;
        if(SystemClock.elapsedRealtime()-at>3000){ logi("drop stale haptic command"); return; }
        if(gatt!=null&&gattConnected) r.run();
    }
    private void writeHaptic(BluetoothGattCharacteristic c,byte[] value){
        if(gatt==null||!gattConnected||c==null){ logw("haptic not ready"); return; }
        try{ c.setValue(value); boolean ok=gatt.writeCharacteristic(c); logi("haptic "+hex(value)+" write="+ok); }catch(Throwable t){ loge("haptic",t); }
    }

    private static String hex(byte[] d){if(d==null)return"";StringBuilder b=new StringBuilder();for(byte v:d)b.append(String.format("%02X",v&255));return b.toString();}
}
