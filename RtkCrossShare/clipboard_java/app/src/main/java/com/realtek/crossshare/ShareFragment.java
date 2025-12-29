package com.realtek.crossshare;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.AnimationDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import android.os.Handler;

import libp2p_clipboard.Libp2p_clipboard;

public class ShareFragment extends Fragment implements MyApplication.DeviceListListener {

    private static final String TAG = "ShareFragment";
    private static final String SOURCE_HDMI1 = "HDMI1";
    private static final String SOURCE_HDMI2 = "HDMI2";
    private static final String SOURCE_USBC1 = "USBC1";
    private static final String SOURCE_USBC2 = "USBC2";
    private static final String SOURCE_DP1 = "DP1";
    private static final String SOURCE_DP2 = "DP2";
    private static final String SOURCE_COMPUTER = "Computer";
    private static final String SOURCE_MIRACAST = "Miracast";
    private static final String KEY_CLIENT_LIST = "client_list_data";
    private String clientlist;
    private List<Device> deviceList = new ArrayList<>();
    private RecyclerView recyclerViewdevice;
    private Context context;
    private LinearLayout share_layout, share_layout_info, server_layout;
    private TextView diasserver;
    private View viewline;
    private String paramValue;
    private RecyclerView serverListView;
    private ServerAdapter serverAdapter;
    private List<Server> serverList = new ArrayList<>();
    private AlertDialog dialog,connectingDialog,warningDialog;
    private Handler handler = new Handler();
    private boolean isGoCallBack = false;
    private Runnable timeoutRunnable;
    private  String mmonitorName ="";
    private  String minstance ="";
    private  String mipAddr ="";
    private  int diasstatus =-1;
    private ImageView lanserversearsh;
    private FmShareAdapter fmShareAdapter;
    private boolean isbrowseLanServer = false;
    private boolean isMiarcastIn = false;
    private String pendingInstance = null;
    private boolean isFragmentActive = false;
    private PreferencesManager prefs;

    public ShareFragment() {}

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    @SuppressLint("WrongViewCast")
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.layout_fm_share, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        context = getContext();
        prefs = PreferencesManager.getInstance(context);
        share_layout = view.findViewById(R.id.share_layout);
        share_layout_info = view.findViewById(R.id.share_layout_info);
        recyclerViewdevice = view.findViewById(R.id.share_listview);
        diasserver = view.findViewById(R.id.diasserver);
        diasserver.setText(MyApplication.getMonitorName());
        viewline = view.findViewById(R.id.viewline);

