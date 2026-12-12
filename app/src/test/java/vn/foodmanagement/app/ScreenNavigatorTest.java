package vn.foodmanagement.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class ScreenNavigatorTest {
    @Test public void authenticationUsesSeparateActivities() {
        assertEquals(LoginActivity.class,ScreenNavigator.authentication("login"));
        assertEquals(RegisterActivity.class,ScreenNavigator.authentication("register"));
        assertEquals(ForgotPasswordActivity.class,ScreenNavigator.authentication("forgot"));
        assertEquals(ResetPasswordActivity.class,ScreenNavigator.authentication("reset"));
    }
    @Test public void mainCollectionsHaveNamedEntryPoints() {
        assertEquals(FridgeActivity.class,ScreenNavigator.collection("fridge"));
        assertEquals(MealsActivity.class,ScreenNavigator.collection("recipes"));
        assertEquals(FavoritesActivity.class,ScreenNavigator.collection("favorites"));
        assertEquals(ShoppingListActivity.class,ScreenNavigator.collection("shopping"));
        assertEquals(PlanweekActivity.class,ScreenNavigator.collection("plans"));
        assertEquals(ProfileActivity.class,ScreenNavigator.collection("account"));
        assertEquals(FamilyManagementActivity.class,ScreenNavigator.collection("households"));
        assertEquals(ExpiryReminderActivity.class,ScreenNavigator.collection("reminders"));
        assertEquals(AdminUsersActivity.class,ScreenNavigator.collection("adminUsers"));
    }
    @Test public void ingredientCreateAndEditRemainDistinct() {
        assertEquals(AddIngredientActivity.class,ScreenNavigator.form("fridge",null));
        Ingredient draft=new Ingredient();
        assertEquals(AddIngredientActivity.class,ScreenNavigator.form("fridge",draft));
        draft.id=7;
        assertEquals(EditIngredientActivity.class,ScreenNavigator.form("fridge",draft));
    }
    @Test public void settingsAndFallbacksKeepTheirRoutes() {
        assertEquals(EditProfileActivity.class,ScreenNavigator.form("profile",null));
        assertEquals(UpdateEmailActivity.class,ScreenNavigator.form("email",null));
        assertEquals(UpdatePhoneActivity.class,ScreenNavigator.form("phone",null));
        assertEquals(ChangePasswordActivity.class,ScreenNavigator.form("password",null));
        assertEquals(PreferencesActivity.class,ScreenNavigator.form("preferences",null));
        assertEquals(MoveItemToFridgeActivity.class,ScreenNavigator.form("move",null));
        assertEquals(MoveItemsToFridgeActivity.class,ScreenNavigator.form("moveMany",null));
        assertEquals(EditRecipeActivity.class,ScreenNavigator.form("adminRecipe",null));
    }
    @Test public void everyCollectionOwnsItsLifecycleAndLoading() throws Exception {
        String[] screens={"home","fridge","recipes","favorites","shopping","plans","account",
                "households","reminders","features","household","householdFridge","history",
                "adjustments","sessions","reviews","waste","adminCatalog","adminStats",
                "adminRecipes","adminIngredients","adminCategories","adminRegions","adminUsers","adminReviews"};
        for(String screen:screens){
            Class<?> target=ScreenNavigator.collection(screen);
            assertEquals(SessionActivity.class,target.getSuperclass());
            assertNotNull(target.getDeclaredMethod("onCreate",android.os.Bundle.class));
            assertNotNull(target.getDeclaredMethod("load",int.class));
        }
    }
    @Test public void everyFormOwnsValidationAndSubmission() throws Exception {
        String[] forms={"fridge","shopping","move","moveMany","adjust","cook","review","profile",
                "email","phone","password","logoutAll","deleteAccount","preferences","notifications",
                "verification","household","joinHousehold","householdFridge","adminRecipe",
                "adminIngredient","adminCategory","adminRegion"};
        for(String form:forms){
            Class<?> target=ScreenNavigator.form(form,null);
            assertEquals(SessionActivity.class,target.getSuperclass());
            assertNotNull(target.getDeclaredMethod("command"));
            assertNotNull(target.getDeclaredMethod("submit"));
        }
    }
    @Test public void unknownKeysDoNotSilentlyOpenAGenericHost(){
        assertThrows(IllegalArgumentException.class,()->ScreenNavigator.collection("missing"));
        assertThrows(IllegalArgumentException.class,()->ScreenNavigator.form("missing",null));
    }
    @Test public void allAiFeaturesHaveVisibleEntryPoints(){
        assertEquals(IngredientRecognitionActivity.class,ScreenNavigator.collection("recognition"));
        assertEquals(ReceiptScanActivity.class,ScreenNavigator.collection("receipt"));
        assertEquals(AiChatActivity.class,ScreenNavigator.collection("aiChat"));
        java.util.Set<String> targets=new java.util.HashSet<>();
        for(FeatureDirectory.Entry entry:FeatureDirectory.entries(false))targets.add(entry.target);
        assertTrue(targets.containsAll(java.util.Arrays.asList("recognition","receipt","aiChat")));
    }
}
