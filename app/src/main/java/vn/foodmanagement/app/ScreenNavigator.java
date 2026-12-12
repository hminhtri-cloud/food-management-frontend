package vn.foodmanagement.app;

import android.app.Activity;

/** Exhaustive destination map. No generic screen/form hosts or silent fallback. */
public final class ScreenNavigator {
  private ScreenNavigator() {}

  public static Class<? extends Activity> authentication(String mode) {
    switch (mode) {
      case "register":
        return RegisterActivity.class;
      case "forgot":
        return ForgotPasswordActivity.class;
      case "reset":
        return ResetPasswordActivity.class;
      case "login":
        return LoginActivity.class;
      default:
        throw new IllegalArgumentException("Unknown authentication screen: " + mode);
    }
  }

  public static Class<? extends Activity> collection(String screen) {
    switch (screen) {
      case "home":
        return MainActivity.class;
      case "fridge":
        return FridgeActivity.class;
      case "recipes":
        return MealsActivity.class;
      case "favorites":
        return FavoritesActivity.class;
      case "shopping":
        return ShoppingListActivity.class;
      case "plans":
        return PlanweekActivity.class;
      case "account":
        return ProfileActivity.class;
      case "households":
        return FamilyManagementActivity.class;
      case "reminders":
        return ExpiryReminderActivity.class;
      case "features":
        return FeatureDirectoryActivity.class;
      case "household":
        return HouseholdMembersActivity.class;
      case "householdFridge":
        return HouseholdFridgeActivity.class;
      case "history":
        return CookingHistoryActivity.class;
      case "adjustments":
        return IngredientHistoryActivity.class;
      case "sessions":
        return SessionManagementActivity.class;
      case "reviews":
        return RecipeReviewsActivity.class;
      case "waste":
        return WasteStatisticsActivity.class;
      case "recognition":
        return IngredientRecognitionActivity.class;
      case "receipt":
        return ReceiptScanActivity.class;
      case "aiChat":
        return AiChatActivity.class;
      case "adminCatalog":
        return AdminCatalogActivity.class;
      case "adminStats":
        return AdminStatisticsActivity.class;
      case "adminRecipes":
        return AdminRecipesActivity.class;
      case "adminIngredients":
        return AdminIngredientsActivity.class;
      case "adminCategories":
        return AdminCategoriesActivity.class;
      case "adminRegions":
        return AdminRegionsActivity.class;
      case "adminUsers":
        return AdminUsersActivity.class;
      case "adminReviews":
        return AdminReviewsActivity.class;
      default:
        throw new IllegalArgumentException("Unknown collection: " + screen);
    }
  }

  public static Class<? extends Activity> form(String kind, Object value) {
    switch (kind) {
      case "fridge":
        return value instanceof Ingredient && ((Ingredient) value).id > 0
            ? EditIngredientActivity.class
            : AddIngredientActivity.class;
      case "shopping":
        return ShoppingItemActivity.class;
      case "move":
        return MoveItemToFridgeActivity.class;
      case "moveMany":
        return MoveItemsToFridgeActivity.class;
      case "adjust":
        return AdjustIngredientActivity.class;
      case "cook":
        return RecordCookingActivity.class;
      case "review":
        return EditReviewActivity.class;
      case "profile":
        return EditProfileActivity.class;
      case "email":
        return UpdateEmailActivity.class;
      case "phone":
        return UpdatePhoneActivity.class;
      case "password":
        return ChangePasswordActivity.class;
      case "logoutAll":
        return LogoutAllActivity.class;
      case "deleteAccount":
        return DeleteAccountActivity.class;
      case "preferences":
        return PreferencesActivity.class;
      case "notifications":
        return NotificationSettingsActivity.class;
      case "verification":
        return VerifyContactActivity.class;
      case "household":
        return EditHouseholdActivity.class;
      case "joinHousehold":
        return JoinHouseholdActivity.class;
      case "householdFridge":
        return HouseholdIngredientActivity.class;
      case "adminRecipe":
        return EditRecipeActivity.class;
      case "adminIngredient":
        return EditCatalogIngredientActivity.class;
      case "adminCategory":
        return EditCategoryActivity.class;
      case "adminRegion":
        return EditRegionActivity.class;
      default:
        throw new IllegalArgumentException("Unknown form: " + kind);
    }
  }
}
