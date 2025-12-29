package com.realtek.crossshare;

import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.hardware.display.DeviceProductInfo;
import android.hardware.display.DisplayManager;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Binder;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.TextUtils;
import android.text.format.Formatter;
import android.util.Base64;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.MimeTypeMap;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.Point;
import android.os.Message;
import android.view.Display;

import java.io.OutputStream;
import java.lang.reflect.InvocationTargetException;

import androidx.core.content.FileProvider;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import com.realtek.crossshare.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import libp2p_clipboard.Callback;
import libp2p_clipboard.Libp2p_clipboard;

public class FloatClipboardService extends Service {

    private static final String TAG = FloatClipboardService.class.getSimpleName();
    private static final String SETTINGS_DEBUG_FLOAT_WINDOW = "debug_float_window";
    private WindowManager windowManager;
    private WindowManager windowManager2;
    private View floatView;
    private View floatViewTypec;
    private View floatViewForAdjust;
    private ClipboardManager clipboardManager;
    private Notification notification;
    private WindowManager.LayoutParams params;
    private WindowManager.LayoutParams paramsForFloatviewTypec;
    private WindowManager.LayoutParams paramsForAdjust;
    private int testCount = 0;
    private float initialX, initialY;

    ImageView imageView;
    boolean boxischeck;
    long countSize;
    long countSizebuf;
    double countbuf;
    ProgressBar progressBar;
    String filename;
    byte[] bitmapData;
    AlertDialog dialog;
    boolean mIsDebugfloatWindow = false;
    long filesize;
    String getnetname;
    int getindex;
    boolean mfloatViewTypecColor = true;
    int mAdjustViewX, mAdjustViewY;
    long port;
    private static boolean isMainInit =true;
    private static boolean isInitWithWifi = false;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;

    private final IBinder binder = new LocalBinder();

    private final Set<String> filePathSet = new HashSet<>();
    private final List<String> filePathList = new ArrayList<>();
    private final Set<String> uniqueFilePathSet = new LinkedHashSet<>();
    private final List<String> folderList = new ArrayList<>();
    private double percentage =0;
    private int diasStatus =0;
    private FileTransferAdapter adapter;
    private boolean isActivityActive = false;
    private final Map<Long, FileTransferItem> fileTransferMap = new LinkedHashMap<>();
    private int displayWidth;
    private int displayHeight;
    private int displayFramerate;
    private int displayType; // 0:Miracast, 1:USBC
    private String displayName;
    private String productName="";
    private final Map<Long, Set<String>> uniqueFilePathMap = new HashMap<>();
    private String lastDisplayName = "";
    private int lastDisplayType = -1;
    private Set<String> pendingBrowseInstances = new HashSet<>();
    private Handler browseHandler = new Handler(Looper.getMainLooper());
    private Runnable browseRunnable = null;
    private boolean hasJumpedForEmptyFavorite = false;
    private boolean  hasWaited5s = false;
    private PreferencesManager prefs;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    public class LocalBinder extends Binder {
        FloatClipboardService getService() {
            return FloatClipboardService.this;
        }
    }

    public interface DataCallback {
        void onDataReceived(String name, double data,String ip,String id ,long timestamp);

        void onMsgReceived(String name, String msg,long timestamp);

        void onBitmapReceived(Bitmap bitmap, String path);
        void onCallbackMethodFileDone(String path);
        void sendFileListinfo(String ip,String id,String devicename, String currentFileName, long sentFileCnt, long totalFileCnt, long currentFileSize, long totalSize, long sentSize,long percentage,List<String> filePathList,long timestamp);
        void sendFileDone(String filesInfo, String platform, String deviceName, long timestamp);
        void sendFileitem(FileTransferItem item);
        void disPlayinfoCallback(boolean bool);
        void onSetMonitorName(String monitorName);
        void onSetUpdateDiasStatus(long status);
        void onGetLanserverInfo(String monitorName, String instance, String ipAddr, String version, long timestamp);
        void onUpdateClientVersion(String clienVersion);
        void onFileListDragNotify();
        void onUpdateClientList(String clientListJson);
    }

    private DataCallback callback;

    public void setCallback(DataCallback callback) {
        this.callback = callback;
    }

    public void sendData(String name, double data,String ip,String id ,long timestamp) {
        if (callback != null) {
            callback.onDataReceived(name, data,ip,id,timestamp);
        }
    }

    public void sendErrMsg(String name, String msg,long timestamp) {
        if (callback != null) {
            callback.onMsgReceived(name, msg,timestamp);
        }
    }

    public void onBitmapReceived(Bitmap bitmap, String path) {
        if (callback != null) {
            callback.onBitmapReceived(bitmap, path);
        }
    }

    public void onCallbackMethodFileDone(String path) {
        if (callback != null) {
            callback.onCallbackMethodFileDone(path);
        }
    }

    public void sendFileListinfo(String ip,String id,String devicename, String currentFileName, long sentFileCnt, long totalFileCnt, long currentFileSize, long totalSize, long sentSize,long percentage,List<String> filePathList,long timestamp) {
        if (callback != null) {
            callback.sendFileListinfo(ip, id, devicename, currentFileName, sentFileCnt, totalFileCnt, currentFileSize, totalSize, sentSize, percentage, filePathList, timestamp);
        }
    }

    public void sendFileDone(String filesInfo, String platform, String deviceName, long timestamp) {
        if (callback != null) {
            callback.sendFileDone(filesInfo, platform, deviceName, timestamp);
        }
    }

    public void sendFileitem(FileTransferItem item) {
        if (callback != null) {
            callback.sendFileitem(item);
        }
    }

    public void disPlayinfoCallback(boolean bool) {
        if (callback != null) {
            callback.disPlayinfoCallback(bool);
        }
    }

    public void onSetMonitorName(String monitorName) {
        if (callback != null) {
            callback.onSetMonitorName(monitorName);
        }
    }
    public void onSetUpdateDiasStatus(long status) {
        if (callback != null) {
            callback.onSetUpdateDiasStatus(status);
        }
    }

    public void onGetLanserverInfo(String monitorName, String instance, String ipAddr, String version, long timestamp) {
        if (callback != null) {
            callback.onGetLanserverInfo(monitorName,instance,ipAddr,version,timestamp);
        }
    }

    public void onUpdateClientVersion(String clienVersion) {
        if (callback != null) {
            callback.onUpdateClientVersion(clienVersion);
        }
    }
    
    public void onFileListDragNotify() {
        if (callback != null) {
            callback.onFileListDragNotify();
        }
    }

    public void onUpdateClientList(String clientListJson) {
        if (callback != null) {
            callback.onUpdateClientList(clientListJson);
        }
    }

