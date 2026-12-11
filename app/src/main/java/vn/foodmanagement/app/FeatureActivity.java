package vn.foodmanagement.app;

import vn.foodmanagement.app.SessionActivity;
import vn.foodmanagement.app.Ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.FrameLayout;
import vn.foodmanagement.app.R;

/** Common list-screen host. ScreenNavigator chooses a named Activity for known screens. */
public class FeatureActivity extends SessionActivity {
    protected String defaultScreen() { return "home"; }
    protected int layoutResource() { return R.layout.activity_feature; }
    public static void open(Activity activity,String screen) { open(activity,screen,0); }
    public static void open(Activity activity,String screen,long id) { activity.startActivity(new Intent(activity,ScreenNavigator.collection(screen)).putExtra("screen",screen).putExtra("id",id)); }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);if(!client.session.loggedIn())return;
        setContentView(layoutResource());Ui.insets(findViewById(R.id.main_content));
        String screen=getIntent().getStringExtra("screen");
        if(screen==null)screen=defaultScreen();
        if(state==null)getSupportFragmentManager().beginTransaction().replace(R.id.main_content,BaseCollectionFragment.create(screen,getIntent().getLongExtra("id",0))).commit();
    }
}
