package com.tactical.chess;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.os.Handler;
import android.os.Looper;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.util.UUID;

public class BluetoothManager {

    public interface Callback {
        void onConnected(boolean isHost, String deviceName);
        void onMessageReceived(String message);
        void onDisconnected(String reason);
    }

    private static final String APP_NAME = "TacticalChessBT";
    private static final UUID MY_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    private final BluetoothAdapter adapter;
    private BluetoothServerSocket serverSocket;
    private BluetoothSocket socket;
    private PrintWriter out;
    private BufferedReader in;
    private volatile boolean running = false;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Callback callback;

    public BluetoothManager(Callback callback) {
        this.adapter = BluetoothAdapter.getDefaultAdapter();
        this.callback = callback;
    }

    public BluetoothAdapter getAdapter() {
        return adapter;
    }

    public void startHost() {
        stop();
        if (adapter == null) {
            notifyDisconnected("الجهاز لا يدعم البلوتوث");
            return;
        }
        running = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    serverSocket = adapter.listenUsingRfcommWithServiceRecord(APP_NAME, MY_UUID);
                    socket = serverSocket.accept();
                    if (socket != null) {
                        try { serverSocket.close(); } catch (Exception ignored) {}
                        setupStreams(true, socket.getRemoteDevice().getName());
                    }
                } catch (SecurityException se) {
                    notifyDisconnected("يرجى منح صلاحية البلوتوث أولاً");
                } catch (Exception e) {
                    if (running) notifyDisconnected("فشل انتظار اتصال البلوتوث");
                }
            }
        }).start();
    }

    public void connectToDevice(final BluetoothDevice device) {
        stop();
        running = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (adapter != null) adapter.cancelDiscovery();
                    socket = device.createRfcommSocketToServiceRecord(MY_UUID);
                    socket.connect();
                    setupStreams(false, device.getName());
                } catch (SecurityException se) {
                    notifyDisconnected("يرجى منح صلاحية البلوتوث أولاً");
                } catch (Exception e) {
                    if (running) notifyDisconnected("تعذر الاتصال بـ " + device.getName());
                }
            }
        }).start();
    }

    private void setupStreams(final boolean isHost, final String deviceName) throws Exception {
        out = new PrintWriter(socket.getOutputStream(), true);
        in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (callback != null) callback.onConnected(isHost, deviceName);
            }
        });

        String line;
        while (running && (line = in.readLine()) != null) {
            final String msg = line;
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    if (callback != null) callback.onMessageReceived(msg);
                }
            });
        }
        if (running) {
            notifyDisconnected("انقطع اتصال البلوتوث");
        }
    }

    public void sendMessage(final String msg) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (out != null) {
                        out.println(msg);
                        out.flush();
                    }
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    private void notifyDisconnected(final String reason) {
        running = false;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (callback != null) callback.onDisconnected(reason);
            }
        });
    }

    public void stop() {
        running = false;
        try { if (out != null) out.close(); } catch (Exception ignored) {}
        try { if (in != null) in.close(); } catch (Exception ignored) {}
        try { if (socket != null) socket.close(); } catch (Exception ignored) {}
        try { if (serverSocket != null) serverSocket.close(); } catch (Exception ignored) {}
        out = null;
        in = null;
        socket = null;
        serverSocket = null;
    }
}
