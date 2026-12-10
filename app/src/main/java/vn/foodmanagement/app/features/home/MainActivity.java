package vn.foodmanagement.app.features.home;

import vn.foodmanagement.app.core.ui.SessionActivity;
import vn.foodmanagement.app.core.ui.Ui;
import vn.foodmanagement.app.features.workspace.CollectionFragment;

import android.os.Bundle;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.Lifecycle;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import vn.foodmanagement.app.R;
import vn.foodmanagement.app.core.notifications.Notifications;

public final class MainActivity extends SessionActivity {
    private String current="home";
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);if(!client.session.loggedIn())return;
        LinearLayout root=Ui.column(this);Ui.insets(root);setContentView(root);
        FrameLayout content=new FrameLayout(this);content.setId(R.id.main_content);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        BottomNavigationView nav=new BottomNavigationView(this);nav.setLabelVisibilityMode(BottomNavigationView.LABEL_VISIBILITY_LABELED);
        nav.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.color(this,R.color.card)));
        nav.setItemActiveIndicatorColor(android.content.res.ColorStateList.valueOf(Ui.color(this,R.color.soft_green)));
        android.content.res.ColorStateList tint=new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{Ui.color(this,R.color.green),Ui.color(this,R.color.muted)});nav.setItemIconTintList(tint);nav.setItemTextColor(tint);
        // The root already applies system/IME padding. Avoid adding the navigation inset twice.
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(nav,(view,insets)->{view.setPadding(0,0,0,0);return insets;});
        if(client.session.admin()) {
            nav.getMenu().add(0,R.id.nav_home,0,"Thống kê").setIcon(R.drawable.ic_home);
            nav.getMenu().add(0,R.id.nav_fridge,1,"Danh mục").setIcon(R.drawable.ic_fridge);
            nav.getMenu().add(0,R.id.nav_recipes,2,"Công thức").setIcon(R.drawable.ic_meal);
            nav.getMenu().add(0,R.id.nav_plan,3,"Người dùng").setIcon(R.drawable.ic_account);
            nav.getMenu().add(0,R.id.nav_account,4,"Tài khoản").setIcon(R.drawable.ic_plan);
        } else {
            nav.getMenu().add(0,R.id.nav_home,0,R.string.home).setIcon(R.drawable.ic_home);
            nav.getMenu().add(0,R.id.nav_fridge,1,R.string.fridge).setIcon(R.drawable.ic_fridge);
            nav.getMenu().add(0,R.id.nav_recipes,2,R.string.recipes).setIcon(R.drawable.ic_meal);
            nav.getMenu().add(0,R.id.nav_plan,3,R.string.plan).setIcon(R.drawable.ic_plan);
            nav.getMenu().add(0,R.id.nav_account,4,R.string.account).setIcon(R.drawable.ic_account);
        }
        root.addView(nav);nav.setOnItemSelectedListener(item->{int id=item.getItemId();show(id==R.id.nav_home?"home":id==R.id.nav_fridge?"fridge":id==R.id.nav_recipes?"recipes":id==R.id.nav_plan?"plans":"account");return true;});
        String restored=state==null?(getIntent().getStringExtra("openScreen")==null?"home":getIntent().getStringExtra("openScreen")):state.getString("tab","home");int selected=restored.equals("fridge")?R.id.nav_fridge:restored.equals("recipes")?R.id.nav_recipes:restored.equals("plans")?R.id.nav_plan:restored.equals("account")?R.id.nav_account:R.id.nav_home;
        nav.setSelectedItemId(selected);Notifications.register(app);
    }
    private void show(String tab) {
        current=tab;String screen=tab;
        if(client.session.admin())screen=tab.equals("home")?"adminStats":tab.equals("fridge")?"adminCatalog":tab.equals("recipes")?"adminRecipes":tab.equals("plans")?"adminUsers":tab;
        FragmentTransaction transaction=getSupportFragmentManager().beginTransaction();
        for(Fragment fragment:getSupportFragmentManager().getFragments()) { transaction.hide(fragment);transaction.setMaxLifecycle(fragment,Lifecycle.State.STARTED); }
        Fragment target=getSupportFragmentManager().findFragmentByTag(screen);
        if(target==null){target=CollectionFragment.create(screen,0);transaction.add(R.id.main_content,target,screen);}else transaction.show(target);
        transaction.setMaxLifecycle(target,Lifecycle.State.RESUMED);transaction.commit();
    }
    @Override protected void onSaveInstanceState(Bundle state){state.putString("tab",current);super.onSaveInstanceState(state);}
}
