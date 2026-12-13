package vn.foodmanagement.app;

import android.content.Context;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.function.Consumer;

public final class Ui {
  private Ui() {}

  /** XML owns the screen root; dynamic API-driven fields are added to this container. */
  public static LinearLayout screen(AppCompatActivity activity, int layout) {
    activity.setContentView(layout);
    LinearLayout root = activity.findViewById(R.id.screen_root);
    insets(root);
    return root;
  }

  public static int dp(Context c, int value) {
    return Math.round(c.getResources().getDisplayMetrics().density * value);
  }

  public static int color(Context c, int id) {
    return ContextCompat.getColor(c, id);
  }

  public static LinearLayout column(Context c) {
    LinearLayout view = new LinearLayout(c);
    view.setOrientation(LinearLayout.VERTICAL);
    return view;
  }

  public static LinearLayout row(Context c) {
    LinearLayout view = new LinearLayout(c);
    view.setOrientation(LinearLayout.HORIZONTAL);
    view.setGravity(Gravity.CENTER_VERTICAL);
    return view;
  }

  public static LinearLayout.LayoutParams match() {
    return new LinearLayout.LayoutParams(-1, -2);
  }

  public static void space(LinearLayout parent, int height) {
    View v = new View(parent.getContext());
    parent.addView(v, new LinearLayout.LayoutParams(1, dp(parent.getContext(), height)));
  }

  public static TextView text(Context c, String value, int size, boolean bold) {
    TextView view = new TextView(c);
    view.setText(value);
    view.setTextSize(size);
    view.setTextColor(color(c, R.color.ink));
    if (bold) view.setTypeface(null, Typeface.BOLD);
    view.setLineSpacing(dp(c, 3), 1f);
    return view;
  }

  public static MaterialButton button(Context c, String label, Runnable action) {
    MaterialButton view = new MaterialButton(c);
    view.setText(label);
    view.setAllCaps(false);
    view.setMinHeight(dp(c, 48));
    view.setOnClickListener(ignored -> action.run());
    return view;
  }

