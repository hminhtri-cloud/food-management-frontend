# Cấu trúc màn hình — Activity tự xử lý Java/XML

Mở `foof-management/frontend` trong Android Studio.
Đối chiếu cách tổ chức Activity của
https://github.com/vangminhthuyduong/FoodManagement_Android
(commit đã đọc: `50275c8f1eb5ecf9bac6778902bf98c42b34a0a7`).

## Cách đọc giống repo tham khảo

Mỗi màn hình có một file `...Activity.java` và `activity_....xml`. Activity tự:

1. Khởi tạo state và gọi `setContentView`.
2. Tìm view bằng `findViewById`, gắn click/text listener.
3. Tải dữ liệu hoặc dữ liệu hiện tại của form.
4. Kiểm tra dữ liệu, tạo JSON, gọi `ApiService`, cập nhật giao diện.

Không còn `BaseAuthActivity`, `BaseCollectionFragment`, `BaseFormActivity`, `FeatureActivity`
hay các Activity chỉ override tên màn/layout. Cả màn quản trị và màn phụ có Activity riêng.
Thanh điều hướng mở Activity bằng Intent thay vì chuyển fragment đa chức năng.

## Muốn sửa gì thì mở đâu?

Tất cả Java nằm ở `app/src/main/java/vn/foodmanagement/app/`; XML ở `app/src/main/res/layout/`.

| Màn hình | Java | XML |
| --- | --- | --- |
| Đăng nhập | `LoginActivity` | `activity_login` |
| Đăng ký | `RegisterActivity` | `activity_register` |
| Quên/đặt lại mật khẩu | `ForgotPasswordActivity`, `ResetPasswordActivity` | `activity_forgot_password`, `activity_reset_password` |
| Trang chủ | `MainActivity` | `activity_main` |
| Tủ lạnh | `FridgeActivity` | `activity_fridge` |
| Thêm/sửa lô | `AddIngredientActivity`, `EditIngredientActivity` | `activity_add_ingredient`, `activity_edit_ingredient` |
| Danh sách/chi tiết món | `MealsActivity`, `RecipeDetailActivity` | `activity_meals`, `activity_recipe_detail` |
| Yêu thích | `FavoritesActivity` | `activity_favorites` |
| Hồ sơ/sửa hồ sơ | `ProfileActivity`, `EditProfileActivity` | `activity_profile`, `activity_edit_profile` |
| Đổi liên hệ/mật khẩu | `UpdateEmailActivity`, `UpdatePhoneActivity`, `ChangePasswordActivity` | `activity_update_email`, `activity_update_phone`, `activity_change_password` |
| Khẩu vị | `PreferencesActivity` | `activity_preferences` |
| Danh sách/mục mua | `ShoppingListActivity`, `ShoppingItemActivity` | `activity_shopping_list`, `activity_shopping_item` |
| Chuyển đồ mua vào tủ | `MoveItemToFridgeActivity`, `MoveItemsToFridgeActivity` | `activity_move_item_to_fridge`, `activity_move_items_to_fridge` |
| Thực đơn tuần/ngày | `PlanweekActivity`, `DayPlanActivity` | `activity_plan_week`, giao diện riêng của `DayPlanActivity` |
| Gia đình/tủ chung | `FamilyManagementActivity`, `HouseholdMembersActivity`, `HouseholdFridgeActivity` | Các XML cùng tên snake_case |
| Nhắc hạn/cài đặt | `ExpiryReminderActivity`, `NotificationSettingsActivity` | `activity_expiry_reminder`, `activity_notification_settings` |
| Lịch sử nấu/điều chỉnh | `CookingHistoryActivity`, `IngredientHistoryActivity` | `activity_cooking_history`, `activity_ingredient_history` |
| Thiết bị đăng nhập | `SessionManagementActivity` | `activity_session_management` |
| Đánh giá | `RecipeReviewsActivity`, `EditReviewActivity` | `activity_recipe_reviews`, `activity_edit_review` |
| Thống kê quản trị | `AdminStatisticsActivity` | `activity_admin_statistics` |
| Danh mục quản trị | `AdminCatalogActivity`, `AdminIngredientsActivity`, `AdminCategoriesActivity`, `AdminRegionsActivity` | Các XML cùng tên snake_case |
| Công thức quản trị | `AdminRecipesActivity`, `EditRecipeActivity` | `activity_admin_recipes`, `activity_edit_recipe` |
| Người dùng/kiểm duyệt | `AdminUsersActivity`, `AdminReviewsActivity` | `activity_admin_users`, `activity_admin_reviews` |

Danh sách đầy đủ các khóa điều hướng → Activity → XML nằm trong `activity-screen-map.json`.
`ScreenNavigator.java` cũng là nơi tra tên đích; khóa sai báo lỗi thay vì mở màn chung.

## Những phần còn dùng chung

- `SessionActivity`: kiểm tra phiên, chuyển về đăng nhập khi mất phiên; không render màn hình.
- `ScreenNavigation`, `FormNavigator`: tạo Intent, mang ID/dữ liệu ban đầu sang màn mới.
- `ActivityNavigation`: chỉ gắn thanh điều hướng.
- `RetrofitClient`, `ApiService`, `RefreshAuthenticator`, `SessionStore`: API/JWT/lưu phiên.
- `RequestModel`, `FormModel`, `ScreenModel`: state qua rotation và yêu cầu mạng.
- `Ui`, `Pickers`, `RowsAdapter`: widget, hộp chọn, hiển thị hàng dữ liệu.

Ví dụ sửa đổi email: mở `UpdateEmailActivity.java`, đọc `render/initViews` → `command`
→ `submit` → `client.api().email(...)`; không cần lần vào một Activity đa năng.

## Giới hạn chủ ý

Giữ app ID `vn.foodmanagement.app`, backend hiện có và toàn bộ luồng dữ liệu thực.
Không sao chép ghi nhớ mật khẩu dạng thô, dữ liệu mẫu hoặc mỗi món một Activity cố định
từ repo tham khảo. Cấu trúc xử lý màn hình tương tự, không phải chép nguyên mã/UI từng pixel.

XML chứa các view cố định. Hàng danh sách từ API, menu, bộ lọc/chip, vùng định lượng lặp
và một số phần chi tiết nâng cao vẫn được tạo bằng Java — đây là dữ liệu động, không phải
Activity bọc một host đa năng. Form chuyển nhiều món có số trường thay đổi theo danh sách.

## Kiểm tra

```bash
python3 tools/check_structure.py
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease
python3 tools/emulator.py
python3 tools/integration.py
```

Integration helper dùng tài khoản/dữ liệu test riêng trong backend local rồi dọn dữ liệu đó;
không dùng tài khoản cá nhân hoặc gọi server EC2. Test xoay/recreate áp dụng cho Activity đang
hiển thị, không còn giả định mọi tab đều nằm trong `MainActivity`.
