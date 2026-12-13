package vn.foodmanagement.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** Compose an entire day, keeping independent multi-selection for all four meals. */
public final class DayPlanActivity extends SessionActivity {
  private DayPlanModel model;
  private final Handler handler = new Handler(Looper.getMainLooper());
  private TextView error, summary, status;
  private MaterialButton dateButton, save, more, retry;
  private ProgressBar progress;
  private ChipGroup chosen;
  private HorizontalScrollView chosenScroll;
  private Choices adapter;
  private RecyclerView plannerList;
  private final List<MaterialButton> mealButtons = new ArrayList<>(),
      typeButtons = new ArrayList<>();
  private static final String[] MEALS = {"BREAKFAST", "LUNCH", "DINNER", "SNACK"};
  private boolean saving;

  public static void open(Activity activity, String day, String meal) {
    open(activity, day, meal, null);
  }

  public static void open(Activity activity, String day, String meal, Recipe recipe) {
    Intent intent =
        new Intent(activity, DayPlanActivity.class).putExtra("day", day).putExtra("meal", meal);
    if (recipe != null) intent.putExtra("recipe", new Gson().toJson(recipe));
    activity.startActivity(intent);
  }

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    if (!client.session.loggedIn()) return;
    model = new ViewModelProvider(this).get(DayPlanModel.class);
    if (!model.initialized) {
      model.initialized = true;
      try {
        model.day = Validation.date(getIntent().getStringExtra("day"), false);
      } catch (Exception ignored) {
        model.day = LocalDate.now().toString();
      }
      String meal = getIntent().getStringExtra("meal");
      for (String value : MEALS) if (value.equals(meal)) model.meal = value;
    }
    if (!model.loaded && getIntent().getStringExtra("recipe") != null) {
      Recipe preset = new Gson().fromJson(getIntent().getStringExtra("recipe"), Recipe.class);
      if (preset.cuisine != null) model.cuisine = preset.cuisine;
    }
    build();
    model
        .<DayPlan>slot("day")
        .data()
        .observe(
            this,
            result -> {
              if (result.error != null) {
                showError(result.error);
                update();
                return;
              }
              if (!result.loading && result.data != null && !model.loaded) {
                model.selected.clear();
                if (result.data.plans != null)
                  for (Plan item : result.data.plans)
                    model.selected.put(DayPlanModel.key(item), item);
                model.revision = result.data.revision;
                model.loaded = true;
                model.dirty = false;
                String raw = getIntent().getStringExtra("recipe");
                if (raw != null) {
                  Recipe recipe = new Gson().fromJson(raw, Recipe.class);
                  if (recipe.cuisine != null) model.cuisine = recipe.cuisine;
                  add(recipe);
                  getIntent().removeExtra("recipe");
                }
                loadCatalog(true);
              }
              update();
            });
    model
        .<Page<Recipe>>slot("catalog")
        .data()
        .observe(
            this,
            result -> {
              if (result.error != null) {
                if (model.page > 1) {
                  model.page--;
                  model.pages = Math.max(model.pages, model.page + 1);
                }
                showError(result.error);
                update();
                return;
              }
              if (!result.loading
                  && result.data != null
                  && model.catalogHandled != result.version) {
                model.catalogHandled = result.version;
                if (model.page == 1) model.catalog.clear();
                model.catalog.addAll(result.data.values());
                model.pages =
                    result.data.pagination == null ? 1 : result.data.pagination.totalPages;
                model.needs.clear();
                if (result.data.reservationNeeds != null)
                  model.needs.addAll(result.data.reservationNeeds);
              }
              update();
            });
    model
        .<DayPlan>slot("save")
        .data()
        .observe(
            this,
            result -> {
              saving = result.loading;
              if (result.error != null) {
                showError(result.error);
                update();
                return;
              }
              if (!result.loading && result.data != null && model.saveHandled != result.version) {
                model.saveHandled = result.version;
                model.dirty = false;
                app.changed();
                android.widget.Toast.makeText(
                        this,
                        "Đã lưu " + result.data.plans.size() + " món cho cả ngày",
                        android.widget.Toast.LENGTH_LONG)
                    .show();
                finish();
              }
              update();
            });
    getOnBackPressedDispatcher()
        .addCallback(
            this,
            new OnBackPressedCallback(true) {
              @Override
              public void handleOnBackPressed() {
                if (model.dirty)
                  Ui.confirm(
                      DayPlanActivity.this,
                      "Bỏ thay đổi chưa lưu?",
                      "Các lựa chọn cho cả ngày vẫn chưa được lưu.",
                      () -> finish());
                else finish();
              }
            });
    if (!model.loaded) loadDay();
    else if (model.catalog.isEmpty()) loadCatalog(true);
    else update();
  }

  private void build() {
    LinearLayout root = Ui.column(this);
    Ui.insets(root);
    setContentView(root);
    com.google.android.material.appbar.MaterialToolbar bar = Ui.toolbar(this, "Soạn ngày", true);
    root.addView(bar);
    bar.getMenu()
        .add("Xem cả ngày")
        .setShowAsActionFlags(android.view.MenuItem.SHOW_AS_ACTION_NEVER)
        .setOnMenuItemClickListener(
            item -> {
              preview();
              return true;
            });
    bar.getMenu()
        .add("Tải lại ngày")
        .setOnMenuItemClickListener(
            item -> {
              if (model.dirty)
                Ui.confirm(
                    this,
                    "Tải lại và bỏ bản đang soạn?",
                    "Thao tác này lấy thực đơn mới nhất từ server.",
                    this::reloadDay);
              else reloadDay();
              return true;
            });
    bar.getMenu()
        .add("Tải lại món")
        .setOnMenuItemClickListener(
            item -> {
              loadCatalog(true);
              return true;
            });
    bar.getMenu()
        .add("Nguyên liệu đã dành")
        .setOnMenuItemClickListener(
            item -> {
              ingredients();
              return true;
            });
    LinearLayout top = Ui.column(this);
    top.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
    dateButton = Ui.outline(this, "", this::chooseDate);
    top.addView(dateButton, Ui.match());
    LinearLayout advanced=Ui.column(this);advanced.setVisibility(View.GONE);
    bar.getMenu().add("Lọc món").setShowAsActionFlags(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM).setOnMenuItemClickListener(item->{advanced.setVisibility(advanced.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);if(plannerList!=null)plannerList.scrollToPosition(0);return true;});
    advanced.addView(
        Ui.cuisineTabs(
            this,
            model.cuisine,
            cuisine -> {
              model.cuisine = cuisine;
              loadCatalog(true);
            }));
    LinearLayout meals = Ui.row(this);
    String[] labels = {"Sáng", "Trưa", "Tối", "Phụ"};
    for (int i = 0; i < MEALS.length; i++) {
      String meal = MEALS[i];
      MaterialButton button =
          Ui.outline(
              this,
              labels[i],
              () -> {
                model.meal = meal;
                update();
                if (model.loaded) loadCatalog(true);
              });
      button.setTag("meal:" + meal);
      mealButtons.add(button);
      meals.addView(button, new LinearLayout.LayoutParams(0, -2, 1));
    }
    top.addView(meals);
    summary = Ui.text(this, "", 14, true);
    summary.setMaxLines(2);
    summary.setEllipsize(android.text.TextUtils.TruncateAt.END);
    summary.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 2));
    top.addView(summary);
    chosenScroll = new HorizontalScrollView(this);
    chosenScroll.setHorizontalScrollBarEnabled(false);
    chosen = new ChipGroup(this);
    chosen.setSingleLine(true);
    chosenScroll.addView(chosen);
    top.addView(chosenScroll, new LinearLayout.LayoutParams(-1, Ui.dp(this, 48)));
    HorizontalScrollView types = new HorizontalScrollView(this);
    types.setHorizontalScrollBarEnabled(false);
    LinearLayout filters = Ui.row(this);
    MaterialButton frequent=Ui.outline(this,"frequent".equals(model.sort)?"✓ Hay nấu":"Hay nấu",()->{});
    frequent.setOnClickListener(v->{model.sort="frequent".equals(model.sort)?"match":"frequent";frequent.setText("frequent".equals(model.sort)?"✓ Hay nấu":"Hay nấu");loadCatalog(true);});
    filters.addView(frequent);
    types.addView(filters);
    advanced.addView(types);
    for (int i = -1; i < DishTypes.CODES.length; i++) {
      String code = i < 0 ? null : DishTypes.CODES[i];
      MaterialButton button =
          Ui.outline(
              this,
              i < 0 ? "Tất cả" : DishTypes.LABELS[i],
              () -> {
                model.dishType = code;
                loadCatalog(true);
              });
      button.setTag(code == null ? "all" : code);
      typeButtons.add(button);
      filters.addView(button);
    }
    EditText search = new EditText(this);
    search.setHint("Tìm món để chọn nhiều món");
    search.setSingleLine(true);
    search.setText(model.query);
    top.addView(search, Ui.match());
    top.addView(advanced);
    search.addTextChangedListener(
        new TextWatcher() {
          public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

          public void afterTextChanged(Editable s) {}

          public void onTextChanged(CharSequence s, int a, int b, int c) {
            model.query = s.toString().trim();
            handler.removeCallbacksAndMessages(null);
            handler.postDelayed(() -> loadCatalog(true), 300);
          }
        });
    error = Ui.text(this, "", 14, false);
    error.setTextColor(Ui.color(this, R.color.danger));
    error.setVisibility(View.GONE);
    top.addView(error);
    retry = Ui.outline(this, "Thử tải lại", () -> {
      if (model.loaded) loadCatalog(true);
      else loadDay();
    });
    top.addView(retry, Ui.match());
    progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    progress.setIndeterminate(true);
    top.addView(progress, Ui.match());
    status = Ui.text(this, "", 13, false);
    status.setMaxLines(2);
    status.setEllipsize(android.text.TextUtils.TruncateAt.END);
    top.addView(status);
    RecyclerView list = new RecyclerView(this);
    plannerList=list;
    list.setLayoutManager(new LinearLayoutManager(this));
    adapter = new Choices();
    RecyclerView.Adapter<RecyclerView.ViewHolder> header=new RecyclerView.Adapter<RecyclerView.ViewHolder>(){
      public int getItemCount(){return 1;}
      public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent,int type){
        if(top.getParent()!=null)((ViewGroup)top.getParent()).removeView(top);
        top.setLayoutParams(new RecyclerView.LayoutParams(-1,-2));
        return new RecyclerView.ViewHolder(top){};
      }
      public void onBindViewHolder(RecyclerView.ViewHolder holder,int position){}
    };
    list.setAdapter(new androidx.recyclerview.widget.ConcatAdapter(header,adapter));
    list.setContentDescription("Danh sách món — cuộn để ẩn bộ lọc");
    root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
    LinearLayout bottom = Ui.column(this);
    bottom.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 8));
    root.addView(bottom);
    more = Ui.outline(this, "Tải thêm món", () -> loadCatalog(false));
    bottom.addView(more, Ui.match());
    save =
        Ui.button(
            this,
            "Lưu cả ngày",
            () -> {
              if (model.selected.isEmpty())
                Ui.confirm(
                    this,
                    "Lưu ngày không có món?",
                    "Các món đã lưu trong ngày này sẽ được xóa.",
                    this::submit);
              else submit();
            });
    save.setTag("save-day");
    bottom.addView(save, Ui.match());
  }

  private void loadDay() {
    error.setVisibility(View.GONE);
    model.run("day", client.api().dayPlan(model.day));
  }

  private void reloadDay() {
    if (saving) return;
    model.loaded = false;
    model.dirty = false;
    model.selected.clear();
    loadDay();
  }

  private void loadCatalog(boolean reset) {
    if (saving || !model.loaded) return;
    error.setVisibility(View.GONE);
    if (reset) model.page = 1;
    else model.page++;
    JsonObject command = draftCommand();
    command.addProperty("meal", model.meal);
    command.addProperty("search", model.query);
    command.addProperty("cuisine", model.cuisine);
    command.addProperty("sort",model.sort);
    if (model.dishType != null) command.addProperty("dishType", model.dishType);
    command.addProperty("page", model.page);
    command.addProperty("limit", 30);
    model.run("catalog", client.api().planningPreview(command));
  }

  private boolean loading(String key) {
    vn.foodmanagement.app.RequestModel.State<?> state = model.slot(key).value();
    return state != null && state.loading;
  }

  private void update() {
    if (adapter == null) return;
    dateButton.setText(Formats.date(model.day) + " · Đổi ngày");
    dateButton.setEnabled(!saving);
    save.setEnabled(model.loaded && !saving);
    save.setText(saving ? "Đang lưu…" : "Lưu cả ngày · " + model.selected.size() + " món");
    for (int i = 0; i < MEALS.length; i++) {
      MaterialButton button = mealButtons.get(i);
      boolean active = model.meal.equals(MEALS[i]);
      button.setEnabled(!saving);
      button.setStrokeWidth(Ui.dp(this, active ? 3 : 1));
      button.setBackgroundTintList(
          android.content.res.ColorStateList.valueOf(
              Ui.color(this, active ? R.color.green : R.color.surface)));
      button.setTextColor(active ? android.graphics.Color.WHITE : Ui.color(this, R.color.green));
    }
    for (MaterialButton button : typeButtons) {
      String code = button.getTag().equals("all") ? null : button.getTag().toString();
      button.setStrokeWidth(Ui.dp(this, java.util.Objects.equals(code, model.dishType) ? 3 : 1));
      button.setEnabled(!saving);
    }
    List<Plan> meal = new ArrayList<>();
    for (Plan plan : model.selected.values()) if (model.meal.equals(plan.meal)) meal.add(plan);
    summary.setText(DishTypes.meal(model.meal) + " · " + meal.size() + " món" + breakdown(meal));
    chosen.removeAllViews();
    if (meal.isEmpty()) {
      Chip help = new Chip(this);
      help.setText("Tích nhiều món bên dưới cho bữa này");
      chosen.addView(help);
    } else
      for (Plan plan : meal) {
        Chip chip = new Chip(this);
        chip.setText(
            plan.recipeName
                + " ×"
                + plan.servings
                + (plan.cookingSessionId == null ? "" : " · Đã nấu"));
        chip.setCloseIconVisible(true);
        chip.setEnabled(!saving);
        chip.setOnClickListener(v -> edit(plan));
        chip.setOnCloseIconClickListener(
            v -> {
              model.selected.remove(DayPlanModel.key(plan));
              model.dirty = true;
              update();
              loadCatalog(true);
            });
        chosen.addView(chip);
      }
    chosenScroll.getLayoutParams().height = Ui.dp(this, 48);
    chosenScroll.setVisibility(meal.isEmpty()?View.GONE:View.VISIBLE);
    summary.setVisibility(meal.isEmpty()?View.GONE:View.VISIBLE);
    chosenScroll.requestLayout();
    boolean fetching = loading("catalog") || loading("day");
    progress.setVisibility(fetching || saving ? View.VISIBLE : View.GONE);
    more.setVisibility(model.page < model.pages ? View.VISIBLE : View.GONE);
    more.setEnabled(!fetching && !saving);
    RequestModel.State<?> dayState = model.slot("day").value();
    RequestModel.State<?> catalogState = model.slot("catalog").value();
    boolean failed = dayState != null && dayState.error != null
        || catalogState != null && catalogState.error != null;
    retry.setVisibility(failed ? View.VISIBLE : View.GONE);
    retry.setEnabled(!fetching && !saving);
    status.setText(
        !model.loaded
            ? loading("day") ? "Đang tải thực đơn ngày…" : "Chưa tải được thực đơn. Anh có thể thử lại; chưa có thay đổi nào được lưu."
            : loading("catalog")
                ? "Đang tính nguyên liệu còn lại…"
                : model.catalog.isEmpty()
                    ? "Chưa có món trong nhóm này. Thử Tất cả hoặc nhóm khác."
                    : "Xếp theo % khớp giảm dần, đã trừ phần dành cho thực đơn. Chọn món chưa trừ"
                         + " kho thật.");
    status.setVisibility(!model.loaded||model.catalog.isEmpty()?View.VISIBLE:View.GONE);
    adapter.notifyDataSetChanged();
  }

  private String breakdown(List<Plan> plans) {
    StringBuilder value = new StringBuilder();
    for (String type : DishTypes.CODES) {
      int count = 0;
      for (Plan plan : plans) if (type.equals(plan.dishType)) count++;
      if (count > 0)
        value
            .append(" · ")
            .append(count)
            .append(' ')
            .append(DishTypes.label(type).toLowerCase(java.util.Locale.ROOT));
    }
    return value.toString();
  }

  private void add(Recipe recipe) {
    String key = DayPlanModel.key(model.meal, recipe.id);
    if (model.selected.containsKey(key)) return;
    Plan plan = new Plan();
    plan.recipeId = recipe.id;
    plan.recipeName = recipe.name;
    plan.dishType = recipe.dishType;
    plan.meal = model.meal;
    plan.plannedDate = model.day;
    plan.servings = Math.max(1, recipe.servings);
    model.selected.put(key, plan);
    model.dirty = true;
  }

  private void toggle(Recipe recipe) {
    if (!model.loaded || saving) return;
    String key = DayPlanModel.key(model.meal, recipe.id);
    if (model.selected.containsKey(key)) {
      model.selected.remove(key);
      model.dirty = true;
    } else {
      if (model.selected.size() >= 100) {
        showError("Tối đa 100 món trong một ngày");
        return;
      }
      add(recipe);
    }
    update();
    loadCatalog(true);
  }

  private void edit(Plan plan) {
    LinearLayout content = Ui.column(this);
    content.setPadding(24, 8, 24, 8);
    Ui.Field count =
        Ui.field(content, "Số phần cơ sở", android.text.InputType.TYPE_CLASS_NUMBER)
            .value(String.valueOf(plan.servings));
    count.help("Hệ số nhân định lượng công thức, không phải số người ăn.");
    Ui.Field note =
        Ui.field(
                content,
                "Ghi chú món",
                android.text.InputType.TYPE_CLASS_TEXT
                    | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE)
            .value(plan.note);
    androidx.appcompat.app.AlertDialog dialog =
        new MaterialAlertDialogBuilder(this)
            .setTitle(plan.recipeName)
            .setView(content)
            .setNegativeButton("Hủy", null)
            .setNeutralButton(
                "Bỏ món",
                (d, w) -> {
                  model.selected.remove(DayPlanModel.key(plan));
                  model.dirty = true;
                  update();
                })
            .setPositiveButton("Cập nhật", null)
            .create();
    dialog.setOnShowListener(
        ignored ->
            dialog
                .getButton(-1)
                .setOnClickListener(
                    view -> {
                      try {
                        plan.servings = Validation.integer(count.value(), 1, 100, "Số phần");
                        if (note.value().trim().length() > 1000)
                          throw new IllegalArgumentException("Ghi chú tối đa 1000 ký tự");
                        plan.note = note.value().trim().isEmpty() ? null : note.value().trim();
                        model.dirty = true;
                        dialog.dismiss();
                        update();
                      } catch (IllegalArgumentException failure) {
                        count.layout.setError(failure.getMessage());
                      }
                    }));
    dialog.setOnDismissListener(d -> loadCatalog(true));
    dialog.show();
  }

  private void preview() {
    StringBuilder text = new StringBuilder(Formats.date(model.day));
    for (String meal : MEALS) {
      List<Plan> entries = new ArrayList<>();
      for (Plan plan : model.selected.values()) if (meal.equals(plan.meal)) entries.add(plan);
      text.append("\n\n")
          .append(DishTypes.meal(meal))
          .append(" · ")
          .append(entries.size())
          .append(" món")
          .append(breakdown(entries));
      for (Plan plan : entries)
        text.append("\n• ")
            .append(plan.recipeName)
            .append(" ×")
            .append(plan.servings)
            .append(plan.note == null ? "" : " — " + plan.note);
    }
    Ui.info(this, "Xem trước cả ngày", text.toString());
  }

  private void chooseDate() {
    if (saving) return;
    MaterialDatePicker<Long> picker =
        MaterialDatePicker.Builder.datePicker()
            .setTitleText("Chọn ngày soạn thực đơn")
            .setSelection(
                LocalDate.parse(model.day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
            .build();
    picker.addOnPositiveButtonClickListener(
        time -> {
          String day = Instant.ofEpochMilli(time).atZone(ZoneOffset.UTC).toLocalDate().toString();
          if (day.equals(model.day)) return;
          Runnable change =
              () -> {
                model.day = day;
                reloadDay();
              };
          if (model.dirty)
            Ui.confirm(
                this,
                "Đổi ngày và bỏ thay đổi chưa lưu?",
                "Hãy lưu ngày hiện tại trước nếu muốn giữ các lựa chọn.",
                change);
          else change.run();
        });
    picker.show(getSupportFragmentManager(), "plan-day");
  }

  private JsonObject draftCommand() {
    JsonObject command = new JsonObject();
    command.addProperty("date", model.day);
    command.addProperty("revision", model.revision);
    JsonArray entries = new JsonArray();
    for (Plan plan : model.selected.values()) {
      JsonObject entry = new JsonObject();
      if (plan.id > 0) entry.addProperty("id", plan.id);
      if (plan.recipeId == null) entry.add("recipeId", JsonNull.INSTANCE);
      else entry.addProperty("recipeId", plan.recipeId);
      entry.addProperty("meal", plan.meal);
      entry.addProperty("servings", plan.servings);
      if (plan.note == null) entry.add("note", JsonNull.INSTANCE);
      else entry.addProperty("note", plan.note);
      entries.add(entry);
    }
    command.add("plans", entries);
    return command;
  }

  private void submit() {
    if (!model.loaded || saving) return;
    error.setVisibility(View.GONE);
    model.run("save", client.api().saveDayPlan(draftCommand()));
  }

  private void ingredients() {
    if (loading("catalog")) {
      Ui.info(this, "Đang tính giữ chỗ", "Chờ cập nhật nguyên liệu mới nhất rồi mở lại.");
      return;
    }
    StringBuilder text =
        new StringBuilder(
            "Giữ chỗ cho bản đang soạn và các thực đơn sắp tới. Chưa trừ kho thật.\n");
    for (ReservationNeed need : model.needs) {
      text.append('\n')
          .append(DishTypes.meal(need.meal))
          .append(" · ")
          .append(need.recipeName)
          .append('\n')
          .append(need.name);
      if (need.requiredQuantity == null)
        text.append(": nguồn chưa ghi lượng chính xác — ").append(need.measureText);
      else
        text.append(": đã dành ")
            .append(Validation.number(need.reservedQuantity))
            .append('/')
            .append(Validation.number(need.requiredQuantity))
            .append(' ')
            .append(need.unit);
      if (need.missingQuantity != null && need.missingQuantity > 0)
        text.append(" · Còn thiếu ")
            .append(Validation.number(need.missingQuantity))
            .append(' ')
            .append(need.unit);
      if (need.expiredQuantity > 0) text.append(" · Có lô hết hạn trước ngày nấu, không được tính");
      text.append('\n');
    }
    if (model.needs.isEmpty()) text.append("\nChưa có nguyên liệu được giữ chỗ trong ngày này.");
    Ui.info(this, "Nguyên liệu đã dành / còn thiếu", text.toString());
  }

  private void showError(String value) {
    error.setText(value);
    error.setVisibility(View.VISIBLE);
  }

  @Override
  protected void onDestroy() {
    handler.removeCallbacksAndMessages(null);
    super.onDestroy();
  }

  private final class Choices extends RecyclerView.Adapter<ChoiceHolder> {
    @Override
    public int getItemCount() {
      return model.catalog.size();
    }

    @Override
    public ChoiceHolder onCreateViewHolder(ViewGroup parent, int type) {
      LinearLayout row = Ui.row(parent.getContext());
      row.setPadding(
          Ui.dp(parent.getContext(), 16),
          Ui.dp(parent.getContext(), 6),
          Ui.dp(parent.getContext(), 16),
          Ui.dp(parent.getContext(), 6));
      MaterialCheckBox check = new MaterialCheckBox(parent.getContext());
      row.addView(check);
      LinearLayout labels = Ui.column(parent.getContext());
      TextView title = Ui.text(parent.getContext(), "", 16, true),
          detail = Ui.text(parent.getContext(), "", 13, false);
      labels.addView(title);
      labels.addView(detail);
      row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
      row.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
      return new ChoiceHolder(row, check, title, detail);
    }

    @Override
    public void onBindViewHolder(ChoiceHolder holder, int position) {
      Recipe recipe = model.catalog.get(position);
      holder.title.setText(recipe.name+(recipe.cookedCount>0?" · "+recipe.cookedCount+" lần":""));
      boolean selected = model.selected.containsKey(DayPlanModel.key(model.meal, recipe.id));
      holder.detail.setText(
          DishTypes.label(recipe.dishType)
              + " · Khớp "
              + recipe.matchPercentage
              + "%\n"
              + (selected ? "Đã chọn · " : "")
              + (recipe.canCook
                  ? "Đủ lượng"
                  : "UNSPECIFIED".equals(recipe.quantityCheckStatus)
                      ? "Có lượng cần xem nguồn"
                      : "Đủ " + recipe.quantityMatchPercentage + "% định lượng")
              + (recipe.reservedIngredientCount > 0 ? " · Có nguyên liệu đã dành" : "")
              + (Boolean.FALSE.equals(recipe.matchesPreferences)
                  ? " · Có nguyên liệu kiêng / dị ứng"
                  : ""));
      holder.check.setOnCheckedChangeListener(null);
      holder.check.setChecked(selected);
      holder.check.setContentDescription(
          "Chọn " + recipe.name + " cho " + DishTypes.meal(model.meal));
      holder.check.setEnabled(model.loaded && !saving);
      holder.check.setOnCheckedChangeListener((button, on) -> toggle(recipe));
      holder.itemView.setOnClickListener(view -> toggle(recipe));
    }
  }

  private static final class ChoiceHolder extends RecyclerView.ViewHolder {
    final MaterialCheckBox check;
    final TextView title, detail;

    ChoiceHolder(View row, MaterialCheckBox check, TextView title, TextView detail) {
      super(row);
      this.check = check;
      this.title = title;
      this.detail = detail;
    }
  }
}
