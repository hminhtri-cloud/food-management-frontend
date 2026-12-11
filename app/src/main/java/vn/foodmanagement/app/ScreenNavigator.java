package vn.foodmanagement.app;

import android.app.Activity;

/** Routes existing screen keys to discoverable Activity files without changing API contracts. */
public final class ScreenNavigator {
    private ScreenNavigator() {}

    public static Class<? extends BaseAuthActivity> authentication(String mode) {
        switch(mode) {
            case "register": return RegisterActivity.class;
            case "forgot": return ForgotPasswordActivity.class;
            case "reset": return ResetPasswordActivity.class;
            case "login": return LoginActivity.class;
            default: throw new IllegalArgumentException("Unknown authentication screen: "+mode);
        }
    }

    public static Class<? extends Activity> collection(String screen) {
        switch(screen) {
            case "fridge": return FridgeActivity.class;
            case "recipes": return MealsActivity.class;
            case "favorites": return FavoritesActivity.class;
            case "shopping": return ShoppingListActivity.class;
            case "plans": return PlanweekActivity.class;
            case "account": return ProfileActivity.class;
            case "households": return FamilyManagementActivity.class;
            case "reminders": return ExpiryReminderActivity.class;
            default: return FeatureActivity.class; // Admin and secondary collections share the host.
        }
    }

    public static Class<? extends Activity> form(String kind,Object value) {
        switch(kind) {
            case "fridge":
                return value instanceof Ingredient && ((Ingredient)value).id>0
                        ? EditIngredientActivity.class : AddIngredientActivity.class;
            case "profile": return EditProfileActivity.class;
            case "email": return UpdateEmailActivity.class;
            case "phone": return UpdatePhoneActivity.class;
            case "password": return ChangePasswordActivity.class;
            case "preferences": return PreferencesActivity.class;
            case "move": case "moveMany": return MoveItemsToFridgeActivity.class;
            default: return BaseFormActivity.class;
        }
    }
}
