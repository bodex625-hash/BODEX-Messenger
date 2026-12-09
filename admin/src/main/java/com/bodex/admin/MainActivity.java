package com.bodex.admin;

import android.app.Activity;
import android.app.AlertDialog;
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
    private static final String API="https://bodex-messenger-api.bodex625.workers.dev";
    private static final int BG=0xff090a0d, GOLD=0xffd4af37, WHITE=0xffffffff;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private LinearLayout root,body,listBox,chatBox;
    private TextView status;
    private EditText username,password,reply;
    private String role="",myId="",selectedId="",selectedMemberId="",selectedMemberName="";
    private JSONArray conversations=new JSONArray(),admins=new JSONArray();

    @Override public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("bodex_admin",0);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);if(prefs.contains("token"))checkSession();else login();}
    private String token(){return prefs.getString("token","");}
    private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
    private void base(String heading){
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(16,12,16,10);root.setBackgroundColor(BG);
        ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(1);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        TextView logo=text("BODEX",30,GOLD);logo.setTypeface(null,Typeface.BOLD);logo.setGravity(Gravity.CENTER);body.addView(logo);
        TextView title=text(heading,17,WHITE);title.setGravity(Gravity.CENTER);title.setPadding(0,4,0,12);body.addView(title);
        status=text("",12,GOLD);status.setGravity(Gravity.CENTER);root.addView(status);setContentView(root);
    }
    private EditText field(String hint,boolean secret){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setTextColor(WHITE);e.setHintTextColor(0xff999999);e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GOLD));if(secret)e.setInputType(129);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,5,0,5);body.addView(e,p);return e;}
    private Button addButton(LinearLayout parent,String label,Runnable action){Button b=new Button(this);b.setText(label);b.setTextColor(Color.BLACK);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GOLD));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,3,0,3);parent.addView(b,p);b.setOnClickListener(v->action.run());return b;}
    private void button(String label,Runnable action){addButton(body,label,action);}
    private void login(){
        base("دخول الإدارة");username=field("اسم المستخدم الإداري",false);password=field("كلمة المرور",true);
        button("تسجيل الدخول",()->{
            JSONObject d=new JSONObject();try{d.put("username",username.getText().toString().trim());d.put("password",password.getText().toString());}catch(Exception ignored){}
            call("/api/login","POST",d,null,r->{String t=r.optString("token","");if(t.isEmpty()){status.setText(r.optString("error","تعذر تسجيل الدخول"));return;}prefs.edit().putString("token",t).apply();checkSession();});
        });
    }
    private void checkSession(){call("/api/me","GET",null,token(),r->{JSONObject u=r.optJSONObject("user");if(u==null){logout();return;}role=u.optString("role");myId=u.optString("id");if(!role.equals("admin")&&!role.equals("owner")){logout();login();status.setText("هذا الحساب ليس حساب إدارة");return;}home();});}
    private void home(){
        base(role.equals("owner")?"لوحة المالك":"لوحة الإدارة");
        TextView info=text("مرحباً "+(role.equals("owner")?"Owner":"Admin"),13,GOLD);info.setGravity(Gravity.CENTER);body.addView(info);
        button("تحديث المحادثات",this::loadConversations);
        if(role.equals("owner"))button("إدارة المدراء",this::manageAdmins);
        button("تسجيل الخروج",this::logout);
        TextView h=text("المحادثات",16,WHITE);h.setPadding(0,12,0,6);body.addView(h);
        listBox=new LinearLayout(this);listBox.setOrientation(1);body.addView(listBox);
        loadConversations();
    }
    private void loadConversations(){call("/api/admin/conversations","GET",null,token(),r->{JSONArray a=r.optJSONArray("conversations");if(a==null){status.setText(r.optString("error","تعذر تحميل المحادثات"));return;}conversations=a;listBox.removeAllViews();if(a.length()==0){listBox.addView(text("لا توجد محادثات مسندة حالياً",14,0xffbbbbbb));}for(int i=0;i<a.length();i++){JSONObject c=a.optJSONObject(i);if(c==null)continue;String id=c.optString("conversation_id"),member=c.optString("member_id"),name=c.optString("member_username","عضو");LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(10,8,10,8);card.setBackgroundColor(0xff1b1b1d);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,4,0,4);listBox.addView(card,p);TextView label=text(name+"\n"+c.optString("updated_at"),14,WHITE);card.addView(label);card.setOnClickListener(v->{selectedId=id;selectedMemberId=member;selectedMemberName=name;openChat();});}status.setText("المحادثات: "+a.length());});}
    private void openChat(){
        base("محادثة: "+selectedMemberName);
        button("رجوع للمحادثات",this::home);
        chatBox=new LinearLayout(this);chatBox.setOrientation(1);body.addView(chatBox);
        reply=new EditText(this);reply.setHint("اكتب رد الإدارة...");reply.setTextColor(WHITE);reply.setHintTextColor(0xff999999);reply.setMinLines(2);reply.setMaxLines(5);reply.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GOLD));body.addView(reply);
        button("إرسال الرد",()->{String msg=reply.getText().toString().trim();if(msg.isEmpty())return;JSONObject d=new JSONObject();try{d.put("conversationId",selectedId);d.put("body",msg);}catch(Exception ignored){}call("/api/admin/reply","POST",d,token(),r->{if(r.optBoolean("ok",false)){reply.setText("");loadChat();}else status.setText(r.optString("error","تعذر إرسال الرد"));});});
        button("تحديث الرسائل",this::loadChat);
        if(role.equals("owner")){button("تعيين المحادثة لمدير",this::assignConversation);button("حظر العضو",()->setMemberStatus("banned"));button("إلغاء الحظر / تفعيل العضو",()->setMemberStatus("active"));}
        loadChat();
    }
    private void loadChat(){try{call("/api/admin/messages?conversationId="+URLEncoder.encode(selectedId,"UTF-8"),"GET",null,token(),r->{JSONArray a=r.optJSONArray("messages");if(a==null){status.setText(r.optString("error","تعذر تحميل الرسائل"));return;}chatBox.removeAllViews();for(int i=0;i<a.length();i++){JSONObject m=a.optJSONObject(i);if(m==null)continue;boolean mine=myId.equals(m.optString("sender_id"));TextView bubble=text((mine?"الإدارة":"العضو")+"\n"+m.optString("body")+"\n"+m.optString("created_at"),14,WHITE);bubble.setPadding(10,8,10,8);bubble.setBackgroundColor(mine?0xff40351b:0xff20242d);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,4,0,4);chatBox.addView(bubble,p);}status.setText("الرسائل: "+a.length());});}catch(Exception ignored){}}
    private void setMemberStatus(String s){JSONObject d=new JSONObject();try{d.put("userId",selectedMemberId);d.put("status",s);}catch(Exception ignored){}call("/api/owner/user-status","POST",d,token(),r->status.setText(r.optBoolean("ok",false)?"تم تحديث حالة العضو":r.optString("error","تعذر التحديث")));}
    private void manageAdmins(){base("إدارة المدراء");button("رجوع",this::home);button("إضافة مدير جديد",this::createAdmin);LinearLayout box=new LinearLayout(this);box.setOrientation(1);body.addView(box);call("/api/owner/admins","GET",null,token(),r->{JSONArray a=r.optJSONArray("admins");if(a==null){status.setText(r.optString("error","تعذر تحميل المدراء"));return;}admins=a;box.removeAllViews();for(int i=0;i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x!=null)box.addView(text(x.optString("username")+" — "+x.optString("status"),15,WHITE));}status.setText("عدد المدراء: "+a.length());});}
    private void createAdmin(){LinearLayout form=new LinearLayout(this);form.setOrientation(1);EditText u=new EditText(this),p=new EditText(this);u.setHint("اسم المستخدم (3-24)");p.setHint("كلمة المرور (10 أحرف على الأقل)");p.setInputType(129);form.addView(u);form.addView(p);new AlertDialog.Builder(this).setTitle("إنشاء حساب مدير").setView(form).setNegativeButton("إلغاء",null).setPositiveButton("إنشاء",(d,w)->{JSONObject data=new JSONObject();try{data.put("username",u.getText().toString().trim());data.put("password",p.getText().toString());}catch(Exception ignored){}call("/api/owner/admins","POST",data,token(),r->{status.setText(r.optBoolean("ok",false)?"تم إنشاء المدير":r.optString("error","فشل إنشاء المدير"));manageAdmins();});}).show();}
    private void assignConversation(){call("/api/owner/admins","GET",null,token(),r->{JSONArray a=r.optJSONArray("admins");if(a==null||a.length()==0){status.setText("أنشئ مديراً أولاً");return;}admins=a;String[] names=new String[a.length()];for(int i=0;i<a.length();i++)names[i]=a.optJSONObject(i).optString("username");new AlertDialog.Builder(this).setTitle("اختر المدير").setItems(names,(d,which)->{String id=a.optJSONObject(which).optString("id");JSONObject data=new JSONObject();try{data.put("conversationId",selectedId);data.put("adminId",id);}catch(Exception ignored){}call("/api/owner/assign","POST",data,token(),x->{status.setText(x.optBoolean("ok",false)?"تم تعيين المحادثة":x.optString("error","فشل التعيين"));});}).show();});}
    private void logout(){prefs.edit().remove("token").apply();role="";selectedId="";login();}
    private interface Done{void run(JSONObject r);}
    private void call(String path,String method,JSONObject data,String auth,Done done){if(status!=null)status.setText("جارٍ الاتصال...");io.execute(()->{HttpURLConnection c=null;try{c=(HttpURLConnection)new URL(API+path).openConnection();c.setRequestMethod(method);c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setRequestProperty("Accept","application/json");if(auth!=null&&!auth.isEmpty())c.setRequestProperty("Authorization","Bearer "+auth);if(data!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");try(OutputStream o=c.getOutputStream()){o.write(data.toString().getBytes(StandardCharsets.UTF_8));}}int code=c.getResponseCode();InputStream in=code<400?c.getInputStream():c.getErrorStream();ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);JSONObject result=new JSONObject(out.toString("UTF-8"));runOnUiThread(()->done.run(result));}catch(Exception e){runOnUiThread(()->{if(status!=null)status.setText("تعذر الاتصال بالخادم: "+e.getMessage());});}finally{if(c!=null)c.disconnect();}});}
    @Override protected void onDestroy(){super.onDestroy();io.shutdown();}
}