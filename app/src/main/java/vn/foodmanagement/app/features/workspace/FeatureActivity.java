package vn.foodmanagement.app.features.workspace;

import vn.foodmanagement.app.core.ui.SessionActivity;
import vn.foodmanagement.app.core.ui.Ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.FrameLayout;
import vn.foodmanagement.app.R;

public final class FeatureActivity extends SessionActivity {
    public static void open(Activity activity,String screen) { open(activity,screen,0); }
    public static void open(Activity activity,String screen,long id) { activity.startActivity(new Intent(activity,FeatureActivity.class).putExtra("screen",screen).putExtra("id",id)); }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);if(!client.session.loggedIn())return;
        FrameLayout content=new FrameLayout(this);content.setId(R.id.main_content);Ui.insets(content);setContentView(content);
        if(state==null)getSupportFragmentManager().beginTransaction().replace(R.id.main_content,CollectionFragment.create(getIntent().getStringExtra("screen"),getIntent().getLongExtra("id",0))).commit();
    }
}
