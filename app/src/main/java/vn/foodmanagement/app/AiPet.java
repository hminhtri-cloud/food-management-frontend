package vn.foodmanagement.app;

import android.content.Intent;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.TextView;

/** In-app helper, not a system overlay; no overlay permission or background tracking. */
public final class AiPet {
    private AiPet(){}
    public static void attach(SessionActivity activity){
        if(activity.client.session.admin()||!(activity instanceof MainActivity||activity instanceof FridgeActivity||
            activity instanceof MealsActivity||activity instanceof PlanweekActivity||activity instanceof ShoppingListActivity))return;
        FrameLayout content=activity.findViewById(android.R.id.content);
        LinearLayout pet=Ui.column(activity);pet.setGravity(Gravity.CENTER);pet.setPadding(Ui.dp(activity,5),Ui.dp(activity,5),Ui.dp(activity,5),Ui.dp(activity,5));
        android.graphics.drawable.GradientDrawable background=new android.graphics.drawable.GradientDrawable();
        background.setColor(Ui.color(activity,R.color.card));background.setCornerRadius(Ui.dp(activity,18));background.setStroke(Ui.dp(activity,1),Ui.color(activity,R.color.line));pet.setBackground(background);
        pet.setElevation(Ui.dp(activity,3));
        ImageView image=new ImageView(activity);image.setImageResource(R.drawable.ic_ai_pet);pet.addView(image,new LinearLayout.LayoutParams(Ui.dp(activity,43),Ui.dp(activity,43)));
        TextView label=Ui.text(activity,"Hỏi Bếp",10,true);pet.addView(label);
        pet.setContentDescription("Hỏi Bếp — trợ lý AI");pet.setFocusable(true);pet.setClickable(true);
        pet.setOnClickListener(v->activity.startActivity(new Intent(activity,AiChatActivity.class)));
        FrameLayout.LayoutParams params=new FrameLayout.LayoutParams(Ui.dp(activity,63),Ui.dp(activity,70),Gravity.END|Gravity.BOTTOM);
        android.view.View navigation=activity.findViewById(R.id.bottom_navigation);
        params.rightMargin=Ui.dp(activity,15);params.bottomMargin=Ui.dp(activity,navigation!=null&&navigation.getVisibility()==android.view.View.VISIBLE?150:80);content.addView(pet,params);
        android.view.View list=activity.findViewById(R.id.rvItems);if(list!=null)list.setPadding(list.getPaddingLeft(),list.getPaddingTop(),list.getPaddingRight(),Math.max(list.getPaddingBottom(),Ui.dp(activity,90)));
    }
}
