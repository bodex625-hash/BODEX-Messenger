package com.bodex.messenger;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.content.SharedPreferences;
import org.json.JSONObject;
import org.json.JSONArray;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private static final String API = "https://bodex-messenger-api.bodex625.workers.dev";
    private static final int BG = 0xff0b0b0d, GOLD = 0xffd4af37, WHITE = 0xffffffff;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private LinearLayout root, body, messagesBox;
    private EditText user, pass, message;
    private TextView status;
    private ScrollView messageScroll;
    private boolean registering = false;
    private String myId = "";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("bodex", 0);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        if (prefs.contains("token")) checkSession(); else auth();
    }

    private TextView label(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        return t;
    }

    private void base(String heading) {
        root = new LinearLayout(this);
        root.setOrientation(1);
        root.setPadding(20, 18, 20, 12);
        root.setBackgroundColor(BG);
        ScrollView page = new ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(1);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        page.addView(body);
        root.addView(page, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView logo = label("BODEX", 32, GOLD);
        logo.setTypeface(null, Typeface.BOLD);
        logo.setGravity(Gravity.CENTER);
        body.addView(logo);
        TextView title = label(heading, 18, WHITE);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 8, 0, 18);
        body.addView(title);
        status = label("", 13, GOLD);
        status.setGravity(Gravity.CENTER);
        status.setPadding(4, 8, 4, 8);
        root.addView(status);
        setContentView(root);
    }

    private EditText field(String hint, boolean secret) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setTextColor(WHITE);
        e.setHintTextColor(0xff999999);
        e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GOLD));
        if (secret) e.setInputType(129);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, 6, 0, 6);
        body.addView(e, p);
        return e;
    }

    private void button(String text, Runnable action) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.BLACK);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GOLD));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, 4, 0, 4);
        body.addView(b, p);
        b.setOnClickListener(v -> action.run());
    }

    private void auth() {
        base(registering ? "إنشاء حساب جديد" : "تسجيل الدخول");
        user = field("اسم المستخدم (3 إلى 24 حرفاً)", false);
        pass = field("كلمة المرور (10 أحرف على الأقل)", true);
        button(registering ? "إنشاء الحساب" : "دخول", this::submitAuth);
        button(registering ? "العودة إلى تسجيل الدخول" : "إنشاء حساب جديد", () -> {
            registering = !registering;
            auth();
        });
    }

    private void submitAuth() {
        String username = user.getText().toString().trim();
        String password = pass.getText().toString();
        if (!username.matches("[A-Za-z0-9_.-]{3,24}")) {
            status.setText("اسم المستخدم يجب أن يكون 3–24 حرفاً إنجليزياً أو رقماً أو . _ -");
            return;
        }
        if (password.length() < 10 || password.length() > 128) {
            status.setText("كلمة المرور يجب أن تكون بين 10 و128 حرفاً");
            return;
        }
        JSONObject data = new JSONObject();
        try {
            data.put("username", username);
            data.put("password", password);
        } catch (Exception ignored) {}
        call(registering ? "/api/register" : "/api/login", "POST", data, null, result -> {
            String token = result.optString("token", "");
            if (token.isEmpty()) {
                status.setText(result.optString("error", "تعذر إتمام العملية"));
                return;
            }
            prefs.edit().putString("token", token).apply();
            checkSession();
        });
    }

    private void checkSession() {
        call("/api/me", "GET", null, token(), result -> {
            JSONObject u = result.optJSONObject("user");
            if (u == null || u.optString("role").equals("member") == false) {
                prefs.edit().remove("token").apply();
                registering = false;
                auth();
                status.setText("انتهت الجلسة أو الحساب غير مخصص للأعضاء");
                return;
            }
            myId = u.optString("id", "");
            chat();
        });
    }

    private String token() { return prefs.getString("token", ""); }

    private void chat() {
        base("رسائلك مع إدارة BODEX");
        messageScroll = new ScrollView(this);
        messagesBox = new LinearLayout(this);
        messagesBox.setOrientation(1);
        messageScroll.addView(messagesBox);
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(-1, 0, 1);
        listParams.setMargins(0, 4, 0, 10);
        body.addView(messageScroll, listParams);

        message = new EditText(this);
        message.setHint("اكتب رسالتك هنا...");
        message.setTextColor(WHITE);
        message.setHintTextColor(0xff999999);
        message.setMinLines(2);
        message.setMaxLines(4);
        message.setGravity(Gravity.TOP);
        message.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GOLD));
        body.addView(message, new LinearLayout.LayoutParams(-1, -2));

        button("إرسال الرسالة", this::sendMessage);
        button("تحديث المحادثة", this::loadMessages);
        button("تسجيل الخروج", () -> {
            prefs.edit().remove("token").apply();
            myId = "";
            registering = false;
            auth();
        });
        loadMessages();
    }

    private void sendMessage() {
        String text = message.getText().toString().trim();
        if (text.isEmpty()) { status.setText("اكتب الرسالة أولاً"); return; }
        if (text.length() > 10000) { status.setText("الحد الأقصى للرسالة 10000 حرف"); return; }
        JSONObject data = new JSONObject();
        try { data.put("body", text); } catch (Exception ignored) {}
        call("/api/member/message", "POST", data, token(), result -> {
            if (!result.optBoolean("ok", false)) {
                status.setText(result.optString("error", "لم يتم إرسال الرسالة"));
                return;
            }
            message.setText("");
            status.setText("تم إرسال الرسالة");
            loadMessages();
        });
    }

    private void loadMessages() {
        call("/api/member/messages", "GET", null, token(), result -> {
            JSONArray rows = result.optJSONArray("messages");
            if (rows == null) {
                status.setText(result.optString("error", "تعذر تحميل المحادثة"));
                return;
            }
            messagesBox.removeAllViews();
            if (rows.length() == 0) {
                TextView empty = label("لا توجد رسائل بعد. اكتب رسالتك للإدارة.", 14, 0xffb8b8b8);
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(8, 24, 8, 24);
                messagesBox.addView(empty);
            }
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.optJSONObject(i);
                if (row == null) continue;
                boolean mine = myId.equals(row.optString("sender_id"));
                LinearLayout bubble = new LinearLayout(this);
                bubble.setOrientation(1);
                bubble.setPadding(12, 9, 12, 9);
                bubble.setBackgroundColor(mine ? 0xff40351b : 0xff20242d);
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    (int)(getResources().getDisplayMetrics().widthPixels * 0.78f), -2);
                bp.gravity = mine ? Gravity.END : Gravity.START;
                bp.setMargins(2, 5, 2, 5);
                TextView who = label(mine ? "أنت" : "إدارة BODEX", 11, GOLD);
                TextView content = label(row.optString("body"), 15, WHITE);
                content.setPadding(0, 4, 0, 2);
                TextView date = label(row.optString("created_at"), 10, 0xffa9a9a9);
                bubble.addView(who);
                bubble.addView(content);
                bubble.addView(date);
                messagesBox.addView(bubble, bp);
            }
            status.setText("عدد الرسائل: " + rows.length());
            messageScroll.post(() -> messageScroll.fullScroll(View.FOCUS_DOWN));
        });
    }

    private interface Done { void run(JSONObject result); }

    private void call(String path, String method, JSONObject data, String authToken, Done done) {
        if (status != null) status.setText("جارٍ الاتصال...");
        io.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(API + path).openConnection();
                connection.setRequestMethod(method);
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setRequestProperty("Accept", "application/json");
                if (authToken != null && !authToken.isEmpty())
                    connection.setRequestProperty("Authorization", "Bearer " + authToken);
                if (data != null) {
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    try (OutputStream out = connection.getOutputStream()) {
                        out.write(data.toString().getBytes(StandardCharsets.UTF_8));
                    }
                }
                int code = connection.getResponseCode();
                InputStream stream = code < 400 ? connection.getInputStream() : connection.getErrorStream();
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int count;
                while ((count = stream.read(buffer)) != -1) output.write(buffer, 0, count);
                JSONObject result = new JSONObject(output.toString("UTF-8"));
                runOnUiThread(() -> done.run(result));
            } catch (Exception error) {
                runOnUiThread(() -> status.setText("تعذر الاتصال: " + error.getMessage()));
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }
}
