package vn.foodmanagement.app;

import android.app.Activity;
import android.content.Intent;

/** Ingredient photo flow; shared review UI is also used for receipt OCR. */
public final class IngredientRecognitionActivity extends AiScanActivity {
    public static void open(Activity activity) {
        activity.startActivity(new Intent(activity, IngredientRecognitionActivity.class));
    }
    @Override protected boolean receiptMode() { return false; }
}
