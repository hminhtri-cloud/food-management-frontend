package vn.foodmanagement.app;

/** Receipt OCR never turns prices into quantities or writes stock without review. */
public final class ReceiptScanActivity extends AiScanActivity {
    @Override protected boolean receiptMode() { return true; }
}
