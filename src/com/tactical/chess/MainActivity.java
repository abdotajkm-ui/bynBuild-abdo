package com.tactical.chess;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {

    private static final int REQ_PICK_AUDIO = 1001;
    private static final int REQ_PERMISSIONS = 1002;

    private enum GameMode {
        LOCAL_2P, AI_SOLO, WIFI, BLUETOOTH
    }

    private View menuLayout;
    private View gameLayout;
    private TextView tvStatus;
    private TextView tvConnectionInfo;
    private TextView tvNowPlaying;
    private Button btnMiniPlayPause;

    private ChessEngine engine;
    private ChessBoardView boardView;
    private WifiSocketManager wifiManager;
    private BluetoothManager btManager;
    private MusicManager musicManager;

    private GameMode currentMode = GameMode.LOCAL_2P;
    private ChessEngine.PieceColor myOnlineColor = ChessEngine.PieceColor.WHITE;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        menuLayout = findViewById(R.id.menuLayout);
        gameLayout = findViewById(R.id.gameLayout);
        tvStatus = (TextView) findViewById(R.id.tvStatus);
        tvConnectionInfo = (TextView) findViewById(R.id.tvConnectionInfo);
        tvNowPlaying = (TextView) findViewById(R.id.tvNowPlaying);
        btnMiniPlayPause = (Button) findViewById(R.id.btnMiniPlayPause);

        engine = new ChessEngine();
        boardView = new ChessBoardView(this, engine);
        FrameLayout container = (FrameLayout) findViewById(R.id.boardContainer);
        container.addView(boardView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        musicManager = new MusicManager(this);
        musicManager.setListener(new MusicManager.OnTrackChangedListener() {
            @Override
            public void onTrackChanged(String title, boolean isPlaying) {
                tvNowPlaying.setText(title);
                btnMiniPlayPause.setText(isPlaying ? "⏸" : "▶");
            }
        });

        setupManagers();
        setupListeners();
        requestNeededPermissions();
    }

    private void setupManagers() {
        wifiManager = new WifiSocketManager(new WifiSocketManager.Callback() {
            @Override
            public void onConnected(boolean isHost) {
                currentMode = GameMode.WIFI;
                myOnlineColor = isHost ? ChessEngine.PieceColor.WHITE : ChessEngine.PieceColor.BLACK;
                startGameScreen("متصل عبر الواي فاي (" + (isHost ? "أنت الأبيض" : "أنت الأسود") + ")",
                        !isHost, myOnlineColor);
            }

            @Override
            public void onMessageReceived(String message) {
                handleRemoteMessage(message);
            }

            @Override
            public void onDisconnected(String reason) {
                Toast.makeText(MainActivity.this, reason, Toast.LENGTH_LONG).show();
                tvConnectionInfo.setText(reason);
            }
        });

        btManager = new BluetoothManager(new BluetoothManager.Callback() {
            @Override
            public void onConnected(boolean isHost, String deviceName) {
                currentMode = GameMode.BLUETOOTH;
                myOnlineColor = isHost ? ChessEngine.PieceColor.WHITE : ChessEngine.PieceColor.BLACK;
                startGameScreen("بلوتوث متصل مع: " + deviceName + (isHost ? " (أنت الأبيض)" : " (أنت الأسود)"),
                        !isHost, myOnlineColor);
            }

            @Override
            public void onMessageReceived(String message) {
                handleRemoteMessage(message);
            }

            @Override
            public void onDisconnected(String reason) {
                Toast.makeText(MainActivity.this, reason, Toast.LENGTH_LONG).show();
                tvConnectionInfo.setText(reason);
            }
        });
    }

    private void setupListeners() {
        boardView.setOnMoveListener(new ChessBoardView.OnMoveListener() {
            @Override
            public void onMoveExecuted(int r1, int c1, int r2, int c2) {
                updateStatusText();
                if (currentMode == GameMode.WIFI) {
                    wifiManager.sendMessage("MOVE:" + r1 + "," + c1 + "," + r2 + "," + c2);
                } else if (currentMode == GameMode.BLUETOOTH) {
                    btManager.sendMessage("MOVE:" + r1 + "," + c1 + "," + r2 + "," + c2);
                } else if (currentMode == GameMode.AI_SOLO && !engine.isGameOver()
                        && engine.getCurrentTurn() == ChessEngine.PieceColor.BLACK) {
                    mainHandler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            ChessEngine.Move aiMove = engine.getBestAiMove(ChessEngine.PieceColor.BLACK);
                            if (aiMove != null) {
                                engine.makeMove(aiMove.fromRow, aiMove.fromCol, aiMove.toRow, aiMove.toCol);
                                boardView.invalidate();
                                updateStatusText();
                            }
                        }
                    }, 400);
                }
            }
        });

        findViewById(R.id.btnPlayLocal).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                currentMode = GameMode.LOCAL_2P;
                startGameScreen("وضع: لاعبان محلياً", false, null);
            }
        });

        findViewById(R.id.btnPlayAi).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                currentMode = GameMode.AI_SOLO;
                startGameScreen("وضع: ضد الذكاء الاصطناعي (أنت الأبيض)", false, ChessEngine.PieceColor.WHITE);
            }
        });

        findViewById(R.id.btnPlayWifi).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showWifiDialog();
            }
        });

        findViewById(R.id.btnPlayBluetooth).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showBluetoothDialog();
            }
        });

        findViewById(R.id.btnMusicMenu).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMusicPlaylistDialog();
            }
        });

        findViewById(R.id.btnPieceGuide).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("دليل أشكال القطع التكتيكية")
                        .setMessage("• الملك = طائرة مقاتلة ✈️\n"
                                + "• القلعتان = سفن حربية 🚢\n"
                                + "• الجنود = أسلحة هجومية 🔫\n"
                                + "• الوزير = تاج القيادة 👑\n"
                                + "• الفيل = صاروخ تكتيكي 🚀\n"
                                + "• الحصان = مدرعة الفارس 🛡️")
                        .setPositiveButton("حسناً", null)
                        .show();
            }
        });

        findViewById(R.id.btnBackMenu).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                wifiManager.stop();
                btManager.stop();
                gameLayout.setVisibility(View.GONE);
                menuLayout.setVisibility(View.VISIBLE);
            }
        });

        findViewById(R.id.btnRestart).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                engine.resetBoard();
                boardView.clearSelection();
                updateStatusText();
                if (currentMode == GameMode.WIFI) wifiManager.sendMessage("RESET");
                if (currentMode == GameMode.BLUETOOTH) btManager.sendMessage("RESET");
            }
        });

        btnMiniPlayPause.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                musicManager.togglePlayPause();
            }
        });

        findViewById(R.id.btnMiniNext).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                musicManager.next();
            }
        });

        findViewById(R.id.btnMiniPrev).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                musicManager.previous();
            }
        });

        findViewById(R.id.btnOpenMusicInGame).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMusicPlaylistDialog();
            }
        });
    }

    private void startGameScreen(String info, boolean flip, ChessEngine.PieceColor allowed) {
        engine.resetBoard();
        boardView.clearSelection();
        boardView.setBoardFlipped(flip);
        boardView.setAllowedColor(allowed);
        tvConnectionInfo.setText(info);
        updateStatusText();
        menuLayout.setVisibility(View.GONE);
        gameLayout.setVisibility(View.VISIBLE);
    }

    private void updateStatusText() {
        tvStatus.setText(engine.getStatusText());
    }

    private void handleRemoteMessage(String msg) {
        if (msg.startsWith("MOVE:")) {
            String[] parts = msg.substring(5).split(",");
            if (parts.length == 4) {
                int r1 = Integer.parseInt(parts[0]);
                int c1 = Integer.parseInt(parts[1]);
                int r2 = Integer.parseInt(parts[2]);
                int c2 = Integer.parseInt(parts[3]);
                engine.makeMove(r1, c1, r2, c2);
                boardView.invalidate();
                updateStatusText();
            }
        } else if (msg.equals("RESET")) {
            engine.resetBoard();
            boardView.clearSelection();
            updateStatusText();
            Toast.makeText(this, "تمت إعادة تشغيل اللعبة من الخصم", Toast.LENGTH_SHORT).show();
        }
    }

    // ==================== نافذة الواي فاي ====================
    private void showWifiDialog() {
        String myIp = WifiSocketManager.getLocalIpAddress(this);
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("اللعب عبر الواي فاي (Wi-Fi)");
        builder.setMessage("عنوان IP الخاص بك: " + myIp + "\nالمنفذ: " + WifiSocketManager.PORT);

        builder.setPositiveButton("إنشاء غرفة (Host)", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                Toast.makeText(MainActivity.this, "بانتظار انضمام اللاعب الآخر...", Toast.LENGTH_LONG).show();
                wifiManager.startHost();
            }
        });

        builder.setNegativeButton("انضمام لغرفة (Join)", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                final EditText input = new EditText(MainActivity.this);
                input.setHint("أدخل عنوان IP للمضيف (مثال: 192.168.1.5)");
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("الاتصال بالمضيف")
                        .setView(input)
                        .setPositiveButton("اتصال", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                wifiManager.connectToHost(input.getText().toString());
                            }
                        })
                        .setNegativeButton("إلغاء", null)
                        .show();
            }
        });
        builder.setNeutralButton("إغلاق", null);
        builder.show();
    }

    // ==================== نافذة البلوتوث ====================
    private void showBluetoothDialog() {
        BluetoothAdapter adapter = btManager.getAdapter();
        if (adapter == null) {
            Toast.makeText(this, "هذا الجهاز لا يدعم البلوتوث", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!adapter.isEnabled()) {
            Toast.makeText(this, "يرجى تفعيل البلوتوث أولاً من إعدادات الهاتف", Toast.LENGTH_LONG).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("اللعب عبر البلوتوث (Bluetooth)");
        builder.setMessage("اختر إنشاء غرفة أو الاتصال بجهاز مقترن:");

        builder.setPositiveButton("إنشاء غرفة (Host)", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                Toast.makeText(MainActivity.this, "بانتظار اتصال اللاعب عبر البلوتوث...", Toast.LENGTH_LONG).show();
                btManager.startHost();
            }
        });

        builder.setNegativeButton("اختر جهازاً مقترناً", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                showPairedDevicesDialog();
            }
        });
        builder.setNeutralButton("إغلاق", null);
        builder.show();
    }

    private void showPairedDevicesDialog() {
        try {
            Set<BluetoothDevice> paired = btManager.getAdapter().getBondedDevices();
            if (paired == null || paired.isEmpty()) {
                Toast.makeText(this, "لا توجد أجهزة مقترنة. قم بالاقتران من إعدادات البلوتوث أولاً.", Toast.LENGTH_LONG).show();
                return;
            }

            final List<BluetoothDevice> deviceList = new ArrayList<BluetoothDevice>(paired);
            List<String> names = new ArrayList<String>();
            for (BluetoothDevice d : deviceList) {
                names.add(d.getName() + " (" + d.getAddress() + ")");
            }

            ArrayAdapter<String> arrAdapter = new ArrayAdapter<String>(
                    this, android.R.layout.simple_list_item_1, names);
            new AlertDialog.Builder(this)
                    .setTitle("الأجهزة المقترنة")
                    .setAdapter(arrAdapter, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            Toast.makeText(MainActivity.this, "جاري الاتصال...", Toast.LENGTH_SHORT).show();
                            btManager.connectToDevice(deviceList.get(which));
                        }
                    })
                    .show();
        } catch (SecurityException se) {
            Toast.makeText(this, "يرجى منح صلاحية البلوتوث", Toast.LENGTH_SHORT).show();
        }
    }

    // ==================== قائمة الأغاني ====================
    private void showMusicPlaylistDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(24, 16, 24, 16);

        Button btnAdd = new Button(this);
        btnAdd.setText("+ إضافة أغنية من الهاتف");
        layout.addView(btnAdd);

        final ListView listView = new ListView(this);
        final List<String> titles = new ArrayList<String>();
        for (MusicManager.SongItem item : musicManager.getPlaylist()) {
            titles.add("🎵 " + item.title);
        }
        final ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_list_item_1, titles);
        listView.setAdapter(adapter);
        layout.addView(listView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 450));

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("قائمة الأغاني")
                .setView(layout)
                .setPositiveButton("تشغيل / إيقاف", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        musicManager.togglePlayPause();
                    }
                })
                .setNegativeButton("إغلاق", null)
                .create();

        btnAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                openAudioPicker();
            }
        });

        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                musicManager.playAt(position);
                Toast.makeText(MainActivity.this, "يتم تشغيل: " + musicManager.getCurrentTitle(), Toast.LENGTH_SHORT).show();
            }
        });

        listView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                musicManager.removeSong(position);
                titles.remove(position);
                adapter.notifyDataSetChanged();
                Toast.makeText(MainActivity.this, "تم حذف الأغنية من القائمة", Toast.LENGTH_SHORT).show();
                return true;
            }
        });

        dialog.show();
    }

    private void openAudioPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/*");
        startActivityForResult(intent, REQ_PICK_AUDIO);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_AUDIO && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                try {
                    getContentResolver().takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception ignored) {
                }
                musicManager.addSong(uri);
                Toast.makeText(this, "تمت إضافة الأغنية بنجاح", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void requestNeededPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            List<String> perms = new ArrayList<String>();
            if (Build.VERSION.SDK_INT >= 31) {
                if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    perms.add(Manifest.permission.BLUETOOTH_CONNECT);
                }
                if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                    perms.add(Manifest.permission.BLUETOOTH_SCAN);
                }
            }
            if (Build.VERSION.SDK_INT >= 33) {
                if (checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    perms.add(Manifest.permission.READ_MEDIA_AUDIO);
                }
            } else {
                if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                    perms.add(Manifest.permission.READ_EXTERNAL_STORAGE);
                }
            }
            if (!perms.isEmpty()) {
                requestPermissions(perms.toArray(new String[0]), REQ_PERMISSIONS);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        wifiManager.stop();
        btManager.stop();
        musicManager.stop();
    }
}
