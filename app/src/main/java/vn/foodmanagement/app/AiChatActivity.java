package vn.foodmanagement.app;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.View;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/** Persistent encrypted local conversation. No automatic stock writes or AI key in APK. */
public final class AiChatActivity extends SessionActivity {
    private AiChatModel model;
    private LinearLayout messages;
    private TextView error;
    private Ui.Field input;
    private MaterialButton send,clear;
    private ChatHistoryStore store;
    private android.widget.ScrollView conversation;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);if(!client.session.loggedIn())return;
        model=new ViewModelProvider(this).get(AiChatModel.class);
        LinearLayout root=Ui.column(this);setContentView(root);Ui.insets(root);
        com.google.android.material.appbar.MaterialToolbar bar=Ui.toolbar(this,"Hỏi Bếp",true);root.addView(bar);
        store=new ChatHistoryStore(this,client.session.userId());
        String loadError=null;
        if(!model.loaded){try{model.history.addAll(store.load());model.loaded=true;}catch(Exception e){loadError="Không đọc được lịch sử đã lưu. Anh có thể xóa lịch sử để bắt đầu lại.";}}
        clear=Ui.outline(this,"Xóa hội thoại",()->Ui.confirm(this,"Xóa hội thoại?","Chỉ xóa lịch sử của tài khoản này trên thiết bị.",()->{
            try{store.clear();model.history.clear();model.loaded=true;error.setText("");renderMessages();}catch(Exception e){error.setText("Không xóa được lịch sử. Thử lại.");}
        }));
        android.view.MenuItem clearItem=bar.getMenu().add("Xóa hội thoại").setOnMenuItemClickListener(item->{if(clear.isEnabled())clear.performClick();return true;});
        bar.getMenu().add("Về cuộc trò chuyện").setOnMenuItemClickListener(item->{Ui.info(this,"Hỏi Bếp","Lịch sử lưu mã hóa trên thiết bị, riêng từng tài khoản, tối đa 500 tin. Chỉ 12 tin gần nhất được gửi tới Gemini. AI chỉ tư vấn; kiểm tra dị ứng và an toàn thực phẩm.");return true;});
        conversation=new android.widget.ScrollView(this);conversation.setFillViewport(true);
        root.addView(conversation,new LinearLayout.LayoutParams(-1,0,1));
        messages=Ui.column(this);messages.setPadding(Ui.dp(this,16),Ui.dp(this,12),Ui.dp(this,16),Ui.dp(this,12));conversation.addView(messages);
        LinearLayout body=Ui.column(this);body.setPadding(Ui.dp(this,12),0,Ui.dp(this,12),Ui.dp(this,8));root.addView(body);
        error=Ui.text(this,"",13,false);error.setTextColor(Ui.color(this,R.color.danger));body.addView(error);if(loadError!=null)error.setText(loadError);
        LinearLayout composer=Ui.row(this);body.addView(composer);
        LinearLayout inputHost=Ui.column(this);composer.addView(inputHost,new LinearLayout.LayoutParams(0,-2,1));
        input=Ui.field(inputHost,"Hỏi về món ăn, nguyên liệu, bảo quản…",android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE).value(model.draft);
        input.edit.setMaxLines(4);
        input.edit.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2000)});
        input.edit.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){model.draft=s.toString();}
            public void afterTextChanged(Editable s){}
        });
        send=Ui.button(this,"Gửi",this::send);composer.addView(send,new LinearLayout.LayoutParams(-2,Ui.dp(this,56)));
        model.<ChatEnvelope>slot("chat").data().observe(this,result->{
            send.setEnabled(!result.loading);clear.setEnabled(!result.loading);input.edit.setEnabled(!result.loading);
            clearItem.setEnabled(!result.loading);
            send.setText(result.loading?"AI đang trả lời…":"Gửi");
            if(result.error!=null){error.setText(result.error);model.pending=null;renderMessages();}
            if(!result.loading&&result.error==null&&result.data!=null&&model.handled!=result.version){
                model.handled=result.version;
                if(result.data.chat==null||result.data.chat.reply==null){error.setText("AI không trả lời đúng định dạng");return;}
                model.history.add(new AiChatModel.Message("user",model.pending));
                model.history.add(new AiChatModel.Message("assistant",result.data.chat.reply));
                while(model.history.size()>500)model.history.remove(0);
                try{store.save(model.history);}catch(Exception e){error.setText("Tin nhắn hiện trên màn hình nhưng chưa lưu được. Anh hãy thử lại sau.");}
                model.pending=null;input.value("");renderMessages();
            }
        });
        renderMessages();
    }
    private void send(){
        if(!model.loaded){error.setText("Không đọc được lịch sử. Xóa lịch sử cũ trước khi gửi để tránh ghi đè.");return;}
        RequestModel.State<?> state=model.slot("chat").value();if(state!=null&&state.loading)return;
        if(model.draft.trim().isEmpty()){error.setText("Nhập câu hỏi trước khi gửi");return;}
        if(!model.consented){
            new MaterialAlertDialogBuilder(this).setTitle("Gửi nội dung tới Gemini?")
                .setMessage("Tin nhắn, tối đa 12 tin gần nhất, nguyên liệu còn hạn trong tủ cá nhân và khẩu vị/dị ứng sẽ được gửi qua backend tới Gemini. Không gửi mật khẩu hoặc thông tin nhạy cảm.")
                .setNegativeButton("Hủy",null).setPositiveButton("Đồng ý",(d,w)->{model.consented=true;send();}).show();return;
        }
        JsonObject body=new JsonObject();model.pending=model.draft.trim();body.addProperty("message",model.pending);
        JsonArray history=new JsonArray();
        for(AiChatModel.Message message:model.history.subList(Math.max(0,model.history.size()-12),model.history.size())){
            JsonObject item=new JsonObject();item.addProperty("role",message.role);
            // Provider replies can exceed 2000 chars; only bounded context is sent next time.
            item.addProperty("content",message.content.substring(0,Math.min(message.content.length(),2000)));history.add(item);
        }
        body.add("history",history);error.setText("");renderMessages();model.run("chat",client.api().chat(body));
    }
    private void renderMessages(){
        messages.removeAllViews();
        for(AiChatModel.Message message:model.history){
            bubble(message.role,message.content);
        }
        if(model.pending!=null)bubble("user",model.pending);
        if(model.history.isEmpty()&&model.pending==null)messages.addView(Ui.text(this,"Hôm nay anh muốn nấu gì?",16,false));
        conversation.post(()->conversation.fullScroll(View.FOCUS_DOWN));
    }
    private void bubble(String role,String content){
        boolean user="user".equals(role);
        LinearLayout line=Ui.row(this);line.setGravity(user?android.view.Gravity.END:android.view.Gravity.START);
        TextView view=Ui.text(this,(user?"Anh":"Bếp")+"\n"+content,16,false);view.setTag("chat-bubble:"+role);
        view.setTextIsSelectable(true);view.setMaxWidth((int)(getResources().getDisplayMetrics().widthPixels*0.8));
        view.setPadding(Ui.dp(this,14),Ui.dp(this,10),Ui.dp(this,14),Ui.dp(this,10));
        android.graphics.drawable.GradientDrawable background=new android.graphics.drawable.GradientDrawable();background.setCornerRadius(Ui.dp(this,16));background.setColor(Ui.color(this,user?R.color.soft_green:R.color.card));view.setBackground(background);
        line.addView(view);messages.addView(line);Ui.space(messages,12);
    }
}
