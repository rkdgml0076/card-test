package kr.ntmore.cardtest;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.cardemulation.CardEmulation;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Arrays;
import java.util.List;

public class MainActivity extends Activity {
    private EditText numberInput;
    private TextView expected;
    private TextView status;
    private TextView log;
    private NfcAdapter nfc;
    private CardEmulation emulation;
    private PendingIntent tagIntent;
    private boolean dispatching;
    private Button type43;
    private Button type54;
    private Button enableAid;
    private Button resetAid;
    private Button fingerprint;
    private CancellationSignal fingerCancel;
    private View loginPanel;
    private View mainPanel;
    private View expectedBlock;
    private View tagBlock;
    private EditText loginId;
    private EditText loginPassword;
    private TextView loginError;
    private TextView roleLabel;
    private int role;
    private boolean formatting;

    private final LogBus.Listener listener = new LogBus.Listener() {
        @Override
        public void onLine(final String line) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    showLog();
                    if (line != null && line.indexOf("RX ") >= 0) {
                        status.setText("리더 명령을 받았습니다. 아래 RX를 확인하세요.");
                    }
                }
            });
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        loginPanel = findViewById(R.id.loginPanel);
        mainPanel = findViewById(R.id.mainPanel);
        expectedBlock = findViewById(R.id.expectedBlock);
        tagBlock = findViewById(R.id.tagBlock);
        loginId = (EditText) findViewById(R.id.loginId);
        loginPassword = (EditText) findViewById(R.id.loginPassword);
        loginError = (TextView) findViewById(R.id.loginError);
        roleLabel = (TextView) findViewById(R.id.roleLabel);
        numberInput = (EditText) findViewById(R.id.number);
        expected = (TextView) findViewById(R.id.expected);
        status = (TextView) findViewById(R.id.status);
        log = (TextView) findViewById(R.id.log);
        role = auth().getInt("role", Accounts.NONE);

        CardStore.load(this);
        showStored();
        showLog();
        numberInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                applyNumberGroups(s);
            }
        });

        fingerprint = (Button) findViewById(R.id.fingerprint);
        ((Button) findViewById(R.id.login)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                login();
            }
        });
        fingerprint.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startFingerprint();
            }
        });
        ((Button) findViewById(R.id.logout)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                logout();
            }
        });
        ((Button) findViewById(R.id.save)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save(true);
            }
        });
        type43 = (Button) findViewById(R.id.type43);
        type54 = (Button) findViewById(R.id.type54);
        type43.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseType(0x43); // 43 캐시비 하드 코딩
            }
        });
        type54.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseType(0x54); // 54 티머니 하드 코딩
            }
        });
        resetAid = (Button) findViewById(R.id.resetAid);
        enableAid = (Button) findViewById(R.id.enableAid);
        resetAid.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setResponding(false);
            }
        });
        enableAid.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setResponding(true);
            }
        });
        int intentFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 31) {
            intentFlags |= PendingIntent.FLAG_MUTABLE;
        }
        tagIntent = PendingIntent.getActivity(
                this,
                0,
                new Intent(this, getClass()).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                intentFlags);
        ((Button) findViewById(R.id.clear)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                LogBus.clear(MainActivity.this);
                showLog();
            }
        });
        status.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (nfc != null && !nfc.isEnabled()) {
                    startActivity(new Intent(Settings.ACTION_NFC_SETTINGS));
                }
            }
        });

        nfc = NfcAdapter.getDefaultAdapter(this);
        if (nfc != null) {
            emulation = CardEmulation.getInstance(nfc);
        }
        showAccount();
        showTypeChoice();
        showRespondingChoice();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        LogBus.setListener(listener);
        CardStore.load(this);
        showStored();
        showLog();
        showAccount();
        showTypeChoice();
        showRespondingChoice();
        if (!loggedIn()) {
            return;
        }
        if (nfc == null) {
            status.setText("이 폰에는 NFC가 없습니다.");
            return;
        }
        if (!nfc.isEnabled()) {
            status.setText("NFC가 꺼져 있습니다. 이 글을 눌러 설정으로 이동하세요.");
            return;
        }
        if (role == Accounts.ADMIN) {
            startDispatch();
            consumeTag(getIntent());
        } else {
            stopDispatch();
        }
        if (!CardStore.responding()) {
            status.setText(kindLabel() + " 응답이 꺼져 있습니다. 이 앱은 번호를 돌려주지 않습니다.");
            return;
        }
        emulation.setPreferredService(this, serviceName());
        status.setText("응답 대기. 월렛을 끈 뒤 이 화면 그대로 리더에 대세요.");
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        consumeTag(intent);
    }

    @Override
    protected void onPause() {
        if (fingerCancel != null) {
            fingerCancel.cancel();
            fingerCancel = null;
        }
        stopDispatch();
        if (nfc != null) {
            nfc.disableReaderMode(this);
        }
        LogBus.setListener(null);
        if (emulation != null) {
            emulation.unsetPreferredService(this);
        }
        super.onPause();
    }

    private SharedPreferences auth() {
        return getSharedPreferences("auth", MODE_PRIVATE);
    }

    private boolean loggedIn() {
        return role == Accounts.ADMIN || role == Accounts.USER;
    }

    private void showAccount() {
        boolean in = loggedIn();
        loginPanel.setVisibility(in ? View.GONE : View.VISIBLE);
        mainPanel.setVisibility(in ? View.VISIBLE : View.GONE);
        int adminOnly = role == Accounts.ADMIN ? View.VISIBLE : View.GONE;
        expectedBlock.setVisibility(adminOnly);
        tagBlock.setVisibility(adminOnly);
        if (in) {
            roleLabel.setText(role == Accounts.ADMIN ? "관리자" : "사용자");
        }
        boolean canFingerprint = !in
                && auth().getInt("lastRole", Accounts.NONE) != Accounts.NONE
                && FingerLogin.available(this);
        fingerprint.setVisibility(canFingerprint ? View.VISIBLE : View.GONE);
    }

    private void login() {
        int next = Accounts.role(
                loginId.getText().toString().trim(),
                loginPassword.getText().toString());
        if (next == Accounts.NONE) {
            loginError.setText("아이디 또는 비밀번호가 다릅니다.");
            return;
        }
        enter(next);
    }

    private void startFingerprint() {
        fingerCancel = FingerLogin.start(this, new FingerLogin.Callback() {
            @Override
            public void onSuccess() {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        int last = auth().getInt("lastRole", Accounts.NONE);
                        if (last == Accounts.NONE) {
                            loginError.setText("먼저 아이디로 한 번 로그인하세요.");
                            return;
                        }
                        enter(last);
                    }
                });
            }

            @Override
            public void onError(final String message) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        loginError.setText(message);
                    }
                });
            }
        });
    }

    private void enter(int next) {
        role = next;
        auth().edit().putInt("role", role).putInt("lastRole", role).commit();
        loginError.setText("");
        loginPassword.setText("");
        showAccount();
        refresh();
    }

    private void logout() {
        stopDispatch();
        role = Accounts.NONE;
        auth().edit().putInt("role", Accounts.NONE).commit();
        loginPassword.setText("");
        loginError.setText("");
        showAccount();
        if (emulation != null) {
            emulation.unsetPreferredService(this);
        }
    }

    private void startDispatch() {
        if (nfc == null || !nfc.isEnabled() || dispatching) {
            return;
        }
        nfc.enableForegroundDispatch(this, tagIntent, null, null);
        dispatching = true;
    }

    private void stopDispatch() {
        if (nfc == null || !dispatching) {
            return;
        }
        nfc.disableForegroundDispatch(this);
        dispatching = false;
    }

    private void consumeTag(Intent intent) {
        if (intent == null || role != Accounts.ADMIN) {
            return;
        }
        String action = intent.getAction();
        if (!NfcAdapter.ACTION_TAG_DISCOVERED.equals(action)
                && !NfcAdapter.ACTION_TECH_DISCOVERED.equals(action)
                && !NfcAdapter.ACTION_NDEF_DISCOVERED.equals(action)) {
            return;
        }
        final Tag tag = readTagExtra(intent);
        intent.setAction(null);
        if (tag == null) {
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<String> lines = CardProbe.read(tag);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        for (int i = 0; i < lines.size(); i++) {
                            LogBus.add(MainActivity.this, lines.get(i));
                        }
                        status.setText("실물 카드 내용을 아래 로그에 적었습니다.");
                    }
                });
            }
        }).start();
    }

    private Tag readTagExtra(Intent intent) {
        if (Build.VERSION.SDK_INT >= 33) {
            return intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag.class);
        }
        return intent.getParcelableExtra(NfcAdapter.EXTRA_TAG);
    }

    private void applyNumberGroups(Editable s) {
        if (formatting) {
            return;
        }
        String grouped = Hex.group4(s.toString());
        if (grouped.equals(s.toString())) {
            return;
        }
        int hexBefore = hexCount(s.toString(), numberInput.getSelectionEnd());
        formatting = true;
        numberInput.setText(grouped);
        numberInput.setSelection(offsetForHex(grouped, hexBefore));
        formatting = false;
    }

    private int hexCount(String text, int end) {
        if (end < 0) {
            end = 0;
        }
        if (end > text.length()) {
            end = text.length();
        }
        int count = 0;
        for (int i = 0; i < end; i++) {
            if (text.charAt(i) != ' ') {
                count++;
            }
        }
        return count;
    }

    private int offsetForHex(String grouped, int count) {
        int seen = 0;
        for (int i = 0; i < grouped.length(); i++) {
            if (grouped.charAt(i) == ' ') {
                continue;
            }
            if (seen == count) {
                return i;
            }
            seen++;
        }
        return grouped.length();
    }

    private void showStored() {
        if (!numberInput.hasFocus()) {
            numberInput.setText(Hex.group4(Hex.format(CardStore.number())));
        }
        showExpected();
    }

    private void save(boolean toast) {
        byte[] cardNumber = Hex.parse8(numberInput.getText().toString());
        if (cardNumber == null) {
            if (toast) {
                Toast.makeText(this, "1111 2222 3333 4444처럼 16자리가 필요합니다.", Toast.LENGTH_SHORT).show();
            }
            showExpected();
            return;
        }
        CardStore.save(this, cardNumber);
        showExpected();
        if (toast) {
            Toast.makeText(this, CardStore.responding()
                    ? "이 번호로 응답합니다."
                    : "번호만 저장했습니다. 응답은 꺼져 있습니다.", Toast.LENGTH_SHORT).show();
        }
    }

    private void showExpected() {
        if (!CardStore.responding()) {
            expected.setTypeface(Typeface.DEFAULT);
            expected.setTextColor(0xFF757575);
            expected.setText("응답이 꺼져 있습니다.");
            return;
        }
        byte[] cardNumber = Hex.parse8(numberInput.getText().toString());
        if (cardNumber == null) {
            expected.setTypeface(Typeface.DEFAULT);
            expected.setTextColor(0xFF757575);
            expected.setText("번호를 확인하세요.");
            return;
        }
        expected.setTypeface(Typeface.MONOSPACE);
        expected.setTextColor(0xFF1565C0);
        expected.setText(Hex.format(CardProfile.hostFrame(cardNumber)));
    }

    private void setResponding(boolean enabled) {
        CardStore.setResponding(this, enabled);
        if (emulation != null) {
            emulation.unsetPreferredService(this);
            if (Build.VERSION.SDK_INT >= 30) {
                if (enabled) {
                    emulation.registerAidsForService(serviceName(), CardEmulation.CATEGORY_OTHER,
                            Arrays.asList("A0000004520001", "D4100000030001", "D4100000140001")); // 54 티머니, 43 캐시비 AID 하드 코딩
                } else {
                    emulation.removeAidsForService(serviceName(), CardEmulation.CATEGORY_OTHER);
                }
            }
            if (enabled && nfc != null && nfc.isEnabled()) {
                emulation.setPreferredService(this, serviceName());
            }
        }
        showExpected();
        showRespondingChoice();
        if (enabled) {
            status.setText(kindLabel() + " 응답을 켰습니다. 월렛 교통카드는 끄고 이 화면을 리더에 대세요.");
            Toast.makeText(this, kindLabel() + " 응답을 켰습니다.", Toast.LENGTH_SHORT).show();
        } else {
            status.setText(kindLabel() + " 응답이 꺼져 있습니다. 이 앱은 번호를 돌려주지 않습니다.");
            Toast.makeText(this, kindLabel() + " 응답을 껐습니다.", Toast.LENGTH_SHORT).show();
        }
    }

    private void chooseType(int type) {
        CardStore.setType(this, type);
        showTypeChoice();
        showExpected();
        Toast.makeText(this, kindLabel() + "로 응답합니다.", Toast.LENGTH_SHORT).show();
    }

    private void showTypeChoice() {
        boolean cashbee = CardStore.cashbee();
        type43.setTextColor(cashbee ? 0xFF1565C0 : 0xFF9E9E9E);
        type54.setTextColor(cashbee ? 0xFF9E9E9E : 0xFF1565C0);
    }

    private void showRespondingChoice() {
        boolean on = CardStore.responding();
        enableAid.setTextColor(on ? 0xFF1B8A3E : 0xFF9E9E9E);
        resetAid.setTextColor(on ? 0xFF9E9E9E : 0xFFD32F2F);
    }

    private String kindLabel() {
        return CardStore.cashbee() ? "43 캐시비" : "54 티머니"; // 화면 문구 하드 코딩
    }

    private ComponentName serviceName() {
        return new ComponentName(this, CardService.class);
    }

    private void showLog() {
        log.setText(LogBus.text());
    }
}
