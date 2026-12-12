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

/** Ephemeral advisory chat. No tools, no automatic stock writes, no key in the APK. */
public final class AiChatActivity extends SessionActivity {
    private AiChatModel model;
    private LinearLayout messages;
    private TextView error;
    private Ui.Field input;
    private MaterialButton send,clear;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);if(!client.session.loggedIn())return;
        model=new ViewModelProvider(this).get(AiChatModel.class);
        LinearLayout root=Ui.column(this);setContentView(root);Ui.insets(root);
        root.addView(Ui.toolbar(this,"Chat với AI",true));
        LinearLayout body=Ui.form(this,root);
        body.addView(Ui.text(this,"AI chỉ tư vấn, không thay đổi dữ liệu. Cần kiểm tra dị ứng và an toàn thực phẩm. Hội thoại không được lưu lâu dài.",14,false));
        clear=Ui.outline(this,"Xóa hội thoại",()->{model.history.clear();renderMessages();});body.addView(clear,Ui.match());
        messages=Ui.column(this);body.addView(messages);
        error=Ui.text(this,"",14,false);error.setTextColor(Ui.color(this,R.color.danger));body.addView(error);
        input=Ui.field(body,"Hỏi về món ăn, nguyên liệu, bảo quản…",android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE).value(model.draft);
        input.edit.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2000)});
        input.edit.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){model.draft=s.toString();}
            public void afterTextChanged(Editable s){}
        });
        send=Ui.button(this,"Gửi",this::send);body.addView(send,Ui.match());
        model.<ChatEnvelope>slot("chat").data().observe(this,result->{
            send.setEnabled(!result.loading);clear.setEnabled(!result.loading);input.edit.setEnabled(!result.loading);
            send.setText(result.loading?"AI đang trả lời…":"Gửi");
            if(result.error!=null){error.setText(result.error);model.pending=null;}
            if(!result.loading&&result.error==null&&result.data!=null&&model.handled!=result.version){
                model.handled=result.version;
                if(result.data.chat==null||result.data.chat.reply==null){error.setText("AI không trả lời đúng định dạng");return;}
                model.history.add(new AiChatModel.Message("user",model.pending));
                model.history.add(new AiChatModel.Message("assistant",result.data.chat.reply));
                while(model.history.size()>12)model.history.remove(0);
                model.pending=null;input.value("");error.setText("");renderMessages();
            }
        });
        renderMessages();
    }
    private void send(){
        RequestModel.State<?> state=model.slot("chat").value();if(state!=null&&state.loading)return;
        if(model.draft.trim().isEmpty()){error.setText("Nhập câu hỏi trước khi gửi");return;}
        if(!model.consented){
            new MaterialAlertDialogBuilder(this).setTitle("Gửi nội dung tới Gemini?")
                .setMessage("Tin nhắn, tối đa 12 tin gần nhất, nguyên liệu còn hạn trong tủ cá nhân và khẩu vị/dị ứng sẽ được gửi qua backend tới Gemini. Không gửi mật khẩu hoặc thông tin nhạy cảm.")
                .setNegativeButton("Hủy",null).setPositiveButton("Đồng ý",(d,w)->{model.consented=true;send();}).show();return;
        }
        JsonObject body=new JsonObject();model.pending=model.draft.trim();body.addProperty("message",model.pending);
        JsonArray history=new JsonArray();
        for(AiChatModel.Message message:model.history){
            JsonObject item=new JsonObject();item.addProperty("role",message.role);
            // Provider replies can exceed 2000 chars; only bounded context is sent next time.
            item.addProperty("content",message.content.substring(0,Math.min(message.content.length(),2000)));history.add(item);
        }
        body.add("history",history);error.setText("");model.run("chat",client.api().chat(body));
    }
    private void renderMessages(){
        messages.removeAllViews();
        for(AiChatModel.Message message:model.history){
            TextView view=Ui.text(this,("user".equals(message.role)?"Anh: ":"AI: ")+message.content,16,false);
            view.setTextIsSelectable(true);messages.addView(view);Ui.space(messages,12);
        }
    }
}