    public void registerNetwork() {
        connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(Network network) {
                NetworkCapabilities capabilities = connectivityManager.getNetworkCapabilities(network);
                if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    if (!isInitWithWifi) {
                        isInitWithWifi = true;
                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    getNetInfoFromLocalIp();
                                    LogUtils.i(TAG, "onAvailable, isInitWithWifi getnetname=" + getnetname + "/ getindex=" + getindex);
                                    Libp2p_clipboard.sendNetInterfaces(getnetname, getindex);
                                } catch (SocketException e) {
                                    throw new RuntimeException(e);
                                }
                                isMainInit = true;
                                Libp2p_clipboard.sendAddrsFromPlatform(getIpAddres());
                                String wifiAddr = getWifiIpAddress(MyApplication.getContext());
                                LogUtils.i(TAG, "onAvailable, isInitWithWifi mainInit with wifiAddr: "+ wifiAddr);
                                Libp2p_clipboard.mainInit(getGolangCallBack(), getDeviceName(), wifiAddr, "aaa", wifiAddr, port);
                                //do not write code here because mainInit will block
                            }
                        }).start();
                    } else {
                        LogUtils.d(TAG, "onAvailable, wifi is connect; GoLog isMainInit=" + isMainInit);
                        if (!isMainInit) {
                            new Thread(new Runnable() {
                                @Override
                                public void run() {
                                    try {
                                        getNetInfoFromLocalIp();
                                        LogUtils.i(TAG, "GoLog registerNetwork getnetname=" + getnetname + "/ getindex=" + getindex);
                                        Libp2p_clipboard.sendNetInterfaces(getnetname, getindex);
                                    } catch (SocketException e) {
                                        throw new RuntimeException(e);
                                    }
                                }
                            }).start();
                        }
                        Libp2p_clipboard.setHostListenAddr(getWifiIpAddress(MyApplication.getContext()), port);
                    }
                } else if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                    LogUtils.d(TAG, "onAvailable, Network is available: Mobile");
                } else {
                    LogUtils.d(TAG, "onAvailable, Network is available: Other");
                }
            }

            @Override
            public void onLost(Network network) {
                LogUtils.e(TAG, "GoLog wifi is disConnected");
                isMainInit=false;
                prefs.remove("LANSERVER_MONITOR_NAME");
                prefs.remove("LANSERVER_MONITOR_INSTANCE");
                prefs.remove("LANSERVER_MONITOR_IPADDE");
                MyApplication.clearServerList();
            }

        };

        LogUtils.d(TAG, "registerNetworkCallback threadid: "+ getCurrentThreadId());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            connectivityManager.registerDefaultNetworkCallback(networkCallback);
        } else {
            NetworkRequest request = new NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .build();
            connectivityManager.registerNetworkCallback(request, networkCallback);
        }
    }

    public long getCurrentThreadId() {
        return Thread.currentThread().getId();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        clipboardManager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        initService();

        //lsz add test
        //setClibMessageLoop();

        // testClipboardUtils();

        port = findFreePort();
        LogUtils.d(TAG, "get wifiip==" + getWifiIpAddress(MyApplication.getContext()));
        LogUtils.d(TAG, "get GoLog findFreePort===" + port);

        File file = getExternalFilesDir(null);
        if (file != null) {
            LogUtils.i(TAG, "setupRootPath: " + file.getAbsolutePath());
            Libp2p_clipboard.setupRootPath(file.getAbsolutePath());
        }

        connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        Network activeNetwork = connectivityManager.getActiveNetwork();
        if (activeNetwork != null) {
            NetworkCapabilities capabilities = connectivityManager.getNetworkCapabilities(activeNetwork);
            if (capabilities != null) {
                if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    LogUtils.i(TAG, "Connected via Wi-Fi.");
                    isInitWithWifi = true;
                    LogUtils.d(TAG, "onCreate isInitWithWifi true, threadid: "+ getCurrentThreadId());
                    new Thread(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                getNetInfoFromLocalIp();
                                LogUtils.i(TAG, "onCreate getnetname=" + getnetname + "/ getindex=" + getindex);
                                Libp2p_clipboard.sendNetInterfaces(getnetname, getindex);
                            } catch (SocketException e) {
                                throw new RuntimeException(e);
                            }
                            isMainInit = true;
                            Libp2p_clipboard.sendAddrsFromPlatform(getIpAddres());
                            
                            String wifiAddr = getWifiIpAddress(MyApplication.getContext());
                            LogUtils.i(TAG, "onCreate mainInit with wifiAddr: "+ wifiAddr);
                            Libp2p_clipboard.mainInit(getGolangCallBack(), getDeviceName(), wifiAddr, "aaa", wifiAddr, port);
                            //do not write code here because mainInit will block
                        }
                    }).start();
                } else if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                    LogUtils.i(TAG, "onCreate Connected via mobile data.");
                } else {
                    LogUtils.i(TAG, "onCreate, Connected via an unknown network type.");
                }
            } else {
                LogUtils.i(TAG, "onCreate, Network capabilities are null. Network connection is likely lost.");
            }
        }else{
            LogUtils.i(TAG, "onCreate, No active network detected.");
            Toast.makeText(this, "No active network detected.", Toast.LENGTH_LONG).show();
        }

        registerNetwork();

        IntentFilter intentFilter = new IntentFilter("com.corssshare.qrparam");
        LocalBroadcastManager.getInstance(this).registerReceiver(receivera, intentFilter);

        new Handler().postDelayed(new Runnable() {
            @Override
            public void run() {
                registerDisplayManager();
            }
        }, 1000);
        prefs = PreferencesManager.getInstance(this);
    }


    public void testClipboardUtils() {

        ClipboardUtils.setContext(getApplication());
        ClipboardUtils clipboardUtils = ClipboardUtils.getInstance();
        //Log.d("lsz","GoLog clipboardUtils.hasClip()=s=="+clipboardUtils.hasClip());
        if (clipboardUtils.hasClip()) {
            getClipFromClipboard();
        } else {
            Toast.makeText(this, "lsz get Clipboard is empty", Toast.LENGTH_SHORT).show();
        }

    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        LogUtils.d(TAG, "onConfigurationChanged() newConfig: " + newConfig);
        super.onConfigurationChanged(newConfig);
        mCheckBoundshandler.sendEmptyMessageDelayed(0, 500);
    }

    private int getStatusBarHeight() {
        int height = 0;
        Resources resources = getResources();
        int resourceId = resources.getIdentifier("status_bar_height", "dimen", "android");
        if (resourceId > 0) {
            height = resources.getDimensionPixelSize(resourceId);
        }
        return height;
    }

    //String a = copyFileToPublicDir("aa");
    private void initService() {
        if (Settings.Global.getInt(MyApplication.getContext().getContentResolver(), SETTINGS_DEBUG_FLOAT_WINDOW, 0) == 1) {
            mIsDebugfloatWindow = true;
        }
        LogUtils.d(TAG, "mIsDebugfloatWindow:" + mIsDebugfloatWindow);

        // 创建悬浮窗视图
        windowManager = (WindowManager) getApplicationContext().getSystemService(WINDOW_SERVICE);
        if (mIsDebugfloatWindow) {
            LayoutInflater inflater = (LayoutInflater) getSystemService(LAYOUT_INFLATER_SERVICE);
            floatView = inflater.inflate(R.layout.float_window, null);
        } else {
            floatView = new View(this);
            floatView.setBackgroundColor(Color.TRANSPARENT);
        }

        int statusBarHeight = getStatusBarHeight();
        LogUtils.d(TAG, "statusBarHeight: " + statusBarHeight + "px");

        floatView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                LogUtils.i(TAG, "lsz floatView onClick, copy");
                onFloatviewClicked();
            }
        });

        if (mIsDebugfloatWindow) {
            params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.START;
            params.x = 0;
            params.y = 100;
            windowManager.addView(floatView, params);
        } else {
            params = new WindowManager.LayoutParams();
            params.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
            params.flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                    | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            params.format = PixelFormat.TRANSLUCENT;

            params.gravity = Gravity.CENTER;
            params.x = 0;
            params.y = 0;
            params.height = 6;
            params.width = 6;
            windowManager.addView(floatView, params);
        }

        floatViewForAdjust = new View(this);
        floatViewForAdjust.setBackgroundColor(Color.TRANSPARENT);
        paramsForAdjust = new WindowManager.LayoutParams();
        paramsForAdjust.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        paramsForAdjust.flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        paramsForAdjust.format = PixelFormat.TRANSLUCENT;
        paramsForAdjust.gravity = Gravity.CENTER;
        paramsForAdjust.x = 0;
        paramsForAdjust.y = 0;
        paramsForAdjust.height = 4;
        paramsForAdjust.width = 4;
        windowManager.addView(floatViewForAdjust, paramsForAdjust);
        mCheckBoundshandler.sendEmptyMessageDelayed(0, 500);

        //floatviewtypec
        floatViewTypec = new View(this);
        floatViewTypec.setBackgroundColor(Color.TRANSPARENT);
        floatViewTypec.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                LogUtils.i(TAG, "lsz floatViewTypec onClick 4*4, copy");
                onFloatviewClicked();
            }
        });

        Display display = windowManager.getDefaultDisplay();
        DisplayMetrics displayMetrics = new DisplayMetrics();
        display.getMetrics(displayMetrics);

        paramsForFloatviewTypec = new WindowManager.LayoutParams();
        paramsForFloatviewTypec.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        paramsForFloatviewTypec.flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        paramsForFloatviewTypec.format = PixelFormat.TRANSLUCENT;
        paramsForFloatviewTypec.gravity = Gravity.TOP | Gravity.LEFT;
        Point realSize = getDefaultDisplay();
        paramsForFloatviewTypec.x = 0;
        paramsForFloatviewTypec.y = 0;
        LogUtils.d(TAG, "paramsForFloatviewTypec x: "+ paramsForFloatviewTypec.x+ ", paramsForFloatviewTypec.y:"+paramsForFloatviewTypec.y);
        paramsForFloatviewTypec.width = 4;
        int screenHeight = displayMetrics.heightPixels;
        LogUtils.d(TAG, "typec floatview, set screenHeight:"+screenHeight);
        paramsForFloatviewTypec.height = screenHeight;
        windowManager.addView(floatViewTypec, paramsForFloatviewTypec);

        if (mIsDebugfloatWindow) {
            floatView.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    switch (event.getAction()) {
                        case MotionEvent.ACTION_DOWN:
                            initialX = event.getRawX() - params.x;
                            initialY = event.getRawY() - params.y;
                            break;
                        case MotionEvent.ACTION_MOVE:
                            // Update position of float window
                            params.x = (int) (event.getRawX() - initialX);
                            params.y = (int) (event.getRawY() - initialY);
                            windowManager.updateViewLayout(v, params);
                            break;
                        case MotionEvent.ACTION_UP:
                            break;
                    }
                    return false;
                }
            });

        }
        // 创建通知
        createNotification();

        // 监听剪贴板变化


    }

    private void onFloatviewClicked() {
        //floatView.requestFocus();
        //floatView.setFocusable(true);
        updateFocus(true);
        //点击悬浮窗之后，先设置交点获取剪切版内容，之后失去焦点
        // After clicking float window, set focus to get clipboard data and then lost focus
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                getClipboard();
            }
        }, 100);

        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                updateFocus(false);
            }
        }, 600);
    }

    private String getIpAddres() {
        ConnectivityManager connectivityManager = (ConnectivityManager) getApplicationContext().getSystemService(Service.CONNECTIVITY_SERVICE);
        LinkProperties linkProperties = connectivityManager.getLinkProperties(connectivityManager.getActiveNetwork());
        if(linkProperties != null) {
            List<LinkAddress> addressList = linkProperties.getLinkAddresses();
            StringBuffer sbf = new StringBuffer();
            for (LinkAddress linkAddress : addressList) {
                sbf.append(linkAddress.toString()).append("#");
            }
            LogUtils.d(TAG, "getIpAddres: " + sbf.toString());
            return sbf.toString();
        }else{
            return null;
        }
    }

    private void updateFocus(boolean focusable) {
        if (focusable) {
            params.flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
            windowManager.updateViewLayout(floatView, params);
        } else {
            params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
            windowManager.updateViewLayout(floatView, params);
        }
    }

    private void createNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CharSequence name = "Float Clipboard Service";
            String channelId = "float_clipboard_channel_id";
            NotificationChannel channel = new NotificationChannel(channelId, name, NotificationManager.IMPORTANCE_LOW);
            NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            notificationManager.createNotificationChannel(channel);
        }

        Intent intent = new Intent(this, FloatClipboardService.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_MUTABLE);
        notification = new Notification.Builder(this, "float_clipboard_channel_id")
                .setContentTitle("剪贴板悬浮窗服务")
                .setContentText("点击打开应用")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentIntent(pendingIntent)
                .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } else {
            startForeground(1, notification);
        }
    }




    private void sendToPC(String text) {

        new Handler().postDelayed(new Runnable() {
            @Override
            public void run() {
                LogUtils.i(TAG, "(Deprecated)sendToPC by sendMessage, text:" + text);
            }
        }, 100);



    }

    private void sendToPCIMG(byte[] value) {

        new Handler().postDelayed(new Runnable() {
            @Override
            public void run() {
                String base64String = Base64.encodeToString(value, Base64.DEFAULT);
                String clearbase64String = removeInvalidCharacters(base64String);
                LogUtils.i(TAG, "(Deprecated) sendToPCIMG by sendImage");
            }
        }, 100);

    }

    private void setClibMessageLoop() {
        new Handler().postDelayed(new Runnable() {
            @Override
            public void run() {
                //setClibMessage();

                //  getClibMessage();

                //setClibMessageLoop();
                //testClipboardUtils();

            }
        }, 3000);
    }

    private void setClibMessage() {
        ClipData clipData = ClipData.newPlainText(null, "text after editings" + testCount);
        clipboardManager.setPrimaryClip(clipData);
        testCount++;
    }

    @Override
    public IBinder onBind(Intent intent) {
        LogUtils.d(TAG, "lsz onBindonBindonBindonBind");
        return binder;
    }

    @Override
    public void onDestroy() {
        if (floatView != null) windowManager.removeView(floatView);
        if (notification != null) stopForeground(true);
        LogUtils.d(TAG, "lsz onDestroy");

        super.onDestroy();
    }

    private final static int P2P_EVENT_SERVER_CONNEDTED = 0;
    private final static int P2P_EVENT_SERVER_CONNECT_FAIL = 1;
    private final static int P2P_EVENT_CLIENT_CONNEDTED = 2;
    private final static int P2P_EVENT_CLIENT_CONNECT_FAIL = 3;

    private Callback getGolangCallBack() {
        return new Callback() {
            @Override
            public void callbackNotifyErrEvent(String id, long errCode, String arg1, String timestamp, String arg3, String arg4) {
                LogUtils.i(TAG, "callbackNotifyErrEvent errCode="+errCode + ", arg1="+arg1 + ", timestamp="+timestamp+ ", arg3="+arg3+ ", arg4="+arg4);
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        uniqueFilePathMap.remove(Long.parseLong(timestamp));
                        sendErrMsg(id, String.valueOf(errCode),Long.parseLong(timestamp));
                    }
                }, 100);
            }

            @Override
            public void callbackPasteXClipData(String text, String image, String html) {
                LogUtils.i(TAG, "callbackPasteXClipData: text=" + text.getBytes().length + ", image length="+image.getBytes().length + ", html.getBytes().length="+html.getBytes().length );
                Pattern pattern = Pattern.compile("data:image/(\\w+);base64,([a-zA-Z0-9+/=\\r\\n]+)", Pattern.CASE_INSENSITIVE);
                Matcher matcher = pattern.matcher(html);
                boolean hasBase64Image = matcher.find();
                boolean isOversize = html.getBytes().length > 921600; // 900KB
                String finalHtml;
                if (hasBase64Image && isOversize) {
                    finalHtml = compressBase64ImagesInHtml(html, 50);
                } else {
                    finalHtml = html;
                }
                LogUtils.i(TAG, "callbackPasteXClipData: finalHtml=" + finalHtml.getBytes().length);
                if(!TextUtils.isEmpty(text)){
                    if(!TextUtils.isEmpty(html)) {
                        ClipboardPayloadApplier.apply(MyApplication.getContext(), text,finalHtml);
                    }else {
                        ClipData clipData = ClipData.newPlainText(null, text);
                        LogUtils.i(TAG, "setPrimaryClip=" + text);
                        clipboardManager.setPrimaryClip(clipData);
                    }
                }else if(!TextUtils.isEmpty(image)){
                    byte[] jpgBa = Base64.decode(image, Base64.DEFAULT);
                    setJpgToClipboard(MyApplication.getContext(), jpgBa);
                }
            }

            @Override
            public void callbackFileListDragFolderNotify(String ip, String id, String folderName, long timestamp) {
                    new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            File appExternalDir = MyApplication.getContext().getExternalFilesDir(null);
                            //filesPath is "/storage/emulated/0/Android/data/com.realtek.crossshare/files"
                            String filesPath = appExternalDir.getAbsolutePath();
                            String path = folderName.substring(filesPath.length() + 1);
                            LogUtils.i(TAG, "callbackFileListDragFolderNotify path:" + path);
                            File srcFile = new File(path);
                            File saveDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                            File destFile = new File(saveDir, srcFile.getPath());
                            LogUtils.i(TAG,"callbackFileListDragFolderNotify destFile.getPath==="+destFile.getPath());
                            if(!destFile.exists()){
                                destFile.mkdir();
                            }

                        } catch (Exception e) {
                            // Handle exception
                        }
                    }
                }, 100);
            }

            @Override
            public void callbackFileListDragNotify(String ip, String id, String platform, long fileCnt, long totalSize, long timestamp, String firstFileName, long firstFileSize) {

                //String ip, String id, String platform, long fileCnt, long totalSize, long timestamp, String firstFileName, long firstFileSize
                LogUtils.i(TAG,"GoLog callbackFileListDragNotify firstFileName="+firstFileName);
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        filePathList.clear();
                        uniqueFilePathSet.clear();
                        File file = new File(firstFileName);

                        String fileName = file.getName();
                        LogUtils.i(TAG, "callbackFileListDragNotify timestamp=" + timestamp + ", fileName=" + fileName + ", fileSize=" + firstFileSize);
                        FileTransferItem item = new FileTransferItem(fileName, firstFileSize, timestamp,null);
                        item.setStatus(FileTransferItem.Status.IN_PROGRESS);
                        item.setFileName(fileName);
                       
                        fileTransferMap.put(timestamp, item);
                        refreshAdapter();

                        if (TestActivity.isForeground) {
                            LogUtils.i(TAG,"callbackFileListDragNotify, activity is foreground, onFileListDragNotify");
                            onFileListDragNotify();
                        } else {
                            LogUtils.i(TAG, "callbackFileListDragNotify, start TestActivity");
                            Intent intent = new Intent(MyApplication.getContext(), TestActivity.class);
                            intent.putExtra("booleanKey", true);
                            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(intent);
                        }
                    }
                }, 1);
            }

            @Override
            public void callbackFilesTransferDone(String filesInfo, String platform, String deviceName, long timestamp) {
                LogUtils.i(TAG,"callbackFilesTransferDone filesInfo="+filesInfo + " platform="+platform + " deviceName="+deviceName + " timestamp="+timestamp);
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        uniqueFilePathMap.remove(timestamp);
                        sendFileDone(filesInfo, platform, deviceName, timestamp);
                    }
                }, 100);
            }

            @Override
            public String callbackGetAuthData(long clientIndex) {
                LogUtils.i(TAG,"callbackGetAuthData clientIndex="+clientIndex +  " sendAuthDataInfo="+sendAuthDataInfo());
                MyApplication.setClientIndex((int)clientIndex);
                return sendAuthDataInfo();
            }

            @Override
            public void callbackUpdateMultipleProgressBar(String ip, String id, String devicename,String currentFileName, long sentFileCnt, long totalFileCnt, long currentFileSize, long totalSize, long sentSize, long timestamp) {
            //String ip, String id, String devicename,String currentFileName, long sentFileCnt, long totalFileCnt, long currentFileSize, long totalSize, long sentSize, long timestamp

                double percentage = (totalSize == 0) ? 100 : ((double) sentSize / (double) totalSize) * 100;
                FileTransferItem item = fileTransferMap.get(timestamp);
                if (item != null) {
                    item.setCurrentProgress((int) percentage);
                }

                addFilePath(timestamp,currentFileName);
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            FileTransferItem item = fileTransferMap.get(timestamp);
                            if (item != null) {
                                item.setCurrentProgress((int)percentage);
                                sendFileitem(item);
                             }
                            sendFileListinfo(ip,id,devicename, currentFileName,sentFileCnt,totalFileCnt,currentFileSize,totalSize,sentSize,(long)percentage,getUniqueFilePaths(timestamp),timestamp);
                        } catch (Exception e) {
                            // Handle exception
                        }
                    }
                }, 100);

            }

            @Override
            public void callbackMethodFileConfirm(String ipAddr ,String s, String name, long l) {
                LogUtils.i(TAG, "lszz GoLog callbackMethodFileConfirm: amsg:String= " + s);
                LogUtils.i(TAG, "lszz GoLog callbackMethodFileConfirm: amsg:long= " + l);
                LogUtils.i(TAG, "lszz MyApplication.isDialogShown()=" + MyApplication.isDialogShown());

                countSize = l;
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (!MyApplication.isDialogShown()) {
                            define_cancel_service(MyApplication.getContext(), ipAddr, s, name, l);
                        }
                    }
                }, 100);


            }

            @Override
            public void logMessageCallback(String msg) {
                LogUtils.i(TAG, "logMessageCallback: msg: " + msg);
            }

            @Override
            public void callbackNotifyBrowseResult(String monitorName, String instance, String ipAddr, String version, long timestamp) {
                LogUtils.i(TAG, "callbackNotifyBrowseResult monitorNam="+monitorName + ", instance="+instance +", ipAddr="+ipAddr + ", version="+version+ ", timestamp="+timestamp);
                onGetLanserverInfo(monitorName, instance,ipAddr,version,timestamp);
                String favoriteInstance = prefs.getString("LANSERVER_MONITOR_INSTANCE", "");

                LogUtils.i(TAG, "callbackNotifyBrowseResult favoriteInstance=" + favoriteInstance + ",hasWaited5s="+hasWaited5s);
                if (!TextUtils.isEmpty(favoriteInstance) && favoriteInstance.equals(instance) && !hasWaited5s) {
                    new Thread(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                Thread.sleep(500);
                            } catch (InterruptedException e) {
                                e.printStackTrace();
                            }
                            LogUtils.i(TAG, "callbackNotifyBrowseResult workerConnectLanServer instance="+instance );
                            Libp2p_clipboard.workerConnectLanServer(instance);
                        }
                    }).start();
                }

                LogUtils.i(TAG, "callbackNotifyBrowseResult TestActivity.isForeground="+TestActivity.isForeground );
                if(!TestActivity.isForeground) {
                    LogUtils.i(TAG, "callbackNotifyBrowseResult favoriteInstance=" + favoriteInstance +
                            ", hasJumpedForEmptyFavorite="+hasJumpedForEmptyFavorite +", diasStatus=" +
                            diasStatus + ",hasWaited5s="+hasWaited5s);
                    if (TextUtils.isEmpty(favoriteInstance) && !hasJumpedForEmptyFavorite && diasStatus == 2 && !hasWaited5s) {
                        hasJumpedForEmptyFavorite = true;
                        Intent intent = new Intent(MyApplication.getContext(), TestActivity.class);
                        intent.putExtra("showShareFragment", true);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        LogUtils.i(TAG, "favoriteInstance is null and find new instance, startActivity");
                        MyApplication.getContext().startActivity(intent);
                    }
                }
                pendingBrowseInstances.add(instance);
            }

            @Override
            public void callbackRequestUpdateClientVersion(String clienVersion) {
                LogUtils.i(TAG, "callbackRequestUpdateClientVersion clienVersion=" + clienVersion);
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                       prefs.putString("LATEST_VERSION", clienVersion);
                       prefs.putBoolean("NEED_UPGRADE", true);
                       onUpdateClientVersion(clienVersion);
                    }
                }, 100);
            }

            @Override
            public void callbackUpdateClientStatus(String clientListJson) {
                LogUtils.i(TAG, "callbackUpdateClientStatus: clientListJsons: " + clientListJson);
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        onUpdateClientList(clientListJson);
                    }
                }, 100);
            }

            @Override
            public void callbackUpdateMonitorName(String monitorName) {
                LogUtils.i(TAG, "callbackUpdateMonitorName monitorName=" + monitorName);
                onSetMonitorName(monitorName);
                MyApplication.setMonitorName(monitorName);
            }

            @Override
            public void callbackUpdateDiasStatus(long status) {
                LogUtils.i(TAG, "callbackUpdateDiasStatus: status: " + status);

                diasStatus = (int)status;
                onSetUpdateDiasStatus(status);
                
                prefs.putInt("diasstatus", diasStatus);
                hasJumpedForEmptyFavorite = false;
                hasWaited5s = false;
                if (browseRunnable != null) {
                    browseHandler.removeCallbacks(browseRunnable);
                    browseRunnable = null;
                }
                pendingBrowseInstances.clear();
                String favoriteInstance = prefs.getString("LANSERVER_MONITOR_INSTANCE", "");
                LogUtils.i(TAG, "callbackUpdateDiasStatus favoriteInstance=" + favoriteInstance);
                if (status == 2) {
                    if (TextUtils.isEmpty(favoriteInstance)) {
                        browseRunnable = new Runnable() {
                            @Override
                            public void run() {
                                LogUtils.i(TAG, "favoriteInstance is null, start 5s set hasWaited5s true");
                                hasWaited5s = true;
                            }
                        };
                        browseHandler.postDelayed(browseRunnable, 5000);
                    } else {
                        browseRunnable = new Runnable() {
                            @Override
                            public void run() {
                                LogUtils.i(TAG, "favoriteInstance 5s"+pendingBrowseInstances);
                                hasWaited5s = true;
                                boolean jump = false;
                                if (!pendingBrowseInstances.contains(favoriteInstance) && !pendingBrowseInstances.isEmpty()) {
                                    jump = true;
                                }else{
                                    LogUtils.i(TAG, "favoriteInstance pendingBrowseInstances contains instance || pendingBrowseInstances is null, pendingBrowseInstances="+pendingBrowseInstances);
                                }
                                if (jump) {
                                    LogUtils.i(TAG, " favoriteInstance startActivity");
                                    Intent intent = new Intent(MyApplication.getContext(), TestActivity.class);
                                    intent.putExtra("showShareFragment", true);
                                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                    MyApplication.getContext().startActivity(intent);
                                }else {
                                    LogUtils.i(TAG, "favoriteInstance not startActivity");
                                }
                                pendingBrowseInstances.clear();
                            }
                        };
                        browseHandler.postDelayed(browseRunnable, 5000);
                    }
                } else if (status == 4) {
                    if(!TestActivity.isForeground) {
                        Intent intent = new Intent(MyApplication.getContext(), TestActivity.class);
                        intent.putExtra("showConnectingDialog", true);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        MyApplication.getContext().startActivity(intent);
                    }
                }else {
                    // status !=2
                    hasJumpedForEmptyFavorite = false;
                    hasWaited5s = false;
                    pendingBrowseInstances.clear();
                }

            }
        };
    }




    public static String removeInvalidCharacters(String base64String) {
        String regex = "[^A-Za-z0-9+/=]";
        String cleanString = base64String.replaceAll(regex, "");
        return cleanString;
    }


    private void getClipFromClipboard() {
        AtomicReference<ClipData> clipDataRef = new AtomicReference<>(null);
        ClipboardUtils clipboardUtils = ClipboardUtils.getInstance();
        clipboardUtils.getPrimaryClip(clipDataRef);
        //Log.e("clip", "lsz len===hasClip GoLog=clipboardUtils.hasClip()=" + clipboardUtils.hasClip());
        for (int i = 0; i < clipboardUtils.getItemCount(clipDataRef); i++) {
            LogUtils.e("clip", "GoLog lsz len=getItemType 0：TETX 1：IMG=" + clipboardUtils.getItemType(clipDataRef, i));
            if (clipboardUtils.getItemType(clipDataRef, i) == clipboardUtils.CLIPBOARD_DATA_TYPE_TEXT) {
                String text = clipboardUtils.getTextItem(clipDataRef, i);
                if (mIsDebugfloatWindow) {
                    TextView textView = floatView.findViewById(R.id.text_id);
                    textView.setText("get=" + text);
                }
                sendToPC(text);
                //Log.e("clip", "lsz len===hasClip text GoLog=" + text);
            } else if (clipboardUtils.getItemType(clipDataRef, i) == clipboardUtils.CLIPBOARD_DATA_TYPE_IMAGE) {
                Bitmap bitmap1 = clipboardUtils.getImageItem(clipDataRef, i);
                //Log.e("clip", "lsz GoLog len===hasClip bitmap1==" + bitmap1);
                if (bitmap1 != null) {
                    if (mIsDebugfloatWindow) {
                        imageView = floatView.findViewById(R.id.imageView);
                        imageView.setImageBitmap(bitmap1);
                    }

                    byte[] imageData = bitmapToByteArray(bitmap1);

                    sendToPCIMG(imageData);


                } else {
                    Toast.makeText(this, " Clipboard img is empty", Toast.LENGTH_SHORT).show();
                }


            } else {
                LogUtils.e("clip", "not support format");
                Toast.makeText(this, "lsz111 Clipboard is empty", Toast.LENGTH_SHORT).show();
            }
        }


    }


    private void setClipToClipboard(String string, String msg) {
        ClipboardUtils clipboardUtils = ClipboardUtils.getInstance();
        //clipboardUtils.clearClip();
        AtomicReference<ClipData> clipDataRef = ClipboardUtils.createClipdataRef();
        if (!string.equals("") || string != null) {
            clipboardUtils.addTextItem(clipDataRef, "test text12");
        }

        if (!msg.equals("") || msg != null) {

            byte[] decodedBytes = Base64.decode(msg, Base64.DEFAULT);
            Bitmap bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);

            clipboardUtils.addImageItem(clipDataRef, bitmap);
        }

        clipboardUtils.setPrimaryClip(clipDataRef);

    }


    public static byte[] bitmapToByteArray(Bitmap bitmap) {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, outputStream);
        //Log.d("lsz", "outputStream. imag toByteArray()=" + outputStream.toByteArray().toString());
        return outputStream.toByteArray();

    }

    public void getClipboard() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        LogUtils.i(TAG, "hasPrimaryClip: " + (clipboard != null && clipboard.hasPrimaryClip()));
        if (clipboard == null || !clipboard.hasPrimaryClip()) {
            LogUtils.i(TAG, "clipboard is null or empty");
            return;
        }
        ClipData clip = clipboard.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            LogUtils.i(TAG, "no clipData");
            return;
        }
        String textData = "";
        String imageData = "";
        String htmlData = "";
        boolean hasText = false;
        boolean hasImage = false;
        boolean hasHtml = false;

        for (int i = 0; i < clip.getItemCount(); i++) {
            ClipData.Item item = clip.getItemAt(i);

            if (!hasText) {
                CharSequence text = item.getText();
                if (text != null && !TextUtils.isEmpty(text.toString().trim())) {
                    textData = text.toString();
                    hasText = true;
                    LogUtils.i(TAG, "get text content: " + textData);
                }
            }

            if (!hasHtml) {
                String html = item.getHtmlText();
                if (!TextUtils.isEmpty(html)) {
                    String htmlPlain = html.replaceAll("<[^>]+>", "").trim();
                    if (hasText && htmlPlain.equals(textData)) {
                        LogUtils.i(TAG, "html is only a styled wrapper of text, skip html");
                    } else {
                        htmlData = html;
                        hasHtml = true;
                        LogUtils.i(TAG, "get HTML content length: " + html.length());
                    }
                }
            }

            if (!hasImage) {
                Uri uri = item.getUri();
                if (uri != null) {
                    try {
                        String mimeType = getContentResolver().getType(uri);
                        if (mimeType != null && mimeType.startsWith("image/")) {
                            try (InputStream inputStream = getContentResolver().openInputStream(uri)) {
                                Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
                                if (bitmap != null) {
                                    byte[] imageBytes = bitmapToByteArray(bitmap);
                                    imageData = Base64.encodeToString(imageBytes, Base64.NO_WRAP);
                                    hasImage = true;
                                    LogUtils.i(TAG, "get image from URI, size: " + imageBytes.length);
                                }
                            }
                        }
                    } catch (Exception e) {
                        LogUtils.e(TAG, "failed to read image from URI: " + uri, e);
                    }
                }
            }
        }
        
        ClipDescription desc = clip.getDescription();
        if (!hasImage && desc != null && desc.hasMimeType("image/*")) {
            LogUtils.i(TAG, "clipboard description indicates image but no image data found");
        }

        if (hasText || hasImage || hasHtml) {
            LogUtils.i(TAG, String.format("sending clipboard data - text:%s, image:%s, html:%s",
                    hasText ? "yes" : "no", hasImage ? "yes" : "no", hasHtml ? "yes" : "no"));
            Libp2p_clipboard.sendXClipData(textData, imageData, htmlData);
        } else {
            LogUtils.i(TAG, "unsupported clipboard format");
            Libp2p_clipboard.setMsgEventFunc(1, "The copied format is not supported.", null, null, null);
        }
    }

    public void setJpgToClipboard(Context context, byte[] ba) {
        // make sure external storage is avikeave
        LogUtils.i(TAG, "lsz setJpgToClipboard init");

        File file = new File(context.getExternalFilesDir(null), "shared_image.jpg");
        LogUtils.i(TAG, "lsz getExternalStorageState imageFile getPath=" + file.getPath());
        //Uri imageUri = FileProvider.getUriForFile(context, "com.realtek.crossshare", file);

        LogUtils.d(TAG, "setJpgToClipboard compress jpg start");
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(ba);
            LogUtils.i(TAG, "Byte array written to file successfully.");
        } catch (IOException e) {
            e.printStackTrace();
            return;
        }
        LogUtils.d(TAG, "setJpgToClipboard compress jpg end");

        Uri imageUri = FileProvider.getUriForFile(context, "com.realtek.crossshare", file);
        LogUtils.i(TAG, "lsz getExternaClipData.newUrilStorageState imageFile imageUri=" + imageUri);
        ClipData clip = ClipData.newUri(context.getContentResolver(), "image/jpg", imageUri);

        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);

        LogUtils.i(TAG, "lsz setimg to clipboard ");
        clipboard.setPrimaryClip(clip);
    }

    public void setBitmapToClipboard(Context context, Bitmap bitmap) {
        // make sure external storage is avikeave
        LogUtils.i(TAG, "lsz setBitmapToClipboard init");
        if (!Environment.getExternalStorageState().equals(Environment.MEDIA_MOUNTED)) {
            return;
        }

        File file = new File(context.getExternalFilesDir(null), "shared_image.png");
        LogUtils.i(TAG, "lsz getExternalStorageState imageFile getPath=" + file.getPath());
        //Uri imageUri = FileProvider.getUriForFile(context, "com.realtek.crossshare", file);

        try (FileOutputStream out = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (IOException e) {
            e.printStackTrace();
            return;
        }

        Uri imageUri = FileProvider.getUriForFile(context, "com.realtek.crossshare", file);
        LogUtils.i(TAG, "lsz getExternalStorageState imageFile imageUri=" + imageUri);
        ClipData clip = ClipData.newUri(context.getContentResolver(), "image/png", imageUri);

        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);

        LogUtils.i(TAG, "lsz setimg to clipboard ");
        clipboard.setPrimaryClip(clip);
    }


    public static String bytekb(long bytes) {
//格式化小数
        int GB = 1024 * 1024 * 1024;
        int MB = 1024 * 1024;
        int KB = 1024;

        if (bytes / GB >= 1) {
            double gb = Math.round((double) bytes / 1024.0 / 1024.0 / 1024.0 * 100.0) / 100.0;
            return String.format("%.2f", gb) + "GB";
        } else if (bytes / MB >= 1) {
            double mb = Math.round((double) bytes / 1024.0 / 1024.0 * 100.0) / 100.0;

            //Log.i("lsz","1111=="+String.format("%.2f", mb));
            return String.format("%.2f", mb) + "MB";
        } else if (bytes / KB >= 1) {
            double kb = Math.round((double) bytes / 1024.0 * 100.0) / 100.0;
            return String.format("%.2f", kb) + "KB";
        } else {
            return bytes + "B";
        }
    }


    public Bitmap getBitmap(String privateFilePath) {
        File file = new File(privateFilePath);
        //Log.i("lsz", "ss name " + file.getName().substring(file.getName().length() - 3));
        if (file.getName().substring(file.getName().length() - 3).equals("png") ||
                file.getName().substring(file.getName().length() - 3).equals("jpg")) {
            //Log.i("lsz", "ss name  init");

            return BitmapFactory.decodeFile(file.getAbsolutePath());
        }
        return null;
    }

    public byte[] getbitmapData(String privateFilePath) {
        File file = new File(privateFilePath);
        LogUtils.i("lsz", "getbitmapData name " + file.getName().substring(file.getName().length() - 3));
        if (file.getName().substring(file.getName().length() - 3).equals("png") ||
                file.getName().substring(file.getName().length() - 3).equals("jpg")) {
            //Log.i("lsz","ss name  init");
            Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath());
            if (bitmap != null) {
                ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, byteArrayOutputStream);
                bitmapData = byteArrayOutputStream.toByteArray();
                LogUtils.i("lsz", "getbitmapData  bitmapData" + bitmapData.length);
                return bitmapData;
            }
        }
        return null;
    }

    public String copyFileToPublicDir(String privateFilePath) {
        boolean isRetry = false;
        FileInputStream fis = null;
        FileOutputStream fos = null;
        File srcFile = new File(privateFilePath);
        File saveDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        File destFile = new File(saveDir, srcFile.getName());
        //if (destFile.exists()) {

        //}
        try {
            fis = new FileInputStream(srcFile);
            fos = new FileOutputStream(destFile);

            byte[] buffer = new byte[1024];
            int bytesRead;
            long fileSize = srcFile.length();
            long totalBytesRead = 0;

            while ((bytesRead = fis.read(buffer)) != -1) {
                fos.write(buffer, 0, bytesRead);
                totalBytesRead += bytesRead;

                //Log.i("lszz", "get totalBytesRead =" + totalBytesRead);
                if (totalBytesRead >= fileSize) {
                    Toast.makeText(this, "file has been save to Download of internal storage", Toast.LENGTH_SHORT).show();
                    LogUtils.d("lszz", "storage private app file is exists,now remove");
                    srcFile.delete();
                    break;
                }

            }
            fis.close();
            fos.close();
        } catch (IOException e) {
            e.printStackTrace();
            isRetry = true;
        }
        if (isRetry) {
            File originalFile = new File(privateFilePath);
            File newFile = changeName(originalFile);
            LogUtils.d(TAG, "originalFile: "+ originalFile.getAbsolutePath() + ", new: "+ newFile.getAbsolutePath());
            if (newFile != null) {
                copyFileToPublicDir(newFile.getAbsolutePath());
            } else {
                LogUtils.d(TAG,  "do nothing due to rename fail");
            }
        }
        return null;
    }

    // ex. 15MB.mp4 => 15MB(0).mp4 or 15MB(0).mp4 => 15MB(1).mp4
    public static File changeName(File originalFile) {
        // Check if the original file exists
        if (!originalFile.exists()) {
            System.out.println("Original file does not exist.");
            return null;
        }

        // Extract file name and extension
        String fileName = originalFile.getName();
        String fileExtension = "";

        // Separate the extension if present
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex > 0) {
            fileExtension = fileName.substring(dotIndex);
            fileName = fileName.substring(0, dotIndex);
        }

        // Regular expression to detect the pattern "(number)"
        Pattern pattern = Pattern.compile("\\((\\d+)\\)$");
        Matcher matcher = pattern.matcher(fileName);

        int counter = 0;

        if (matcher.find()) {
            // If the pattern (number) exists, extract the number and increment it
            counter = Integer.parseInt(matcher.group(1)) + 1;
            fileName = fileName.substring(0, matcher.start()); // Remove the old "(number)"
        } else {
            // If no (number) pattern, we start with (0)
            counter = 0;
        }

        // Create the new file name with the incremented number
        String newFileName = fileName + "(" + counter + ")" + fileExtension;
        File renamedFile = new File(originalFile.getParent(), newFileName);

        // Rename the file
        boolean success = originalFile.renameTo(renamedFile);

        if (success) {
            return renamedFile; // Return the renamed file
        } else {
            System.out.println("Failed to rename the file.");
            return null;
        }
    }

    //global dialog for service
    public void define_cancel_service(final Context context, String ipAddr,String s, String name, long l) {
        View view = View.inflate(context, R.layout.dialog_deivce, null);

        TextView subtitleView = (TextView) view.findViewById(R.id.subtitle);
        Button conf = (Button) view.findViewById(R.id.img_comf);
        Button canl = (Button) view.findViewById(R.id.img_canl);

        filename = name;
        filesize = l;

        String subtitle = getResources().getString(R.string.pc_to_phone_file_dialog_subtitle);
        subtitleView.setText(String.format(subtitle, s,name, bytekb(l)));

        //Log.d("lszz", "lszz String s===s=" + s);
        //Log.d("lszz", "lszz long   l===l=" + l);


        // 创建Dialog
        dialog = new AlertDialog.Builder(context).create();
        dialog.setCancelable(false);// 设置点击dialog以外区域不取消Dialog

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
        } else {
            dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_SYSTEM_ALERT);
        }

        dialog.show();
        MyApplication.setDialogShown(true);
        dialog.setContentView(view);
        dialog.getWindow().setGravity(Gravity.CENTER);
        WindowManager.LayoutParams params = dialog.getWindow().getAttributes();


        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialog) {
                MyApplication.setDialogShown(false);
            }
        });

        conf.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                LogUtils.d(TAG, "is confirm");
                Toast.makeText(context, "Confirm", Toast.LENGTH_SHORT).show();
                Libp2p_clipboard.ifClipboardPasteFile( name,  ipAddr,true);
                Intent intent = new Intent(MyApplication.getContext(), TestActivity.class);
                intent.putExtra("booleanKey", true);
                intent.putExtra("filename", name);
                intent.putExtra("filesize", l);
                LogUtils.d(TAG, "get callbackMethodFileDone filename=" + filename);
                LogUtils.d(TAG, "get callbackMethodFileDone l=" + l);
                LogUtils.d(TAG, "get callbackMethodFileDone s=" + s);
                //intent.putExtra("bitmappath", s);
                intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                dialog.dismiss();
            }
        });
        canl.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Toast.makeText(context, "Cancel", Toast.LENGTH_SHORT).show();
                Libp2p_clipboard.ifClipboardPasteFile(name,ipAddr,false);
                dialog.dismiss();
            }
        });


    }

    public static int findFreePort() {
        int port = 0;
        try (ServerSocket serverSocket = new ServerSocket(0)) {
            port = serverSocket.getLocalPort();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return port;
    }

    public static String getWifiIpAddress(Context context) {
        WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
        if (wifiManager != null && wifiManager.getConnectionInfo() != null) {
            int ipAddress = wifiManager.getConnectionInfo().getIpAddress();
            return Formatter.formatIpAddress(ipAddress);
        }
        return null;
    }

    private Point getDefaultDisplay() {
        Point realSize = new Point();
        Display display = windowManager.getDefaultDisplay();
        try {
            Display.class.getMethod("getRealSize", Point.class).invoke(display, realSize);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        } catch (InvocationTargetException e) {
            throw new RuntimeException(e);
        } catch (NoSuchMethodException e) {
            throw new RuntimeException(e);
        }
        return realSize;
    }

    Handler mCheckBoundshandler = new Handler() {
        @Override
        public void handleMessage(Message msg) {
            super.handleMessage(msg);
            if (mIsDebugfloatWindow) {
                LogUtils.d(TAG, "mIsDebugfloatWindow true, skip adjust position of floatview");
                return;
            }

            if (floatView != null && floatViewForAdjust != null) {
                int[] l = new int[2];
                floatViewForAdjust.getLocationOnScreen(l);
                int x = l[0];
                int y = l[1];
                if ((x == mAdjustViewX) && (y == mAdjustViewY)) {
                    //LogUtils.d(TAG, "skip this update");
                } else {
                    mAdjustViewX = x;
                    mAdjustViewY = y;

                    LogUtils.d(TAG, "mCheckBoundshandler() floatViewForAdjust x: " + x + " y:" + y);
                    Point realSize = new Point();
                    Display display = windowManager.getDefaultDisplay();
                    try {
                        Display.class.getMethod("getRealSize", Point.class).invoke(display, realSize);
                    } catch (IllegalAccessException e) {
                        throw new RuntimeException(e);
                    } catch (InvocationTargetException e) {
                        throw new RuntimeException(e);
                    } catch (NoSuchMethodException e) {
                        throw new RuntimeException(e);
                    }
                    LogUtils.d(TAG, "mCheckBoundshandler() realSize.x " + realSize.x + " realSize.y" + realSize.y);
                    int expected_x = realSize.x / 2 - 1;
                    int expected_y = realSize.y / 2 - 1;
                    LogUtils.d(TAG, "mCheckBoundshandler() expected_x: " + expected_x + " expected_y" + expected_y);
                    if (expected_x != x || expected_y != y) {
                        params = new WindowManager.LayoutParams();
                        params.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
                        params.flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                                | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
                        params.format = PixelFormat.TRANSLUCENT;
                        params.gravity = Gravity.CENTER;
                        params.x = expected_x - x;
                        params.y = expected_y - y;
                        LogUtils.d(TAG, "mCheckBoundshandler() params.x: " + params.x + ", params.y:" + params.y);
                        params.height = 6;
                        params.width = 6;
                        windowManager.updateViewLayout(floatView, params);
                    } else {
                        LogUtils.d(TAG, "mCheckBoundshandler() expected_x and x is same, do nothing");
                    }
                }
            }
            mCheckBoundshandler.removeMessages(0);
            mCheckBoundshandler.sendEmptyMessageDelayed(0, 3000);
        }
    };


    public void getNetInfoFromLocalIp() throws SocketException {

        Enumeration<NetworkInterface> networkInterfaces = NetworkInterface.getNetworkInterfaces();
        while (networkInterfaces.hasMoreElements()) {
            NetworkInterface networkInterface = networkInterfaces.nextElement();
            // process each network interface
            String netname = networkInterface.getName();
            if (netname.startsWith("wlan")) {
                getnetname = netname;
                getindex = networkInterface.getIndex();
            }

        }

    }

    private String getDeviceName() {
        return Settings.Global.getString(MyApplication.getContext().getContentResolver(), "device_name");
    }

    private BroadcastReceiver receivera = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String deviceid = intent.getStringExtra("param");
            LogUtils.i(TAG, "GoLog broadcastReceiver get deviceid=" + deviceid);
            if (!TextUtils.isEmpty(deviceid)) {
                Libp2p_clipboard.setDIASID(deviceid);
            }
        }
    };

    public void addFilePath(long timestamp, String rawPath) {
        if (rawPath == null || rawPath.trim().isEmpty()) {
            return;
        }
        Set<String> fileSet = uniqueFilePathMap.get(timestamp);
        if (fileSet == null) {
            fileSet = new LinkedHashSet<>();
            uniqueFilePathMap.put(timestamp, fileSet);
        }
        fileSet.add(rawPath);
    }

    public List<String> getUniqueFilePaths(long timestamp) {
        Set<String> fileSet = uniqueFilePathMap.get(timestamp);
        return fileSet == null ? new ArrayList<>() : new ArrayList<>(fileSet);
    }

    public void setActivityActive(boolean active) {
        isActivityActive = active;
    }

    public void registerDisplayManager(){
        DisplayManager displayManager = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
        displayManager.registerDisplayListener(new DisplayManager.DisplayListener() {
            @Override
            public void onDisplayAdded(int displayId) {
                LogUtils.i(TAG, "registerDisplayManager onDisplayAdded，ID=" + displayId);
                disPlayinfoCallback(true);
                getDisplaysInfo();
            }
            @Override
            public void onDisplayRemoved(int displayId) {
                LogUtils.i(TAG, "registerDisplayManager onDisplayRemoved，ID=" + displayId);
                Libp2p_clipboard.setDetectPluginEvent(false,"");
                disPlayinfoCallback(false);
                initDisplayInfo();
                lastDisplayName = "";
                lastDisplayType = -1;
            }
            @Override
            public void onDisplayChanged(int displayId) {

            }
        }, null);

        //query
        getDisplaysInfo();
    }

    enum DisplayType {
        MIRACAST(0),
        USBC(1),
        UNKNOWN(-1);

        private final int value;

        DisplayType(int value) {
            this.value = value;
        }

        public int getValue() {
            return value;
        }
    }

    private void initDisplayInfo() {
        LogUtils.i(TAG, "initDisplayInfo");
        displayWidth = 0;
        displayHeight = 0;
        displayFramerate = 0;
        displayName = "";
        displayType = DisplayType.UNKNOWN.getValue();
        productName = "";
    }

    public void getDisplaysInfo(){
        DisplayManager displayManager = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
        Display[] displays = displayManager.getDisplays();

        for (Display d : displays) {
            LogUtils.i(TAG, "getDisplaysInfo display id: " + d.getDisplayId() + ", name=" + d.getName() + ", type="+getDisplayType(d));
            int type = getDisplayType(d);
            int tmpDisplayType = DisplayType.UNKNOWN.getValue();
            switch (type) {
                case 2: //Display.TYPE_EXTERNAL
                    // HDMI/USB-C
                    tmpDisplayType = DisplayType.USBC.getValue();
                    break;
                case 3: //Display.TYPE_WIFI
                    // Miracast
                    tmpDisplayType = DisplayType.MIRACAST.getValue();
                    break;
                default:
                    break;
            }
            if (tmpDisplayType == DisplayType.UNKNOWN.getValue()) {
                LogUtils.d(TAG, "getDisplaysInfo skip the unknown type(" + type + ")");
                continue;
            }

            if(d.getDisplayId() != 0) {
                String curDisplayName = d.getName();
                int curDisplayType = tmpDisplayType;
                if (curDisplayName.equals(lastDisplayName) && curDisplayType == lastDisplayType) {
                    LogUtils.d(TAG, "getDisplaysInfo duplicate, ignore displayName=" + curDisplayName + ", type=" + curDisplayType);
                    continue;
                }
                lastDisplayName = curDisplayName;
                lastDisplayType = curDisplayType;

                disPlayinfoCallback(true);
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    DeviceProductInfo info = d.getDeviceProductInfo();
                    if (info != null) {
                        LogUtils.d(TAG, "getDisplaysInfo deviceProductInfo !=null");
                        productName = info.getName();
                    }
                }

                Point size = new Point();
                d.getRealSize(size);
                displayWidth = size.x;
                displayHeight = size.y;
                displayFramerate = (int)d.getRefreshRate();
                displayName = d.getName();
                displayType = tmpDisplayType;
                LogUtils.i(TAG,  "query info displayWidth=" + displayWidth + ", displayHeight=" + displayHeight + ", displayFramerate=" + displayFramerate + ", displayName=" + displayName + ", displayType=" + displayType+ ", productName=" + productName);
                Libp2p_clipboard.setDetectPluginEvent(true,productName);
                return;
            }
        }
    }

    public int getDisplayType(Display display) {
        try {
            Method getTypeMethod = Display.class.getDeclaredMethod("getType");
            getTypeMethod.setAccessible(true);
            return (int) getTypeMethod.invoke(display);
        } catch (Exception e) {
            e.printStackTrace();
            return -1;
        }
    }

    public String sendAuthDataInfo() {
        JSONObject jsonObject = new JSONObject();
        try {
            jsonObject.put("Width", displayWidth);
            jsonObject.put("Height", displayHeight);
            jsonObject.put("Framerate", displayFramerate);
            jsonObject.put("Type", displayType);
            jsonObject.put("DisplayName", displayName);
        } catch (Exception e) {
            e.printStackTrace();
            return "";
        }
        return jsonObject.toString();
    }


    private void refreshAdapter() {

        if (adapter == null) {
            adapter = new FileTransferAdapter(new ArrayList<>(fileTransferMap.values()), new FileTransferAdapter.OnItemClickListener() {
                @Override
                public void onDeleteClick(int position) {}
                @Override
                public void onCancelClick(boolean isallfile, String filename) {}
                @Override
                public void onOpenFileClick(boolean isallfile, String path) {}
            });
            MyApplication.setMyAdapter(adapter);
        } else {
            adapter.updateDataItems(new ArrayList<>(fileTransferMap.values()));

        }

    }

    public String compressBase64ImagesInHtml(String htmlContent, int quality) {
        Pattern pattern = Pattern.compile(
                "data:image/(\\w+);base64,([a-zA-Z0-9+/=\\r\\n]+)",
                Pattern.CASE_INSENSITIVE
        );
        Matcher matcher = pattern.matcher(htmlContent);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String imageType = matcher.group(1);
            String base64Data = matcher.group(2).replaceAll("\\s", "");
            try {

                byte[] imageBytes = Base64.decode(base64Data, Base64.DEFAULT);
                Bitmap bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);

                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                Bitmap.CompressFormat format = imageType.equalsIgnoreCase("png") ?
                        Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG;

                bitmap.compress(format, quality, outputStream);
                byte[] compressedBytes = outputStream.toByteArray();
                String compressedBase64 = Base64.encodeToString(compressedBytes, Base64.NO_WRAP);
                String compressedDataUri = "data:image/" + imageType + ";base64," + compressedBase64;
                matcher.appendReplacement(result, compressedDataUri);
            } catch (Exception e) {
                matcher.appendReplacement(result, matcher.group(0));
            }
        }
        matcher.appendTail(result);
        return result.toString();
    }
}
