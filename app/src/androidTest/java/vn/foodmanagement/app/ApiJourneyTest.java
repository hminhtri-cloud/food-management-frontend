package vn.foodmanagement.app;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import org.hamcrest.Matcher;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import retrofit2.Call;
import retrofit2.Response;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.UUID;
import vn.foodmanagement.app.ApiService;
import vn.foodmanagement.app.RetrofitClient;
import vn.foodmanagement.app.MainActivity;
import vn.foodmanagement.app.ScreenNavigation;
import vn.foodmanagement.app.RecipeDetailActivity;
import vn.foodmanagement.app.DayPlanActivity;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.*;

/** Opt-in: tools/integration.py creates disposable accounts and runs these tests locally. */
@RunWith(AndroidJUnit4.class)
public class ApiJourneyTest {
    private FoodApp app;
    private Bundle args;
    private long ingredientId,recipeId;
    @Before public void setup(){args=InstrumentationRegistry.getArguments();Assume.assumeTrue("1".equals(args.getString("e2e")));app=ApplicationProvider.getApplicationContext();ingredientId=Long.parseLong(args.getString("ingredientId"));recipeId=Long.parseLong(args.getString("recipeId"));}
    private JsonObject body(Object... pairs){JsonObject result=new JsonObject();for(int i=0;i<pairs.length;i+=2){String key=(String)pairs[i];Object value=pairs[i+1];if(value==null)result.add(key,JsonNull.INSTANCE);else if(value instanceof Number)result.addProperty(key,(Number)value);else if(value instanceof Boolean)result.addProperty(key,(Boolean)value);else result.addProperty(key,value.toString());}return result;}
    private <T>T ok(Call<T> call)throws Exception{Response<T> response=call.execute();assertTrue(RetrofitClient.message(response),response.isSuccessful());assertNotNull(response.body());return response.body();}
    private ApiService login(boolean admin)throws Exception{Auth auth=ok(app.client().publicApi(admin).login(body("identifier",args.getString(admin?"adminIdentifier":"identifier"),"password",args.getString("password"))));InstrumentationRegistry.getInstrumentation().runOnMainSync(()->app.client().session.login(auth,admin));return app.client().api();}
    @Test public void userDataJourneyUsesRealBackendAndNoDuplicateCooking()throws Exception{
        ApiService api=login(false);long batch=ok(api.addFridge(body("ingredientId",ingredientId,"quantity",0.75,"unit","kg","expiresAt",null))).ingredient.id;
        Envelope recipe=ok(api.recipe(recipeId,1));assertEquals(recipeId,recipe.recipe.id);assertTrue(recipe.recipe.canCook);assertTrue(recipe.recipe.ingredients.get(0).availableQuantity>=750);
        long shopping=ok(api.addShopping(body("ingredientId",ingredientId,"quantity",0.25,"unit","kg"))).item.id;
        Envelope moved=ok(api.move(shopping,body("expiresAt",null)));assertFalse(moved.alreadyMoved);assertTrue(ok(api.move(shopping,body())).alreadyMoved);
        Plan plan=ok(api.addPlan(body("recipeId",recipeId,"plannedDate",LocalDate.now().toString(),"meal","DINNER","servings",1))).plan;assertNotNull(plan);
        assertTrue(ok(api.plans(LocalDate.now().toString(),LocalDate.now().toString(),1,30)).values().stream().anyMatch(item->item.id==plan.id));
        String key=UUID.randomUUID().toString();Envelope cooked=ok(api.cook(key,body("recipeId",recipeId,"servings",1)));Envelope replay=ok(api.cook(key,body("recipeId",recipeId,"servings",1)));assertEquals(cooked.session.id,replay.session.id);assertTrue(replay.replayed);
        assertFalse(ok(api.cooking(cooked.session.id)).session.consumptions.isEmpty());
        ok(api.adjust(batch,UUID.randomUUID().toString(),body("quantity",0.1,"reason","SPOILED")));assertTrue(ok(api.waste(null,null)).discardEvents>=1);
        ok(api.review(recipeId,body("rating",5,"comment","Android integration")));assertTrue(ok(api.reviews(recipeId,1,20)).values().stream().anyMatch(review->review.isMine));
        assertTrue(ok(api.sessions()).values().stream().anyMatch(session->session.current));
        Bitmap bitmap=Bitmap.createBitmap(4,4,Bitmap.Config.ARGB_8888);ByteArrayOutputStream bytes=new ByteArrayOutputStream();bitmap.compress(Bitmap.CompressFormat.PNG,100,bytes);bitmap.recycle();
        Asset image=ok(api.upload(MultipartBody.Part.createFormData("image","test.png",RequestBody.create(bytes.toByteArray(),MediaType.get("image/png"))))).image;assertNotNull(image);
        ok(api.profile(body("avatarUrl",image.url)));assertEquals(image.url,ok(api.profile()).user.avatarUrl);assertEquals(409,api.deleteImage(image.id).execute().code());
        ok(api.profile(body("avatarUrl",null)));assertNull(ok(api.profile()).user.avatarUrl);ok(api.deleteImage(image.id));
        ok(api.deletePlan(plan.id));ok(api.deleteShopping(shopping));ok(api.deleteReview(recipeId));
    }
    @Test public void userCanAddDecimalFridgeItemThroughUIAndRotate()throws Exception{
        ApiService api=login(false);int before=ok(api.fridge(null,null)).values().size();
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            onView(isRoot()).perform(waitFor(withText(before+" nguyên liệu trong tủ")));
            screenshot("home");
            onView(withId(R.id.nav_fridge)).perform(click());onView(withContentDescription("More options")).perform(click());onView(withText("Nhập tay")).perform(click());
            onView(withText("Chọn nguyên liệu từ danh mục")).perform(scrollTo(),click());
            onView(withHint("Gõ tên để tìm")).perform(replaceText(args.getString("ingredientName")),closeSoftKeyboard());
            onView(isRoot()).perform(waitFor(withText(args.getString("ingredientName")+" · g")));
            onView(withText(args.getString("ingredientName")+" · g")).perform(click());
            onView(withId(R.id.form_quantity)).perform(scrollTo(),replaceText("0.50"),closeSoftKeyboard());onView(withId(R.id.form_unit)).perform(scrollTo(),replaceText("kg"),closeSoftKeyboard());
            onView(withText("Lưu thay đổi")).perform(scrollTo(),click());
            onView(isRoot()).perform(waitFor(withText("Tủ lạnh của bạn")));
            onView(isRoot()).perform(waitFor(withText(containsString("0.5 kg"))));
            screenshot("fridge");
            String recipeName=ok(api.recipe(recipeId,1)).recipe.name;
            onView(withId(R.id.nav_recipes)).perform(click());onView(withContentDescription("Tìm kiếm")).perform(click());onView(withId(androidx.appcompat.R.id.search_src_text)).perform(replaceText(recipeName),closeSoftKeyboard());
            onView(isRoot()).perform(new ViewAction(){public Matcher<View> getConstraints(){return isRoot();}public String getDescription(){return "Allow the 350 ms catalog search debounce to issue its request";}public void perform(UiController controller,View root){controller.loopMainThreadForAtLeast(500);}});
            onView(isRoot()).perform(new ViewAction(){public Matcher<View> getConstraints(){return isRoot();}public String getDescription(){return "Wait for catalog HTTP result";}public void perform(UiController controller,View root){long until=System.currentTimeMillis()+15000;do{View progress=root.findViewById(R.id.progressBar);if(progress!=null&&progress.getVisibility()==View.GONE)return;controller.loopMainThreadForAtLeast(50);}while(System.currentTimeMillis()<until);throw new AssertionError("Catalog is still loading");}});
            Matcher<View> selectedRecipe=allOf(withText(recipeName),isDisplayed(),not(isAssignableFrom(android.widget.EditText.class)));
            onView(isRoot()).perform(waitFor(selectedRecipe));onView(isRoot()).perform(reveal(selectedRecipe));onView(selectedRecipe).perform(click());
            onView(isRoot()).perform(new ViewAction(){public Matcher<View> getConstraints(){return isRoot();}public String getDescription(){return "Wait for recipe ingredients, including below the fold";}public void perform(UiController controller,View root){long until=System.currentTimeMillis()+15000;Matcher<View> ingredient=withText(containsString(args.getString("ingredientName")));do{if(exists(root,ingredient))return;controller.loopMainThreadForAtLeast(50);}while(System.currentTimeMillis()<until);throw new AssertionError("Recipe ingredient not loaded");}});
            onView(withText(containsString(args.getString("ingredientName")))).perform(scrollTo()).check(matches(isDisplayed()));
            androidx.test.espresso.Espresso.pressBack();
            onView(withId(R.id.nav_fridge)).perform(click());onView(isRoot()).perform(waitFor(withText("Tủ lạnh của bạn")));
            withVisibleActivity(activity->activity.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));
            boolean[] rotated={false};for(int i=0;i<40&&!rotated[0];i++){android.os.SystemClock.sleep(100);withVisibleActivity(activity->rotated[0]=activity.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE);}assertTrue("Device rotated",rotated[0]);
            withVisibleActivity(activity->activity.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));
            rotated[0]=false;for(int i=0;i<40&&!rotated[0];i++){android.os.SystemClock.sleep(100);withVisibleActivity(activity->rotated[0]=activity.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT);}assertTrue("Device returned to portrait",rotated[0]);
            recreateVisibleActivity();onView(isRoot()).perform(waitFor(withText("Tủ lạnh của bạn")));onView(withId(R.id.nav_account)).perform(click());
            onView(isRoot()).perform(waitFor(withText("Tài khoản")));
        }
        assertEquals(before+1,ok(api.fridge(null,null)).values().size());
    }
    @Test public void administratorCanManageCatalogAndOpenDashboard()throws Exception{
        ApiService previous=login(false);ApiService api=login(true);assertThrows(java.io.IOException.class,()->previous.profile().execute());String prefix=args.getString("namespace");Long category=null,region=null,ingredient=null,recipe=null;
        try{
            category=ok(api.addCatalog("ingredient-categories",body("name",prefix+"-admin"))).category.id;
            assertTrue(ok(api.adminNames("ingredient-categories",prefix,1,100)).values().stream().anyMatch(item->item.name.equals(prefix+"-admin")));
            region=ok(api.addCatalog("regions",body("name",prefix+"-admin"))).region.id;
            ingredient=ok(api.addCatalog("ingredients",body("name",prefix+"-admin","categoryId",category,"defaultUnit","g"))).ingredient.id;
            JsonObject command=body("name",prefix+"-admin","slug",prefix+"-admin","regionId",region,"sourceUrl","https://example.com/guide","imageUrl",null);JsonArray list=new JsonArray();list.add(body("ingredientId",ingredient,"quantity",1,"unit","g"));command.add("ingredients",list);
            recipe=ok(api.addRecipe(command)).recipe.id;assertEquals(1,ok(api.adminRecipe(recipe)).recipe.ingredients.size());ok(api.editRecipe(recipe,body("name",prefix+"-edited")));
            assertNotNull(ok(api.overview(null,null)).statistics);assertNotNull(ok(api.users(prefix,null,1,20)).values());
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                onView(isRoot()).perform(waitFor(withText("Tổng tài khoản (gồm đã xóa)")));
                screenshot("admin");
                onView(isRoot()).perform(waitFor(withText("Tổng quan quản trị")));onView(withId(R.id.nav_fridge)).perform(click());onView(isRoot()).perform(waitFor(withText("Quản lý danh mục")));recreateVisibleActivity();onView(isRoot()).perform(waitFor(withText("Quản lý danh mục")));
            }
        }finally{if(recipe!=null)api.deleteRecipe(recipe).execute();if(ingredient!=null)api.deleteCatalog("ingredients",ingredient).execute();if(region!=null)api.deleteCatalog("regions",region).execute();if(category!=null)api.deleteCatalog("ingredient-categories",category).execute();}
    }
    // Bottom navigation now launches independent Activities. Rotate/recreate the visible screen,
    // not the original MainActivity that ActivityScenario launched behind it.
    private static void withVisibleActivity(java.util.function.Consumer<android.app.Activity> action){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            java.util.Collection<android.app.Activity> activities=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED);
            assertFalse("A visible Activity is required",activities.isEmpty());
            action.accept(activities.iterator().next());
        });
    }
    private static void recreateVisibleActivity(){
        android.app.Activity[] previous={null};
        withVisibleActivity(activity->{previous[0]=activity;activity.recreate();});
        boolean[] recreated={false};
        for(int i=0;i<50&&!recreated[0];i++){
            android.os.SystemClock.sleep(100);
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                for(android.app.Activity activity:androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED))
                    if(activity!=previous[0]&&activity.getClass()==previous[0].getClass())recreated[0]=true;
            });
        }
        assertTrue("Visible Activity was recreated",recreated[0]);
    }
    @Test public void familyCanBeCreatedAndSharedFridgeEditedFromDirectory()throws Exception{
        ApiService api=login(false);String name=args.getString("namespace")+"-family";Long group=null;
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            onView(withText("Tất cả")).perform(click());onView(isRoot()).perform(reveal(withText("Mở Gia đình & tủ chung")));onView(withText("Mở Gia đình & tủ chung")).perform(click());
            onView(isRoot()).perform(waitFor(withText("Tạo gia đình")));onView(withText("Tạo gia đình")).perform(click());onView(withHint("Tên gia đình")).perform(replaceText(name),closeSoftKeyboard());onView(withText("Lưu thay đổi")).perform(scrollTo(),click());
            onView(isRoot()).perform(waitFor(withText(name)));group=ok(api.households()).values().stream().filter(item->name.equals(item.name)).findFirst().get().id;
            onView(withText("Tủ lạnh chung")).perform(click());onView(isRoot()).perform(waitFor(withText("Tủ lạnh gia đình")));onView(withText("Thêm")).perform(click());
            onView(withText("Chọn nguyên liệu từ danh mục")).perform(scrollTo(),click());onView(withHint("Gõ tên để tìm")).perform(replaceText(args.getString("ingredientName")),closeSoftKeyboard());onView(isRoot()).perform(waitFor(withText(args.getString("ingredientName")+" · g")));onView(withText(args.getString("ingredientName")+" · g")).perform(click());
            onView(withId(R.id.form_quantity)).perform(scrollTo(),replaceText("0.50"),closeSoftKeyboard());onView(withId(R.id.form_unit)).perform(scrollTo(),replaceText("kg"),closeSoftKeyboard());onView(withText("Lưu thay đổi")).perform(scrollTo(),click());onView(isRoot()).perform(waitFor(withText(containsString("0.5 kg"))));
            assertEquals(0.5,ok(api.householdFridge(group)).values().get(0).quantity,0);screenshot("family-fridge");
            androidx.test.espresso.Espresso.pressBack();onView(withText("Thành viên & quản lý")).perform(click());onView(isRoot()).perform(waitFor(withText("Tạo mã mời & chia sẻ")));onView(withText("Tạo mã mời & chia sẻ")).perform(click());onView(isRoot()).perform(waitFor(withText("Mã mời gia đình · 7 ngày")));onView(withText("Đóng")).perform(click());
        }finally{if(group!=null)api.deleteHousehold(group).execute();}
    }
    @Test public void purchasedItemsCanBeMovedInBulkWithActualDecimalThroughUI()throws Exception{
        ApiService api=login(false);Shopping item=ok(api.addShopping(body("ingredientId",ingredientId,"quantity",0.5,"unit","kg"))).item;ok(api.editShopping(item.id,body("purchased",true)));
        android.content.Intent intent=new android.content.Intent(app,ShoppingListActivity.class);
        try(ActivityScenario<ShoppingListActivity> scenario=ActivityScenario.launch(intent)){
            onView(isRoot()).perform(waitFor(withText("Đã mua đủ — thêm vào tủ")));onView(withContentDescription("More options")).perform(click());onView(withText("Chọn một vài mục")).perform(click());
            onView(isRoot()).perform(waitFor(withHint("Lượng thực tế (kg)")));onView(withHint("Lượng thực tế (kg)")).perform(scrollTo(),replaceText("0.45"),closeSoftKeyboard());onView(withText("Chuyển các mục đã chọn")).perform(scrollTo(),click());onView(isRoot()).perform(waitFor(withText("Danh sách mua sắm")));
            Shopping moved=ok(api.shopping("MOVED",args.getString("ingredientName"),1,100)).values().stream().filter(value->value.id==item.id).findFirst().get();assertEquals(0.45,moved.quantity,0);assertNotNull(moved.fridgeItemId);ok(api.deleteFridge(moved.fridgeItemId));
        }finally{api.deleteShopping(item.id).execute();}
    }
    @Test public void reminderScreenShowsExpiringStockAndWeeklyPlanOpensItsRecipe()throws Exception{
        ApiService api=login(false);Ingredient batch=ok(api.addFridge(body("ingredientId",ingredientId,"quantity",0.2,"unit","kg","expiresAt",LocalDate.now().plusDays(1).toString()))).ingredient;
        Plan plan=ok(api.addPlan(body("recipeId",recipeId,"plannedDate",LocalDate.now().toString(),"meal","LUNCH","servings",2))).plan;
        try{
            try(ActivityScenario<ExpiryReminderActivity> scenario=ActivityScenario.launch(new android.content.Intent(app,ExpiryReminderActivity.class))){onView(isRoot()).perform(waitFor(withText(containsString("Sắp hết hạn"))));onView(isRoot()).perform(reveal(withText("Sửa số lượng / hạn dùng")));onView(withText("Sửa số lượng / hạn dùng")).check(matches(isDisplayed()));screenshot("reminders");}
             try(ActivityScenario<PlanweekActivity> scenario=ActivityScenario.launch(new android.content.Intent(app,PlanweekActivity.class))){onView(isRoot()).perform(waitFor(withText(ok(api.recipe(recipeId,1)).recipe.name)));onView(withText(ok(api.recipe(recipeId,1)).recipe.name)).perform(click());onView(withText("Mở món / Nấu bữa này")).perform(click());onView(isRoot()).perform(waitFor(withText("2 phần cơ sở")));screenshot("planned-recipe");}
        }finally{api.deletePlan(plan.id).execute();api.deleteFridge(batch.id).execute();}
    }
    @Test public void editingMyReviewLoadsSavedStarsAndComment()throws Exception{
        ApiService api=login(false);String comment="Nội dung đánh giá cần giữ nguyên";ok(api.review(recipeId,body("rating",3,"comment",comment)));
        try(ActivityScenario<RecipeDetailActivity> scenario=ActivityScenario.launch(new android.content.Intent(app,RecipeDetailActivity.class).putExtra("id",recipeId))){
            onView(isRoot()).perform(waitFor(withText("Nguyên liệu")));
            screenshot("review-before-scroll");
            onView(withContentDescription("More options")).perform(click());
            onView(isRoot()).perform(waitFor(withText("Viết / sửa đánh giá của tôi")));
            screenshot("review-before-click");
            onView(withText("Viết / sửa đánh giá của tôi")).perform(click());
            onView(isRoot()).perform(waitFor(withText(comment)));
            onView(isAssignableFrom(android.widget.RatingBar.class)).check((view,error)->{if(error!=null)throw error;assertEquals(3,((android.widget.RatingBar)view).getRating(),0);});
            onView(withText("Xóa đánh giá của tôi")).check(matches(isDisplayed()));
        }finally{api.deleteReview(recipeId).execute();}
    }
    @Test public void wholeDayComposerKeepsFourLunchAndThreeDinnerDishesAcrossRotation()throws Exception{
        ApiService api=login(false);String day=LocalDate.now().plusDays(14).toString();String[] names=new com.google.gson.Gson().fromJson(args.getString("plannerRecipeNames"),String[].class);
        try(ActivityScenario<DayPlanActivity> scenario=ActivityScenario.launch(new android.content.Intent(app,DayPlanActivity.class).putExtra("day",day).putExtra("meal","LUNCH"))){
            onView(withContentDescription("Tìm kiếm")).perform(click());onView(withId(androidx.appcompat.R.id.search_src_text)).perform(replaceText("kiểm thử "+args.getString("namespace").substring(args.getString("namespace").length()-8)),closeSoftKeyboard());
            for(int index=0;index<4;index++)chooseDish(names[index],"Bữa trưa");
            onView(withContentDescription("More options")).perform(click());onView(withText("Lọc món")).perform(click());plannerTop();onView(withTagValue(is("SOUP"))).perform(scrollTo(),click());onView(isRoot()).perform(reveal(withContentDescription("Chọn "+names[2]+" cho Bữa trưa")));onView(withContentDescription("Chọn "+names[2]+" cho Bữa trưa")).check(matches(isChecked()));
            plannerTop();onView(withTagValue(is("all"))).perform(scrollTo(),click());
            plannerTop();onView(withTagValue(is("meal:DINNER"))).perform(click());
            for(int index=0;index<3;index++)chooseDish(names[index],"Bữa tối");
            scenario.recreate();onView(isRoot()).perform(waitFor(withText("Lưu cả ngày · 7 món")));onView(withContentDescription("More options")).perform(click());onView(withText("Xem cả ngày")).perform(click());onView(isRoot()).perform(waitFor(withText("Xem trước cả ngày")));screenshot("day-plan-preview");onView(withText("Đóng")).perform(click());screenshot("day-plan-composer");
            onView(withTagValue(is("save-day"))).perform(click());
            boolean saved=false;for(int attempt=0;attempt<30&&!saved;attempt++){saved=ok(api.dayPlan(day)).plans.size()==7;if(!saved)android.os.SystemClock.sleep(100);}assertTrue("All meals saved in one request",saved);
        }
        DayPlan saved=ok(api.dayPlan(day));assertEquals(7,saved.plans.size());assertEquals(4,saved.plans.stream().filter(plan->plan.meal.equals("LUNCH")).count());assertEquals(3,saved.plans.stream().filter(plan->plan.meal.equals("DINNER")).count());assertEquals(2,saved.plans.stream().filter(plan->plan.dishType.equals("SOUP")).count());
        JsonObject clear=body("date",day,"revision",saved.revision);clear.add("plans",new JsonArray());ok(api.saveDayPlan(clear));
    }
    @Test public void selectingDishReservesStockReranksNextMealAndCookingReleasesIt()throws Exception{
        ApiService api=login(false);for(Ingredient item:ok(api.fridge(null,null)).values())ok(api.deleteFridge(item.id));
        Ingredient batch=ok(api.addFridge(body("ingredientId",ingredientId,"quantity",500,"unit","g","expiresAt",LocalDate.now().plusDays(30).toString()))).ingredient;
        String day=LocalDate.now().plusDays(15).toString(),name=ok(api.recipe(recipeId,1)).recipe.name;
        try(ActivityScenario<DayPlanActivity> scenario=ActivityScenario.launch(new android.content.Intent(app,DayPlanActivity.class).putExtra("day",day).putExtra("meal","LUNCH"))){
            onView(withContentDescription("Tìm kiếm")).perform(click());onView(withId(androidx.appcompat.R.id.search_src_text)).perform(replaceText(name),closeSoftKeyboard());onView(isRoot()).perform(waitFor(withText(containsString("Khớp 100%"))));chooseDish(name,"Bữa trưa");
            plannerTop();onView(withTagValue(is("meal:DINNER"))).perform(click());onView(isRoot()).perform(reveal(withText(containsString("Khớp 0%"))));screenshot("reservation-ranked");
            plannerTop();onView(withTagValue(is("meal:LUNCH"))).perform(click());chooseDish(name,"Bữa trưa");
            plannerTop();onView(withTagValue(is("meal:DINNER"))).perform(click());onView(isRoot()).perform(reveal(withText(containsString("Khớp 100%"))));chooseDish(name,"Bữa tối");onView(withTagValue(is("save-day"))).perform(click());
            boolean saved=false;for(int i=0;i<40&&!saved;i++){saved=ok(api.dayPlan(day)).plans.size()==1;if(!saved)android.os.SystemClock.sleep(100);}assertTrue(saved);
        }
        Plan plan=ok(api.dayPlan(day)).plans.get(0);Ingredient held=ok(api.fridge(null,null)).values().stream().filter(item->item.id==batch.id).findFirst().get();assertEquals(500,held.reservedQuantity,0);assertEquals(0,held.freeQuantity,0);
        try(ActivityScenario<FridgeActivity> scenario=ActivityScenario.launch(new android.content.Intent(app,FridgeActivity.class))){onView(isRoot()).perform(waitFor(withText(containsString("Đã dành 500 g"))));screenshot("reservation-fridge");}
        try(ActivityScenario<RecipeDetailActivity> scenario=ActivityScenario.launch(new android.content.Intent(app,RecipeDetailActivity.class).putExtra("id",recipeId).putExtra("planId",plan.id).putExtra("servings",1))){
            onView(isRoot()).perform(waitFor(withText("Nguyên liệu")));onView(withText("Ghi nhận đã nấu")).perform(scrollTo(),click());onView(isRoot()).perform(waitFor(withHint("Số phần cơ sở")));onView(withText("Xác nhận đã nấu")).perform(scrollTo(),click());
            boolean cooked=false;for(int i=0;i<40&&!cooked;i++){cooked=ok(api.dayPlan(day)).plans.get(0).cookingSessionId!=null;if(!cooked)android.os.SystemClock.sleep(100);}assertTrue("Cooking from UI releases linked plan hold",cooked);
        }
        assertFalse(ok(api.fridge(null,null)).values().stream().anyMatch(item->item.id==batch.id));ok(api.deletePlan(plan.id));ok(api.deleteFridge(batch.id));
    }
    @Test public void cuisineTabsKeepSelectedDishesAcrossVietnameseAndInternational()throws Exception{
        ApiService api=login(false);String day=LocalDate.now().plusDays(20).toString(),vietnamese=ok(api.recipe(recipeId,1)).recipe.name,international=args.getString("internationalRecipeName"),suffix=args.getString("namespace").substring(args.getString("namespace").length()-8);
        try(ActivityScenario<DayPlanActivity> scenario=ActivityScenario.launch(new android.content.Intent(app,DayPlanActivity.class).putExtra("day",day).putExtra("meal","LUNCH"))){
            onView(withContentDescription("Tìm kiếm")).perform(click());onView(withId(androidx.appcompat.R.id.search_src_text)).perform(replaceText("kiểm thử "+suffix),closeSoftKeyboard());chooseDish(vietnamese,"Bữa trưa");
            onView(withContentDescription("More options")).perform(click());onView(withText("Lọc món")).perform(click());plannerTop();onView(withContentDescription("Chọn kiểu món")).perform(click());onView(withText("Món nước ngoài")).perform(click());chooseDish(international,"Bữa trưa");screenshot("cuisine-international");
            plannerTop();onView(withContentDescription("Chọn kiểu món")).perform(click());onView(withText("Món Việt")).perform(click());onView(isRoot()).perform(reveal(withContentDescription("Chọn "+vietnamese+" cho Bữa trưa")));onView(withContentDescription("Chọn "+vietnamese+" cho Bữa trưa")).check(matches(isChecked()));screenshot("cuisine-vietnamese");
            onView(withTagValue(is("save-day"))).perform(click());boolean saved=false;for(int i=0;i<40&&!saved;i++){saved=ok(api.dayPlan(day)).plans.size()==2;if(!saved)android.os.SystemClock.sleep(100);}assertTrue(saved);
        }
        DayPlan saved=ok(api.dayPlan(day));assertTrue(saved.plans.stream().anyMatch(p->p.recipeId==recipeId));assertTrue(saved.plans.stream().anyMatch(p->p.recipeId==Long.parseLong(args.getString("internationalRecipe"))));JsonObject clear=body("date",day,"revision",saved.revision);clear.add("plans",new JsonArray());ok(api.saveDayPlan(clear));
    }
    @Test public void sourceMeasurementsRemainVisibleAndCookingDefaultsToActualAmounts()throws Exception{
        login(false);long sourceId=Long.parseLong(args.getString("sourceRecipe"));
        try(ActivityScenario<RecipeDetailActivity> scenario=ActivityScenario.launch(new android.content.Intent(app,RecipeDetailActivity.class).putExtra("id",sourceId))){
            onView(isRoot()).perform(waitFor(withText(containsString("Nguồn có lượng nêm theo khẩu vị"))));onView(withText(containsString("Nguồn có lượng nêm theo khẩu vị"))).check(matches(isDisplayed()));screenshot("vietnamese-source-amounts");
            onView(withText("Ghi nhận đã nấu")).perform(scrollTo(),click());onView(isRoot()).perform(waitFor(withText("Tự xác nhận lô và lượng thực tế đã dùng")));onView(withText("Tự xác nhận lô và lượng thực tế đã dùng")).check(matches(isChecked()));
        }
    }
    private void plannerTop(){onView(isRoot()).perform(new ViewAction(){public Matcher<View> getConstraints(){return isRoot();}public String getDescription(){return"Scroll to planner controls";}public void perform(UiController controller,View root){androidx.recyclerview.widget.RecyclerView list=recycler(root);if(list!=null)list.scrollToPosition(0);controller.loopMainThreadForAtLeast(200);}});}
    private void chooseDish(String name,String meal){plannerTop();onView(isRoot()).perform(reveal(withContentDescription("Chọn "+name+" cho "+meal)));onView(withContentDescription("Chọn "+name+" cho "+meal)).perform(click());}
    private static ViewAction reveal(Matcher<View> matcher){return new ViewAction(){public Matcher<View> getConstraints(){return isRoot();}public String getDescription(){return"Scroll feature list to visible action";}public void perform(UiController controller,View root){long until=System.currentTimeMillis()+15000;do{if(find(root,matcher))return;androidx.recyclerview.widget.RecyclerView list=recycler(root);if(list!=null)list.scrollBy(0,240);controller.loopMainThreadForAtLeast(150);}while(System.currentTimeMillis()<until);throw new AssertionError("Could not reach "+matcher);}};}
    private static androidx.recyclerview.widget.RecyclerView recycler(View view){if(!view.isShown())return null;if(view instanceof androidx.recyclerview.widget.RecyclerView)return(androidx.recyclerview.widget.RecyclerView)view;if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++){androidx.recyclerview.widget.RecyclerView result=recycler(group.getChildAt(i));if(result!=null)return result;}}return null;}
    private static ViewAction waitFor(Matcher<View> matcher){return new ViewAction(){public Matcher<View> getConstraints(){return isRoot();}public String getDescription(){return"Wait for backend-driven UI";}public void perform(UiController controller,View root){long until=System.currentTimeMillis()+15000;do{if(find(root,matcher))return;controller.loopMainThreadForAtLeast(50);}while(System.currentTimeMillis()<until);throw new AssertionError("Timed out waiting for "+matcher);}};}
    private static boolean exists(View view,Matcher<View> matcher){if(matcher.matches(view))return true;if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)if(exists(group.getChildAt(i),matcher))return true;}return false;}
    private static boolean find(View view,Matcher<View> matcher){if(isCompletelyDisplayed().matches(view)&&matcher.matches(view))return true;if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)if(find(group.getChildAt(i),matcher))return true;}return false;}
    private void screenshot(String name)throws Exception{android.os.SystemClock.sleep(500);InstrumentationRegistry.getInstrumentation().waitForIdleSync();Bitmap image=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();if(image==null)return;java.io.File dir=app.getExternalFilesDir("screenshots");if(dir!=null){dir.mkdirs();try(java.io.FileOutputStream out=new java.io.FileOutputStream(new java.io.File(dir,name+".png"))){image.compress(Bitmap.CompressFormat.PNG,100,out);}}image.recycle();}
}
