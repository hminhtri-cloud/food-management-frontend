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
        assertEquals(FeatureActivity.class,ScreenNavigator.collection("adminUsers"));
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
        assertEquals(MoveItemsToFridgeActivity.class,ScreenNavigator.form("move",null));
        assertEquals(MoveItemsToFridgeActivity.class,ScreenNavigator.form("moveMany",null));
        assertEquals(BaseFormActivity.class,ScreenNavigator.form("adminRecipe",null));
    }
}
