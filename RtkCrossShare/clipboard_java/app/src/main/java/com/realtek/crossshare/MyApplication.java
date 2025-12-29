package com.realtek.crossshare;

import android.app.Application;
import android.util.Log;

import android.content.Context;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MyApplication extends Application {

    private static Context context;
    private static boolean isDialogShown = false;
    private static FileTransferAdapter myAdapter;
    private static List<FileTransferItem> fileTransferList;
    private List<FileTransferItem> allFileItems = new ArrayList<>();
    public List<FileTransferItem> getAllFileItems() { return allFileItems; }
    public void setAllFileItems(List<FileTransferItem> list) { allFileItems = list; }
    private static List<Server> serverList = new ArrayList<>();
    private static List<String> filePaths = new ArrayList<>();

    public static List<String> getFilePaths() {
        return filePaths;
    }
    public static void setFilePaths(List<String> list) {
        filePaths = list;
    }

    private static final Map<String, Device> deviceMap = new HashMap<>();
    private static final List<DeviceListListener> deviceListListeners = new ArrayList<>();
    private static final String TAG = "MyApplication";

    private static String monitorName;

    public static void setMonitorName(String monitorName) {
        LogUtils.i(TAG, "setMonitorName: " + monitorName);
        MyApplication.monitorName = monitorName;
    }

    public static String getMonitorName() {
        return monitorName;
    }

    private static int clientIndex;

    public static void setClientIndex(int clientIndex) {
        LogUtils.i(TAG, "setClientIndex: " + clientIndex);
        MyApplication.clientIndex = clientIndex;
    }

    public static int getClientIndex() {
        return clientIndex;
    }

    @Override
    public void onCreate() {
        super.onCreate();

        context=this;

        File base = getExternalFilesDir(null);
        if (base == null) base = getFilesDir();
        File logDir = new File(base, "Log");
        if (!logDir.exists()) {

            logDir.mkdirs();
        }
        System.setProperty("LOG_DIR", logDir.getAbsolutePath());

        myAdapter = new FileTransferAdapter(fileTransferList, new FileTransferAdapter.OnItemClickListener() {
            @Override
            public void onDeleteClick(int position) {

            }

            @Override
            public void onCancelClick(boolean isallfile, String filename) {

            }

            @Override
            public void onOpenFileClick(boolean isallfile,String filepath) {

            }

        });
    }

    public static Context getContext() {
        return context;
    }

    public static synchronized boolean isDialogShown() {
        return isDialogShown;
    }

    public static synchronized void setDialogShown(boolean shown) {
        isDialogShown = shown;
    }

    public static void setMyAdapter(FileTransferAdapter Adapter) {
        myAdapter = Adapter ;
    }

    public static FileTransferAdapter getMyAdapter() {
        return myAdapter;
    }
    public static List<Server> getServerList() {
        return serverList;
    }
    public static void setServerList(List<Server> list) {
        Map<String, Server> uniqueMap = new LinkedHashMap<>();
        if (list != null) {
            for (Server s : list) {
                uniqueMap.put(s.instance, s);
            }
        }
        serverList.clear();
        serverList.addAll(uniqueMap.values());
        LogUtils.i("MyApplication","setServerList serverList.size()"+serverList.size());
    }
    public static void clearServerList() {
        serverList.clear();
    }

    public interface DeviceListListener {
        void onDeviceListChanged(List<Device> newList);
    }

    public static void addDeviceListListener(DeviceListListener l) {
        if (l != null && !deviceListListeners.contains(l)) {
            deviceListListeners.add(l);
            l.onDeviceListChanged(getDeviceList());
        }
    }
    public static void removeDeviceListListener(DeviceListListener l) {
        deviceListListeners.remove(l);
    }
    private static void notifyDeviceListChanged() {
        for (DeviceListListener l : deviceListListeners) {
            l.onDeviceListChanged(getDeviceList());
        }
    }

    public static List<Device> getDeviceList() {
        return new ArrayList<>(deviceMap.values());
    }

    public static void updateDevice(Device device, int status) {
        if (device == null || device.getId() == null || device.getId().isEmpty()) {
            LogUtils.i(TAG, "Status=" + status);
            return;
        }
        if (status == 1) {
            deviceMap.put(device.getId(), device);
            LogUtils.i(TAG, "Device online: " + device.getId());
        } else if (status == 0) {
            deviceMap.remove(device.getId());
            LogUtils.i(TAG, "Device offline: " + device.getId());
        }
        LogUtils.i(TAG, "deviceMap.size(): " + deviceMap.size());
        for (Device d : deviceMap.values()) {
            LogUtils.i(TAG, "Device name: " + d.getName() + ", ip: "+d.getId());
        }
        notifyDeviceListChanged();
    }

    public static void clearDevices() {
        deviceMap.clear();
        LogUtils.i(TAG, "All devices cleared.");
        notifyDeviceListChanged();
    }

}
