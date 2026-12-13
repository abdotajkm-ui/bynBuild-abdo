package com.tactical.chess;

import android.content.Context;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Collections;
import java.util.List;

public class WifiSocketManager {

    public interface Callback {
        void onConnected(boolean isHost);
        void onMessageReceived(String message);
        void onDisconnected(String reason);
    }

    public static final int PORT = 8989;
    private ServerSocket serverSocket;
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private volatile boolean running = false;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Callback callback;

    public WifiSocketManager(Callback callback) {
        this.callback = callback;
    }

    public void startHost() {
        stop();
        running = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    serverSocket = new ServerSocket(PORT);
                    socket = serverSocket.accept();
                    setupStreams(true);
                } catch (final Exception e) {
                    if (running) {
                        notifyDisconnected("فشل استضافة الواي فاي: " + e.getMessage());
                    }
                }
            }
        }).start();
    }

    public void connectToHost(final String ipAddress) {
        stop();
        running = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    socket = new Socket(ipAddress.trim(), PORT);
                    setupStreams(false);
                } catch (final Exception e) {
                    if (running) {
                        notifyDisconnected("تعذر الاتصال بـ " + ipAddress);
                    }
                }
            }
        }).start();
    }

    private void setupStreams(final boolean isHost) throws Exception {
        out = new PrintWriter(socket.getOutputStream(), true);
        in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (callback != null) callback.onConnected(isHost);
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
            notifyDisconnected("انقطع الاتصال باللاعب الآخر");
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

    public static String getLocalIpAddress(Context context) {
        try {
            WifiManager wm = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                WifiInfo wi = wm.getConnectionInfo();
                int ip = wi.getIpAddress();
                if (ip != 0) {
                    return String.format("%d.%d.%d.%d",
                            (ip & 0xff), (ip >> 8 & 0xff), (ip >> 16 & 0xff), (ip >> 24 & 0xff));
                }
            }
            List<NetworkInterface> interfaces = Collections.list(NetworkInterface.getNetworkInterfaces());
            for (NetworkInterface intf : interfaces) {
                for (InetAddress addr : Collections.list(intf.getInetAddresses())) {
                    if (!addr.isLoopbackAddress()) {
                        String sAddr = addr.getHostAddress();
                        if (sAddr != null && sAddr.indexOf(':') < 0) return sAddr;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return "غير معروف (تأكد من تفعيل Wi-Fi)";
    }
}