        recyclerViewdevice.setLayoutManager(new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false));
        recyclerViewdevice.addItemDecoration(new SpaceItemDecoration(3));
        fmShareAdapter = new FmShareAdapter(context, deviceList);
        recyclerViewdevice.setAdapter(fmShareAdapter);

        lanserversearsh = getActivity().findViewById(R.id.searsh);
        lanserversearsh.setOnClickListener(v -> startSearchDialog(MyApplication.getContext()));
        ImageView searchAnimView = view.findViewById(R.id.search_anim_view);
        AnimationDrawable animationDrawable = (AnimationDrawable) searchAnimView.getDrawable();
        animationDrawable.start();
        server_layout = view.findViewById(R.id.server_layout);
        serverListView = view.findViewById(R.id.server_listview);
        serverListView.setLayoutManager(new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false));
        serverAdapter = new ServerAdapter(context, serverList, new OnClickListener() {
            @Override
            public void onServerClick(String monitorName, String instance, String ipAddr) {
                LogUtils.d(TAG, "onServerClick " + monitorName + "， " + instance + "， " + ipAddr);
                showConnectingDialog(getContext(), "Connecting to the monitor...");
                mmonitorName = monitorName;
                minstance = instance;
                mipAddr = ipAddr;
                new Thread(() -> {
                    LogUtils.i(TAG, "onServerClick: now connectLanServer with instance=" + instance);
                    Libp2p_clipboard.workerConnectLanServer(instance);
                }).start();
            }
        });
        serverListView.setAdapter(serverAdapter);

        diasstatus = prefs.getInt("diasstatus", -1);
        LogUtils.i(TAG, "onViewCreated: diasstatus=" + diasstatus);

        if (diasstatus == 6 || diasstatus == 7) {
            if (!MyApplication.getDeviceList().isEmpty()) {
                LogUtils.i(TAG, "onViewCreated: Connected state (" + diasstatus + "), showing connected UI");
                showConnectedUI();
            } else {
                LogUtils.i(TAG, "onViewCreated: Connected state (" + diasstatus + "), device list is empty, skip showing connected UI");
            }
        } else if (diasstatus == 2 || diasstatus == 4) {

            LogUtils.i(TAG, "onViewCreated: Search/Connect state (" + diasstatus + "), showing server list");
            showServerListUI();
            showListserver(MyApplication.getServerList());
        } else if (diasstatus == 1) {

            LogUtils.i(TAG, "onViewCreated: Default state (1), showing default UI");
            showDefaultUI();
        } else {

            LogUtils.i(TAG, "onViewCreated: Unknown state (" + diasstatus + "), showing default UI");
            showDefaultUI();
        }

    }

    private void showConnectedUI() {
        share_layout.setVisibility(View.GONE);
        share_layout_info.setVisibility(View.VISIBLE);
        recyclerViewdevice.setVisibility(View.VISIBLE);
        viewline.setVisibility(View.VISIBLE);
        server_layout.setVisibility(View.GONE);
        if (lanserversearsh != null) {
            lanserversearsh.setVisibility(View.VISIBLE);
        }
        LogUtils.d(TAG, "showConnectedUI: UI set to connected state");
    }
    private void showServerListUI() {
        share_layout.setVisibility(View.GONE);
        share_layout_info.setVisibility(View.GONE);
        server_layout.setVisibility(View.VISIBLE);
        serverListView.setVisibility(View.VISIBLE);
        recyclerViewdevice.setVisibility(View.GONE);
        if (lanserversearsh != null) {
            lanserversearsh.setVisibility(View.GONE);
        }
        viewline.setVisibility(View.GONE);
        LogUtils.d(TAG, "showServerListUI: UI set to server list state");
    }
    private void showDefaultUI() {
        share_layout.setVisibility(View.VISIBLE);
        share_layout_info.setVisibility(View.GONE);
        recyclerViewdevice.setVisibility(View.GONE);
        viewline.setVisibility(View.GONE);
        server_layout.setVisibility(View.GONE);
        if (lanserversearsh != null) {
            lanserversearsh.setVisibility(View.GONE);
        }
        LogUtils.d(TAG, "showDefaultUI: UI set to default state - all device views hidden");
    }

    @Override
    public void onPause() {
        super.onPause();
        isFragmentActive = false;
        dismissAllDialogs();
    }

    public void dismissAllDialogs() {
        LogUtils.d(TAG, "dismissAllDialogs: Dismissing all dialogs, isFragmentActive=" + isFragmentActive +
                ", currentDialogState=" + currentDialogState);

        boolean hadConnectingDialog = false;
        boolean hadWarningDialog = false;
        boolean hadDialog = false;
        try {
            if (connectingDialog != null) {
                hadConnectingDialog = true;
                if (connectingDialog.isShowing()) {
                    LogUtils.d(TAG, "dismissAllDialogs: Dismissing connectingDialog");
                    connectingDialog.dismiss();
                }
                connectingDialog = null;
            }
        } catch (Exception e) {
            LogUtils.e(TAG, "dismissAllDialogs connectingDialog error: " + e.getMessage());
        }
        try {
            if (warningDialog != null) {
                hadWarningDialog = true;
                if (warningDialog.isShowing()) {
                    LogUtils.d(TAG, "dismissAllDialogs: Dismissing warningDialog");
                    warningDialog.dismiss();
                }
                warningDialog = null;
            }
        } catch (Exception e) {
            LogUtils.e(TAG, "dismissAllDialogs warningDialog error: " + e.getMessage());
        }
        try {
            if (dialog != null) {
                hadDialog = true;
                if (dialog.isShowing()) {
                    LogUtils.d(TAG, "dismissAllDialogs: Dismissing dialog");
                    dialog.dismiss();
                }
                dialog = null;
            }
        } catch (Exception e) {
            LogUtils.e(TAG, "dismissAllDialogs dialog error: " + e.getMessage());
        }

        currentDialogState = DialogState.NONE;
        LogUtils.d(TAG, "dismissAllDialogs: All dialogs dismissed. Had: connecting=" + hadConnectingDialog +
                ", warning=" + hadWarningDialog + ", dialog=" + hadDialog);
    }

    @Override
    public void onStart() {
        super.onStart();
        MyApplication.addDeviceListListener(this);
    }

    @Override
    public void onDeviceListChanged(List<Device> newList) {
        deviceList.clear();
        deviceList.addAll(newList);
        if (fmShareAdapter != null) fmShareAdapter.notifyDataSetChanged();
    }

    @Override
    public void onStop() {
        super.onStop();
        MyApplication.removeDeviceListListener(this);
        dismissAllDialogs();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        LogUtils.d(TAG, "onHiddenChanged hidden=" + hidden + ", diasstatus=" + diasstatus);
        if (!hidden) {
            if (lanserversearsh != null) {
                diasstatus = prefs.getInt("diasstatus", -1);
                if (diasstatus == 6 || diasstatus == 7) {
                    LogUtils.d(TAG, "onHiddenChanged: making search icon VISIBLE for status=" + diasstatus);
                    lanserversearsh.setVisibility(View.VISIBLE);
                } else {
                    LogUtils.d(TAG, "onHiddenChanged: making search icon GONE for status=" + diasstatus);
                    lanserversearsh.setVisibility(View.GONE);
                }
            }
        } else {
            if (lanserversearsh != null) {
                LogUtils.d(TAG, "onHiddenChanged: hiding search icon as fragment is hidden");
                lanserversearsh.setVisibility(View.GONE);
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        TextView toolbarTitle = getActivity().findViewById(R.id.toolbar_title);
        if (toolbarTitle != null) {
            toolbarTitle.setText("Cross Share");
        }
        isFragmentActive = true;
        String monitorName = prefs.getString("LANSERVER_MONITOR_NAME", "");
        String instance = prefs.getString("LANSERVER_MONITOR_INSTANCE", "");
        String ipAddr = prefs.getString("LANSERVER_MONITOR_IPADDE", "");
        diasstatus = prefs.getInt("diasstatus", -1);
        setDiasStatus(diasstatus);
        LogUtils.i(TAG,"onResume monitorName="+monitorName +   ", instance="+instance+ ", ipAddr="+ipAddr + ", diasstatus="+diasstatus+ ", isMiarcastIn="+isMiarcastIn);
        if(!instance.isEmpty() && (diasstatus != 6 &&  diasstatus !=7) && isMiarcastIn){
            isGoCallBack = false;
            if (timeoutRunnable != null) {
                handler.removeCallbacks(timeoutRunnable);
                timeoutRunnable = null;
            }
            timeoutRunnable = new Runnable() {
                @Override
                public void run() {
                    if (!isGoCallBack && timeoutRunnable != null) {
                        // 5s，remove favorite monitor
                        LogUtils.i(TAG,"removeValueForKey 5s remove favorite monitor");
                        prefs.remove("LANSERVER_MONITOR_NAME");
                        prefs.remove("LANSERVER_MONITOR_INSTANCE");
                        prefs.remove("LANSERVER_MONITOR_IPADDE");
                        MyApplication.clearServerList();
                        timeoutRunnable = null;
                    }
                }
            };
            handler.postDelayed(timeoutRunnable, 5000);
        }
        if(diasstatus ==2){
            LogUtils.i(TAG,"onResume diasstatus 2, showListserver");
            showListserver(MyApplication.getServerList());
        }
    }

    public void setMonitorName(String monitorName) {
        LogUtils.i(TAG,"monitorName="+monitorName);
        diasserver.setText(monitorName);
    }

    private enum DialogState {
        NONE,
        CONNECTING,
        WARNING
    }
    private DialogState currentDialogState = DialogState.NONE;
    public void setDiasStatus(long status) {
        LogUtils.i(TAG, "setDiasStatus: " + status + ", mmonitorName=" + mmonitorName +
                ", minstance=" + minstance + ", isFragmentActive=" + isFragmentActive +
                ", currentDialogState=" + currentDialogState);
        diasstatus = (int) status;

        if (status == 6 || status == 7) {
            dismissAllDialogs();
            currentDialogState = DialogState.NONE;
            LogUtils.i(TAG, "setDiasStatus: Connected state, showing connected UI");
            showConnectedUI();
            if (!TextUtils.isEmpty(minstance)) {
                prefs.putString("LANSERVER_MONITOR_NAME", mmonitorName);
                prefs.putString("LANSERVER_MONITOR_INSTANCE", minstance);
                prefs.putString("LANSERVER_MONITOR_IPADDE", mipAddr);
            }

        } else if (status >= 2) {
            LogUtils.i(TAG, "setDiasStatus: Search state (" + status + "), showing server list UI");
            if (status == 4) {

                if (currentDialogState != DialogState.CONNECTING) {
                    dismissAllDialogs();
                    showConnectingDialog(getContext(), "Verifying...");
                    currentDialogState = DialogState.CONNECTING;
                }
            } else {

                if (currentDialogState == DialogState.CONNECTING) {
                    dismissAllDialogs();
                    currentDialogState = DialogState.NONE;
                }
            }
            showServerListUI();
            showListserver(MyApplication.getServerList());
        } else {
            LogUtils.i(TAG, "setDiasStatus: Default state (" + status + "), showing default UI");
            dismissAllDialogs();
            currentDialogState = DialogState.NONE;
            showDefaultUI();

            if (deviceList != null) {
                deviceList.clear();
                if (fmShareAdapter != null) {
                    fmShareAdapter.notifyDataSetChanged();
                }
            }
            clientlist = null;
        }

        if (status == 5) {
            dismissAllDialogs();
            showCommonWarningDialog(getContext(), "Verification failed", status);
            currentDialogState = DialogState.WARNING;
        } else if (status == 8) {
            dismissAllDialogs();
            showCommonWarningDialog(getContext(), "Connection failed", status);
            currentDialogState = DialogState.WARNING;
        }

        prefs.putInt("diasstatus", diasstatus);
        if (fmShareAdapter != null) {
            fmShareAdapter.notifyDataSetChanged();
        }
    }

    public void addServer(String monitorName, String instance, String ipAddr, String version, long timestamp) {
        LogUtils.i(TAG,"addServer monitorName="+monitorName +   ", instance="+instance+ ", ipAddr="+ipAddr);

        String savedMonitorName = prefs.getString("LANSERVER_MONITOR_NAME", "");
        String savedInstance = prefs.getString("LANSERVER_MONITOR_INSTANCE", "");
        String savedIpAddr = prefs.getString("LANSERVER_MONITOR_IPADDE", "");
        LogUtils.i(TAG,"addServer savedMonitorName="+savedMonitorName +   ", savedInstance="+savedInstance+ ", savedIpAddr="+savedIpAddr+ ", isbrowseLanServer="+isbrowseLanServer+ ", isMiarcastIn="+isMiarcastIn);

        if (!savedInstance.isEmpty() && !isbrowseLanServer) {
            if (savedInstance.equals(instance)) {
                isGoCallBack = true;
                if (timeoutRunnable != null) {
                    handler.removeCallbacks(timeoutRunnable);
                    timeoutRunnable = null;
                }
                if(isMiarcastIn) {
                    new Thread(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                Thread.sleep(500);
                            } catch (InterruptedException e) {
                                e.printStackTrace();
                            }
                            LogUtils.i(TAG, "addServer: now connectLanServer with instance="+instance);
                            //Libp2p_clipboard.workerConnectLanServer(instance);
                        }
                    }).start();
                }else{
                    pendingInstance = instance;
                    LogUtils.i(TAG, "addServer pending connectLanServer, wait for Miracast");
                }
            }
        }

        if(diasstatus >=2){
            showListserver(MyApplication.getServerList());
        }
    }



    public void startSearchDialog(Context context) {
        if (getActivity() == null || getActivity().isFinishing()) {
            LogUtils.e(TAG, "startSearchDialog: activity is not valid, skip dialog");
            return;
        }
        View view = LayoutInflater.from(getActivity()).inflate(R.layout.dialog_lanserver, null);
        Button button_cancel = view.findViewById(R.id.btnCancel);
        Button button_confirm = view.findViewById(R.id.btnConfirm);
        dialog = new AlertDialog.Builder(getActivity(), R.style.DialogBgTransparent)
                .setView(view)
                .setCancelable(false)
                .create();
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setGravity(Gravity.CENTER);

            window.setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)
            );
            window.setElevation(0);
            int marginDp = 16;
            float density = context.getResources().getDisplayMetrics().density;
            int marginPx = (int) (marginDp * density + 0.5f);
            int screenWidth = context.getResources().getDisplayMetrics().widthPixels;
            WindowManager.LayoutParams params = window.getAttributes();
            params.width = screenWidth - marginPx * 2;
            params.height = WindowManager.LayoutParams.WRAP_CONTENT;
            params.dimAmount = 0.2f;
            params.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
            window.setAttributes(params);
        }
        button_cancel.setOnClickListener(v -> dialog.dismiss());
        button_confirm.setOnClickListener(v -> {
            isbrowseLanServer = true;
            LogUtils.i(TAG,"startSearchDialog, start browseLanServer, remove favorite moniter");
            prefs.remove("LANSERVER_MONITOR_NAME");
            prefs.remove("LANSERVER_MONITOR_INSTANCE");
            prefs.remove("LANSERVER_MONITOR_IPADDE");
            showDefaultUI();
            MyApplication.clearServerList();
            Libp2p_clipboard.browseLanServer();
            dialog.dismiss();
        });
    }


    @Override
    public void onDestroyView() {
        LogUtils.i(TAG,"onDestroyView");
        super.onDestroyView();
        isFragmentActive = false;
        if(timeoutRunnable != null) handler.removeCallbacks(timeoutRunnable);
        dismissAllDialogs();
    }


    public void showCommonWarningDialog(Context context, String message,long status) {
        if (!isFragmentActive || getActivity() == null || getActivity().isFinishing()) {
            LogUtils.i(TAG, "showCommonWarningDialog: fragment not active, skip show");
            return;
        }
        View view = LayoutInflater.from(getActivity()).inflate(R.layout.dialog_common_warning, null);
        TextView dialogTitle = view.findViewById(R.id.dialogTitle);
        TextView dialogMessage = view.findViewById(R.id.dialogMessage);
        Button btnContinue = view.findViewById(R.id.btnContinue);
        if(status == 5){
            dialogMessage.setText("Please ensure the phone screenis displayed on the monitor");
        }else if(status == 8){
            dialogMessage.setText("Please ensure the monitor is on the local network");
        }
        dialogTitle.setText(message);
        warningDialog = new AlertDialog.Builder(getActivity(), R.style.DialogBgTransparent)
                .setView(view)
                .setCancelable(false)
                .create();
        warningDialog.show();
        Window window = warningDialog.getWindow();
        if (window != null) {
            window.setGravity(Gravity.CENTER);

            window.setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)
            );
            window.setElevation(0);
            int marginDp = 16;
            float density = context.getResources().getDisplayMetrics().density;
            int marginPx = (int) (marginDp * density + 0.5f);
            int screenWidth = context.getResources().getDisplayMetrics().widthPixels;
            WindowManager.LayoutParams params = window.getAttributes();
            params.width = screenWidth - marginPx * 2;
            params.height = WindowManager.LayoutParams.WRAP_CONTENT;
            params.dimAmount = 0.2f;
            params.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
            window.setAttributes(params);
        }
        btnContinue.setOnClickListener(v -> warningDialog.dismiss());
    }

    public void showConnectingDialog(Context context, String message) {
        if (connectingDialog != null && connectingDialog.isShowing()) {
            connectingDialog.dismiss();
            connectingDialog = null;
        }
        if (!isFragmentActive || getActivity() == null || getActivity().isFinishing()) {
            LogUtils.i(TAG, "showConnectingDialog: fragment not active, skip show");
            return;
        }
        if (connectingDialog != null && connectingDialog.isShowing()) {
            connectingDialog.dismiss();
        }
        try {
            View view = LayoutInflater.from(context).inflate(R.layout.dialog_verifying, null);
            ColorBlockView blockView = view.findViewById(R.id.color_block_view);
            if (blockView != null) {
                blockView.setVisibility(View.GONE);
            }

            AlertDialog dialog = new AlertDialog.Builder(context, R.style.DialogBgTransparent)
                    .setView(view)
                    .setCancelable(false)
                    .create();

            dialog.show();
            Window window = dialog.getWindow();
            if (window != null) {
                window.setGravity(Gravity.CENTER);

                window.setBackgroundDrawable(
                        new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)
                );

                window.setElevation(0);

                int marginDp = 16;
                float density = context.getResources().getDisplayMetrics().density;
                int marginPx = (int) (marginDp * density + 0.5f);
                int screenWidth = context.getResources().getDisplayMetrics().widthPixels;

                WindowManager.LayoutParams params = window.getAttributes();
                params.width = screenWidth - marginPx * 2;
                params.height = WindowManager.LayoutParams.WRAP_CONTENT;

                params.dimAmount = 0.2f;
                params.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;

                window.setAttributes(params);
            }
            connectingDialog = dialog;
            handler.postDelayed(() -> {
                int index = MyApplication.getClientIndex();
                LogUtils.i(TAG, "ClientIndex check: " + index);
                blockView.setVisibility(View.VISIBLE);
                blockView.setIndex(index);
            }, 100);
        } catch (Exception e) {
            LogUtils.e(TAG, "showConnectingDialog error: " + e.getMessage());
        }
    }


    public void showListserver(List<Server> servers){
        serverList.clear();
        if(servers != null){
            serverList.addAll(servers);
        }
        LogUtils.i(TAG,"showListserver serverList.size="+serverList.size());
        for (Server s : serverList) {
            LogUtils.i(TAG,"showListserver s.getmonitorName="+s.getmonitorName());
        }
        serverAdapter.notifyDataSetChanged();
    }

    public void setMiarcastState(boolean isIn) {
        isMiarcastIn=isIn;
        LogUtils.i(TAG, "setMiarcastState isIn=" + isIn);
        if(!isMiarcastIn){
            isbrowseLanServer = false;
            handler.removeCallbacks(timeoutRunnable);
            timeoutRunnable = null;
            MyApplication.clearServerList();
        }
        if (isMiarcastIn && pendingInstance != null) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        Thread.sleep(500);
                    } catch (InterruptedException e) {
                        e.printStackTrace();
                    }
                    LogUtils.i(TAG, "setMiarcastState: now connectLanServer with cached instance="+pendingInstance);
                    //Libp2p_clipboard.workerConnectLanServer(pendingInstance);
                    pendingInstance = null;
                }
            }).start();
        }
    }

}