  public static MaterialButton outline(Context c, String label, Runnable action) {
    MaterialButton view =
        new MaterialButton(c, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
    view.setText(label);
    view.setAllCaps(false);
    view.setMinHeight(dp(c, 48));
    view.setOnClickListener(ignored -> action.run());
    return view;
  }

  public static MaterialToolbar toolbar(AppCompatActivity activity, String title, boolean back) {
    MaterialToolbar bar = new MaterialToolbar(activity);
    bar.setTitle(title);
    bar.setTitleTextColor(color(activity, R.color.ink));
    if (back) {
      bar.setNavigationIcon(R.drawable.ic_back);
      bar.setNavigationIconTint(color(activity, R.color.ink));
      bar.setNavigationContentDescription(R.string.back);
      bar.setNavigationOnClickListener(v -> activity.getOnBackPressedDispatcher().onBackPressed());
    }
    return bar;
  }

  public static void insets(View root) {
    root.setBackgroundColor(color(root.getContext(), R.color.surface));
    if (root.getContext() instanceof android.app.Activity) {
      android.app.Activity activity = (android.app.Activity) root.getContext();
      androidx.core.view.WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
      boolean light =
          (activity.getResources().getConfiguration().uiMode
                  & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
              != android.content.res.Configuration.UI_MODE_NIGHT_YES;
      View decor = activity.getWindow().getDecorView();
      androidx.core.view.WindowInsetsControllerCompat controller =
          androidx.core.view.WindowCompat.getInsetsController(activity.getWindow(), decor);
      controller.setAppearanceLightStatusBars(light);
      controller.setAppearanceLightNavigationBars(light);
    }
    ViewCompat.setOnApplyWindowInsetsListener(
        root,
        (view, insets) -> {
          Insets bars =
              insets.getInsets(
                  WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
          Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
          view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
          return insets;
        });
    ViewCompat.requestApplyInsets(root);
    // Forms can replace the content view after an async response. Such a newly
    // attached root must receive the window insets again, including 3-button navigation.
    root.post(
        () -> {
          WindowInsetsCompat current = ViewCompat.getRootWindowInsets(root);
          if (current != null) ViewCompat.dispatchApplyWindowInsets(root, current);
        });
  }

  public static LinearLayout form(AppCompatActivity activity, LinearLayout root) {
    ScrollView scroll = new ScrollView(activity);
    scroll.setFillViewport(true);
    FrameLayout frame = new FrameLayout(activity);
    LinearLayout body = column(activity);
    int width =
        Math.min(activity.getResources().getDisplayMetrics().widthPixels, dp(activity, 720));
    FrameLayout.LayoutParams params =
        new FrameLayout.LayoutParams(width, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
    body.setPadding(dp(activity, 20), dp(activity, 12), dp(activity, 20), dp(activity, 32));
    frame.addView(body, params);
    scroll.addView(frame);
    root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    return body;
  }

  public static class Field {
    public final TextInputLayout layout;
    public final TextInputEditText edit;

    public Field(TextInputLayout layout, TextInputEditText edit) {
      this.layout = layout;
      this.edit = edit;
    }

    Field(Context context, String label, int type) {
      layout = new TextInputLayout(context);
      layout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
      layout.setHint(label);
      edit = new TextInputEditText(layout.getContext());
      edit.setInputType(type);
      edit.setTextSize(16);
      edit.setMinHeight(dp(context, 56));
      edit.setSingleLine((type & InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0);
      layout.addView(edit, match());
      if ((type & InputType.TYPE_TEXT_VARIATION_PASSWORD) == InputType.TYPE_TEXT_VARIATION_PASSWORD)
        layout.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
    }

    public String value() {
      return edit.getText() == null ? "" : edit.getText().toString();
    }

    public Field value(String value) {
      edit.setText(value);
      return this;
    }

    public Field help(String helper) {
      layout.setHelperText(helper);
      return this;
    }
  }

  public static Field field(LinearLayout body, String label, int type) {
    Field field = new Field(body.getContext(), label, type);
    LinearLayout.LayoutParams params = match();
    params.bottomMargin = dp(body.getContext(), 14);
    body.addView(field.layout, params);
    return field;
  }

  public static Field date(
      LinearLayout body, String label, String value, boolean nullable, AppCompatActivity activity) {
    return date(
        body, field(body, label, InputType.TYPE_CLASS_TEXT), label, value, nullable, activity);
  }

  public static Field date(
      LinearLayout body,
      Field field,
      String label,
      String value,
      boolean nullable,
      AppCompatActivity activity) {
    if(nullable&&label.toLowerCase(java.util.Locale.ROOT).contains("hạn"))
      return expiry(body,field,value);
    field.value(value);
    field.edit.setKeyListener(null);
    field.edit.setOnClickListener(
        v -> {
          MaterialDatePicker.Builder<Long> builder =
              MaterialDatePicker.Builder.datePicker().setTitleText(label);
          try {
            builder.setSelection(
                LocalDate.parse(field.value())
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli());
          } catch (Exception ignored) {
          }
          MaterialDatePicker<Long> picker = builder.build();
          picker.addOnPositiveButtonClickListener(
              time ->
                  field.value(
                      Instant.ofEpochMilli(time).atZone(ZoneOffset.UTC).toLocalDate().toString()));
          picker.show(activity.getSupportFragmentManager(), "date");
        });
    if (nullable) {
      field.help("Để trống nếu không có hạn sử dụng");
      body.addView(outline(activity, "Bỏ hạn sử dụng", () -> field.value("")), match());
      space(body, 8);
    }
    return field;
  }

  public static Field expiry(LinearLayout body,Field field,String value){
    field.value(value);field.layout.setVisibility(View.GONE);
    Context context=body.getContext();
    LinearLayout row=row(context);body.addView(row,match());
    MaterialButton label=outline(context,"",()->{});
    Runnable render=()->{
      String text="Chưa đặt hạn dùng";
      try{long days=java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(),LocalDate.parse(field.value()));text=days==0?"Hết hạn hôm nay":days>0?"Còn "+days+" ngày":"Đã quá hạn "+(-days)+" ngày";}catch(Exception ignored){}
      label.setText(text);label.setContentDescription("Hạn dùng: "+text);
    };
    Consumer<Integer> change=step->{
      LocalDate next=LocalDate.now();
      try{next=LocalDate.parse(field.value());}catch(Exception ignored){}
      next=next.plusDays(step);if(next.isBefore(LocalDate.now()))next=LocalDate.now();
      field.value(next.toString());render.run();
    };
    MaterialButton minus=outline(context,"−",()->change.accept(-1));minus.setContentDescription("Giảm hạn dùng một ngày");
    MaterialButton plus=outline(context,"+",()->change.accept(1));plus.setContentDescription("Tăng hạn dùng một ngày");
    row.addView(minus,new LinearLayout.LayoutParams(dp(context,56),dp(context,52)));
    row.addView(label,new LinearLayout.LayoutParams(0,dp(context,52),1));
    row.addView(plus,new LinearLayout.LayoutParams(dp(context,56),dp(context,52)));
    label.setOnClickListener(v->new MaterialAlertDialogBuilder(context).setTitle("Dùng trong bao lâu?")
      .setItems(new String[]{"Không đặt hạn","Hôm nay","1 ngày","2 ngày","3 ngày","7 ngày"},(dialog,index)->{
        field.value(index==0?"":LocalDate.now().plusDays(new int[]{0,0,1,2,3,7}[index]).toString());render.run();
      }).show());
    render.run();return field;
  }

  public static void choose(
      AppCompatActivity activity,
      String title,
      String[] labels,
      int current,
      Consumer<Integer> chosen) {
    new MaterialAlertDialogBuilder(activity)
        .setTitle(title)
        .setSingleChoiceItems(
            labels,
            current,
            (dialog, index) -> {
              dialog.dismiss();
              chosen.accept(index);
            })
        .setNegativeButton("Đóng", null)
        .show();
  }

  public static LinearLayout cuisineTabs(
      Context context, String selected, Consumer<String> changed) {
    LinearLayout row = row(context);
    String[] codes={Cuisines.VIETNAMESE,Cuisines.INTERNATIONAL};final String[] current={selected};
    MaterialButton button=outline(context,Cuisines.label(selected)+" ▾",()->{});
    button.setContentDescription("Chọn kiểu món");
    button.setOnClickListener(v->new MaterialAlertDialogBuilder(context).setTitle("Kiểu món")
        .setSingleChoiceItems(new String[]{Cuisines.label(codes[0]),Cuisines.label(codes[1])},codes[1].equals(current[0])?1:0,(dialog,index)->{
          current[0]=codes[index];button.setText(Cuisines.label(current[0])+" ▾");dialog.dismiss();changed.accept(current[0]);
        }).show());
    row.addView(button,new LinearLayout.LayoutParams(-2,-2));
    return row;
  }

  public static void search(com.google.android.material.appbar.MaterialToolbar toolbar,android.widget.EditText target){
    target.setVisibility(View.GONE);
    androidx.appcompat.widget.SearchView search=new androidx.appcompat.widget.SearchView(toolbar.getContext());
    search.setQueryHint(target.getHint());search.setMaxWidth(Integer.MAX_VALUE);
    android.view.MenuItem item=toolbar.getMenu().add("Tìm kiếm").setIcon(android.R.drawable.ic_menu_search)
        .setShowAsActionFlags(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS|android.view.MenuItem.SHOW_AS_ACTION_COLLAPSE_ACTION_VIEW).setActionView(search);
    search.setOnQueryTextListener(new androidx.appcompat.widget.SearchView.OnQueryTextListener(){
      public boolean onQueryTextSubmit(String text){search.clearFocus();return true;}
      public boolean onQueryTextChange(String text){if(!text.equals(target.getText().toString()))target.setText(text);return true;}
    });
    if(target.length()>0){item.expandActionView();search.setQuery(target.getText(),false);}
  }
  public static View typeChecks(Context context,String selected,Consumer<String> changed){
    android.widget.HorizontalScrollView scroll=new android.widget.HorizontalScrollView(context);scroll.setHorizontalScrollBarEnabled(false);
    LinearLayout row=row(context);scroll.addView(row);
    java.util.List<com.google.android.material.checkbox.MaterialCheckBox> checks=new java.util.ArrayList<>();
    for(int index=-1;index<DishTypes.CODES.length;index++){
      String code=index<0?null:DishTypes.CODES[index];
      com.google.android.material.checkbox.MaterialCheckBox box=new com.google.android.material.checkbox.MaterialCheckBox(context);
      box.setText(index<0?"Tất cả":DishTypes.LABELS[index]);box.setTag(code==null?"all":code);
      box.setTextSize(12);box.setChecked(java.util.Objects.equals(code,selected));checks.add(box);row.addView(box);
      box.setOnClickListener(v->{String value=box.isChecked()?code:null;for(com.google.android.material.checkbox.MaterialCheckBox other:checks)other.setChecked(java.util.Objects.equals(value,"all".equals(other.getTag())?null:other.getTag()));changed.accept(value);});
    }
    return scroll;
  }

  public static void confirm(Context context, String title, String message, Runnable action) {
    new MaterialAlertDialogBuilder(context)
        .setTitle(title)
        .setMessage(message)
        .setNegativeButton("Hủy", null)
        .setPositiveButton("Xác nhận", (dialog, which) -> action.run())
        .show();
  }

  public static void info(Context context, String title, String message) {
    new MaterialAlertDialogBuilder(context)
        .setTitle(title)
        .setMessage(message)
        .setPositiveButton("Đóng", null)
        .show();
  }
}
