package com.bodex.messenger;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.*;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private static final String API="https://bodex-messenger-api.bodex625.workers.dev";
    private static final int BG=0xff0b0b0d, GOLD=0xffd4af37, WHITE=0xffffffff;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private LinearLayout root,body;
    private EditText user,pass,message;
    private TextView status;
    private boolean registering=false;

    public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("bodex",0);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);if(prefs.contains("token"))chat();else auth();}
    private TextView label(String s,int z,int c){TextView t=new TextView(this);t.setText(s);t.setTextSize(z);t.setTextColor(c);return t;}
    private void base(String heading){
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(22,24,22,16);root.setBackgroundColor(BG);
        ScrollView sc=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(1);body.setGravity(Gravity.CENTER_HORIZONTAL);sc.addView(body);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        TextView logo=label("BODEX",34,GOLD);logo.setTypeface(null,Typeface.BOLD);logo.setGravity(Gravity.CENTER);body.addView(logo);
        TextView h=label(heading,18,WHITE);h.setGravity(Gravity.CENTER);h.setPadding(0,10,0,22);body.addView(h);
        status=label("",13,GOLD);status.setGravity(Gravity.CENTER);root.addView(status);setContentView(root);
    }
    private EditText field(String hint,boolean secret){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setTextColor(WHITE);e.setHintTextColor(0xff999999);e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GOLD));if(secret)e.setInputType(129);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,8,0,8);body.addView(e,p);return e;}
    private void button(String s,Runnable run){Button b=new Button(this);b.setText(s);b.setTextColor(Color.BLACK);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GOLD));body.addView(b,new LinearLayout.LayoutParams(-1,-2));b.setOnClickListener(v->run.run());}
    private void auth(){base(registering?"إنشاء حساب":"تسجيل الدخول");user=field("اسم المستخدم أو البريد الإلكتروني",false);pass=field("كلمة المرور",true);button(registering?"إنشاء الحساب":"دخول",this::submitAuth);button(registering?"لدي حساب — دخول":"حساب جديد",()->{registering=!registering;auth();});}
    private void submitAuth(){
        String u=user.getText().toString().trim(),p=pass.getText().toString();if(u.isEmpty()||p.isEmpty()){status.setText("أدخل بيانات الحساب");return;}
        JSONObject j=new JSONObject();try{j.put("username",u);j.put("email",u);j.put("password",p);j.put("display_name",u);}catch(Exception ignored){}
        call(registering?"/api/register":"/api/login","POST",j,null,o->{String t=o.optString("token",o.optString("access_token",""));JSONObject d=o.optJSONObject("data");if(t.isEmpty()&&d!=null)t=d.optString("token",d.optString("access_token",""));if(t.isEmpty()){status.setText(o.optString("message",o.optString("error","تعذر تسجيل الدخول — يلزم مطابقة API")));return;}prefs.edit().putString("token",t).apply();chat();});
    }
    private void chat(){
        base("المراسلة مع الإدارة");message=field("اكتب رسالتك هنا",false);button("إرسال الرسالة",()->send());button("تحديث الرسائل",()->load());
        button("تسجيل الخروج",()->{prefs.edit().remove("token").apply();registering=false;auth();});load();
    }
    private void send(){String s=message.getText().toString().trim();if(s.isEmpty())return;JSONObject j=new JSONObject();try{j.put("message",s);j.put("content",s);j.put("text",s);}catch(Exception ignored){}call("/api/member/message","POST",j,prefs.getString("token",""),o->{message.setText("");status.setText("تم إرسال الطلب");load();});}
    private void load(){call("/api/member/messages","GET",null,prefs.getString("token",""),o->{TextView t=label(o.toString(),13,WHITE);t.setPadding(4,16,4,16);body.addView(t);});}
    interface Done{void run(JSONObject o);}
    private void call(String path,String method,JSONObject data,String token,Done done){
        status.setText("جارٍ الاتصال...");
        io.execute(()->{HttpURLConnection c=null;try{
            c=(HttpURLConnection)new URL(API+path).openConnection();c.setRequestMethod(method);c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setRequestProperty("Accept","application/json");
            if(token!=null&&!token.isEmpty())c.setRequestProperty("Authorization","Bearer "+token);
            if(data!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream os=c.getOutputStream()){os.write(data.toString().getBytes(StandardCharsets.UTF_8));}}
            InputStream in=c.getResponseCode()<400?c.getInputStream():c.getErrorStream();ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
            JSONObject result=new JSONObject(out.toString("UTF-8"));runOnUiThread(()->done.run(result));
        }catch(Exception e){runOnUiThread(()->status.setText("خطأ: "+e.getMessage()));}finally{if(c!=null)c.disconnect();}});
    }
    protected void onDestroy(){super.onDestroy();io.shutdown();}
}
