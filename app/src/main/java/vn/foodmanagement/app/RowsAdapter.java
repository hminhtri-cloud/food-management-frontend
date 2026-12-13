package vn.foodmanagement.app;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.button.MaterialButton;
import vn.foodmanagement.app.R;

public final class RowsAdapter extends ListAdapter<Row,RowsAdapter.Holder> {
    private boolean busy;
    public void setBusy(boolean value){if(busy!=value){busy=value;notifyItemRangeChanged(0,getItemCount());}}
    public RowsAdapter() {
        super(new DiffUtil.ItemCallback<Row>() {
            @Override public boolean areItemsTheSame(@NonNull Row a,@NonNull Row b) { return a.key.equals(b.key); }
            @Override public boolean areContentsTheSame(@NonNull Row a,@NonNull Row b) { return a.same(b); }
        });
        setStateRestorationPolicy(RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY);
    }
    @Override public int getItemViewType(int position){return getItem(position).compact?1:0;}
    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent,int type) {
        Context context=parent.getContext(); MaterialCardView card=new MaterialCardView(context);
        RecyclerView.LayoutParams params=new RecyclerView.LayoutParams(-1,-2); params.setMargins(Ui.dp(context,16),Ui.dp(context,6),Ui.dp(context,16),Ui.dp(context,6)); card.setLayoutParams(params);
        boolean compact=type==1;
        if(compact)params.setMargins(Ui.dp(context,16),0,Ui.dp(context,16),0);
        card.setRadius(compact?0:Ui.dp(context,16)); card.setCardElevation(0); card.setStrokeWidth(compact?0:Ui.dp(context,1)); card.setStrokeColor(Ui.color(context,R.color.line)); card.setCardBackgroundColor(Ui.color(context,compact?R.color.surface:R.color.card));
        LinearLayout body=Ui.column(context); body.setPadding(Ui.dp(context,compact?4:16),Ui.dp(context,compact?12:16),Ui.dp(context,compact?4:16),Ui.dp(context,12)); card.addView(body);
        ImageView image=new ImageView(context); image.setScaleType(ImageView.ScaleType.CENTER_CROP); image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); body.addView(image,new LinearLayout.LayoutParams(-1,Ui.dp(context,170)));
        TextView badge=Ui.text(context,"",12,true); badge.setPadding(0,Ui.dp(context,8),0,Ui.dp(context,6)); body.addView(badge);
         LinearLayout titleRow=Ui.row(context);body.addView(titleRow);
         com.google.android.material.checkbox.MaterialCheckBox checkbox=new com.google.android.material.checkbox.MaterialCheckBox(context);titleRow.addView(checkbox);
         TextView title=Ui.text(context,"",compact?16:19,true); titleRow.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView subtitle=Ui.text(context,"",compact?13:14,false); subtitle.setTextColor(Ui.color(context,R.color.muted)); subtitle.setPadding(0,Ui.dp(context,compact?3:8),0,Ui.dp(context,compact?3:8)); body.addView(subtitle);
        com.google.android.material.progressindicator.LinearProgressIndicator metric=new com.google.android.material.progressindicator.LinearProgressIndicator(context);metric.setMax(100);metric.setTrackThickness(Ui.dp(context,7));metric.setTrackColor(Ui.color(context,R.color.soft_green));metric.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);body.addView(metric,Ui.match());
        LinearLayout actions=Ui.column(context); body.addView(actions);
        if(compact){View divider=new View(context);divider.setBackgroundColor(Ui.color(context,R.color.line));body.addView(divider,new LinearLayout.LayoutParams(-1,Ui.dp(context,1)));}
         return new Holder(card,image,title,subtitle,badge,actions,metric,checkbox);
    }
    @Override public void onBindViewHolder(@NonNull Holder holder,int position) {
         Row row=getItem(position); holder.title.setText(row.title); holder.subtitle.setText(row.subtitle);
         holder.checkbox.setOnCheckedChangeListener(null);holder.checkbox.setVisibility(row.checked==null?View.GONE:View.VISIBLE);
         holder.checkbox.setChecked(Boolean.TRUE.equals(row.checked));holder.checkbox.setEnabled(!busy);
         holder.checkbox.setContentDescription("Đã lấy "+row.title);holder.checkbox.setTag("shopping-check:"+row.key);
         holder.checkbox.setOnCheckedChangeListener((button,checked)->{int p=holder.getBindingAdapterPosition();if(!busy&&p!=RecyclerView.NO_POSITION&&getItem(p).toggle!=null)getItem(p).toggle.run();});
        holder.subtitle.setVisibility(row.subtitle==null||row.subtitle.isEmpty()?View.GONE:View.VISIBLE);
        holder.badge.setText(row.badge); holder.badge.setVisibility(row.badge==null?View.GONE:View.VISIBLE);
        holder.badge.setTextColor(Ui.color(holder.itemView.getContext(),row.danger?R.color.danger:row.warning?R.color.amber:R.color.green));
        holder.metric.setVisibility(row.progress<0?View.GONE:View.VISIBLE);if(row.progress>=0)holder.metric.setProgressCompat(row.progress,false);
        holder.image.setVisibility(row.image==null?View.GONE:View.VISIBLE);
        if(row.image!=null) Glide.with(holder.image).load(row.image).placeholder(R.drawable.ic_meal).error(R.drawable.ic_meal).into(holder.image);
        else Glide.with(holder.image).clear(holder.image);
        holder.itemView.setOnClickListener(v->{int p=holder.getBindingAdapterPosition(); if(!busy&&p!=RecyclerView.NO_POSITION && getItem(p).tap!=null)getItem(p).tap.run();});
        holder.actions.removeAllViews();
        int visible=row.actions.size();
        for(int i=0;i<visible;i++) {
            final int index=i;
            MaterialButton button=Ui.outline(holder.itemView.getContext(),row.actions.get(i).title,()->{
                int p=holder.getBindingAdapterPosition(); if(p!=RecyclerView.NO_POSITION && index<getItem(p).actions.size())getItem(p).actions.get(index).run.run();
            });
            button.setEnabled(!busy);
            holder.actions.addView(button,Ui.match());
        }
    }
    public static class Holder extends RecyclerView.ViewHolder {
        final ImageView image; final TextView title,subtitle,badge; final LinearLayout actions;final com.google.android.material.progressindicator.LinearProgressIndicator metric;
         final com.google.android.material.checkbox.MaterialCheckBox checkbox;
         Holder(View root,ImageView image,TextView title,TextView subtitle,TextView badge,LinearLayout actions,com.google.android.material.progressindicator.LinearProgressIndicator metric,com.google.android.material.checkbox.MaterialCheckBox checkbox) { super(root);this.image=image;this.title=title;this.subtitle=subtitle;this.badge=badge;this.actions=actions;this.metric=metric;this.checkbox=checkbox; }
    }
}
