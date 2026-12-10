package vn.foodmanagement.app.core.ui;

import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.foodmanagement.app.core.network.ApiClient;
import vn.foodmanagement.app.core.model.Models;

public final class Pickers {
    private Pickers() {}
    public static class Choice<T> {
        public final String label;
        public final T value;
        public Choice(String label,T value) { this.label=label;this.value=value; }
        @Override public String toString() { return label; }
    }
    public static <T> void show(AppCompatActivity activity,String title,Function<String,Call<Models.Page<T>>> source,Function<T,String> label,Consumer<T> chosen) {
        showPaged(activity,title,(query,page)->source.apply(query),label,chosen);
    }
    public static <T> void showPaged(AppCompatActivity activity,String title,java.util.function.BiFunction<String,Integer,Call<Models.Page<T>>> source,Function<T,String> label,Consumer<T> chosen) {
        LinearLayout body=Ui.column(activity);body.setPadding(Ui.dp(activity,20),0,Ui.dp(activity,20),Ui.dp(activity,8));
        EditText search=new EditText(activity);search.setHint("Gõ tên để tìm");search.setSingleLine(true);body.addView(search,Ui.match());
        ProgressBar progress=new ProgressBar(activity);body.addView(progress);
        TextView status=Ui.text(activity,"",13,false);body.addView(status);
        ListView list=new ListView(activity);body.addView(list,new LinearLayout.LayoutParams(-1,Ui.dp(activity,300)));
        ArrayAdapter<Choice<T>> adapter=new ArrayAdapter<>(activity,android.R.layout.simple_list_item_1,new ArrayList<>());list.setAdapter(adapter);
        int[] page={1};
        com.google.android.material.button.MaterialButton more=Ui.outline(activity,"Tải thêm kết quả",()->{});more.setVisibility(View.GONE);body.addView(more,Ui.match());
        AlertDialog dialog=new MaterialAlertDialogBuilder(activity).setTitle(title).setView(body).setNegativeButton("Đóng",null).create();
        final List<Call<Models.Page<T>>> running=new ArrayList<>();Handler handler=new Handler(Looper.getMainLooper());
        Runnable load=()->{
            for(Call<?> call:running)call.cancel();running.clear();progress.setVisibility(View.VISIBLE);status.setText("");
            Call<Models.Page<T>> call=source.apply(search.getText().toString().trim(),page[0]);running.add(call);more.setEnabled(false);
            call.enqueue(new Callback<Models.Page<T>>() {
                @Override public void onResponse(Call<Models.Page<T>> c,Response<Models.Page<T>> response) {
                    if(!dialog.isShowing() || c.isCanceled())return;progress.setVisibility(View.GONE);more.setEnabled(true);if(page[0]==1)adapter.clear();
                    if(response.isSuccessful() && response.body()!=null && response.body().hasList()) {
                        List<T> values=response.body().values();String needle=search.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);for(T item:values){String text=label.apply(item);if(!text.toLowerCase(java.util.Locale.ROOT).contains(needle))continue;adapter.add(new Choice<>(text,item));}
                        more.setVisibility(response.body().pagination!=null&&page[0]<response.body().pagination.totalPages?View.VISIBLE:View.GONE);
                        status.setText(adapter.isEmpty()?"Không tìm thấy kết quả":"Chạm để chọn · Gõ tên để thu hẹp kết quả");
                    }else {if(page[0]>1)page[0]--;status.setText(ApiClient.message(response));}
                }
                @Override public void onFailure(Call<Models.Page<T>> c,Throwable error) { if(dialog.isShowing()&&!c.isCanceled()){progress.setVisibility(View.GONE);more.setEnabled(true);if(page[0]>1)page[0]--;status.setText("Không tải được danh mục. Hãy thử nhập lại hoặc mở lại.");} }
            });
        };
        more.setOnClickListener(view->{page[0]++;load.run();});
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void afterTextChanged(Editable s){}public void onTextChanged(CharSequence s,int a,int b,int c){handler.removeCallbacksAndMessages(null);for(Call<?> call:running)call.cancel();page[0]=1;more.setVisibility(View.GONE);handler.postDelayed(load,300);}});
        list.setOnItemClickListener((parent,view,position,id)->{Choice<T> item=adapter.getItem(position);if(item!=null){chosen.accept(item.value);dialog.dismiss();}});
        dialog.setOnDismissListener(ignored->{handler.removeCallbacksAndMessages(null);for(Call<?> call:running)call.cancel();});dialog.show();load.run();
    }
}
