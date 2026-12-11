# Cấu trúc frontend sau khi đối chiếu FoodManagement_Android

Thư mục mở bằng Android Studio: `foof-management/frontend`.
Repo tham khảo: https://github.com/vangminhthuyduong/FoodManagement_Android
(đối chiếu commit `50275c8f1eb5ecf9bac6778902bf98c42b34a0a7`).

## Điểm tương đồng và giới hạn

- Tất cả Java chính nằm trực tiếp trong `app/src/main/java/vn/foodmanagement/app/`.
- Tên màn hình là `...Activity.java`; model là file riêng như `Recipe.java`, `Ingredient.java`.
- Retrofit nằm trong `ApiService.java` và `RetrofitClient.java`.
- Các màn hình chính có file `activity_*.xml` trong `res/layout`.
- Giữ namespace cũ, không đổi applicationId/Firebase/khóa lưu phiên.
- Không chép demo hardcode từng món hoặc bỏ chức năng mới của backend.
- XML mới chủ yếu là khung/container; các field và danh sách vẫn dựng bằng Java trong base class.
  Đây chưa phải chuyển đổi toàn bộ UI sang XML như repo mẫu.

## Muốn sửa gì thì mở đâu?

| Chức năng | Điểm vào | Nơi xử lý dùng chung |
| --- | --- | --- |
| Đăng nhập/đăng ký | `LoginActivity`, `RegisterActivity` | `BaseAuthActivity`, `FormModel` |
| Khôi phục mật khẩu | `ForgotPasswordActivity`, `ResetPasswordActivity` | `BaseAuthActivity`; OTP và mật khẩu mới gửi chung |
| Các tab | `MainActivity`, `activity_main.xml` | `BaseCollectionFragment` |
| Tủ lạnh | `FridgeActivity`, `AddIngredientActivity`, `EditIngredientActivity` | `BaseCollectionFragment` (`fridge`), `BaseFormActivity` (`fridge`) |
| Tìm món | `MealsActivity` | `BaseCollectionFragment` (`recipes`) |
| Chi tiết món | `RecipeDetailActivity`, `activity_recipe_detail.xml` | `ApiService.recipe`, model `Recipe` |
| Yêu thích | `FavoritesActivity` | `BaseCollectionFragment` (`favorites`) |
| Hồ sơ | `ProfileActivity`, `EditProfileActivity` | `BaseCollectionFragment` (`account`), `BaseFormActivity` (`profile`) |
| Email/SĐT/mật khẩu | `UpdateEmailActivity`, `UpdatePhoneActivity`, `ChangePasswordActivity` | `BaseFormActivity` (`email`, `phone`, `password`) |
| Mua sắm | `ShoppingListActivity`, `MoveItemsToFridgeActivity` | `BaseCollectionFragment` (`shopping`), `BaseFormActivity` (`move`, `moveMany`) |
| Thực đơn | `PlanweekActivity`, `DayPlanActivity` | `BaseCollectionFragment` (`plans`), `DayPlanModel` |
| Gia đình/nhắc hạn | `FamilyManagementActivity`, `ExpiryReminderActivity` | `BaseCollectionFragment` (`households`, `reminders`) |
| API | `ApiService`, `RetrofitClient` | `RefreshAuthenticator`, `SessionStore` |
| Quản trị/màn phụ | `FeatureDirectory`, `ScreenNavigator` | `FeatureActivity`, `BaseCollectionFragment`, `BaseFormActivity` |

Các Activity mỏng không sao chép logic: `defaultScreen()` / `defaultForm()` chọn chức năng,
`layoutResource()` chọn XML. Mở Activity rồi lần theo base class theo bảng trên.
Không sửa `Activity` của một món cụ thể như `CTtrungActivity`: mọi công thức dùng chung
`RecipeDetailActivity` với ID thật từ backend.

## Một luồng ví dụ

```text
FeatureActivity.open(activity, "fridge")
  → ScreenNavigator.collection("fridge")
  → FridgeActivity
  → BaseCollectionFragment, khóa "fridge"
  → ApiService.fridge(...)
  → RetrofitClient + JWT
  → Page<Ingredient>
  → RowsAdapter
```

Thêm/sửa nguyên liệu:

```text
BaseFormActivity.open(activity, "fridge", ingredient hoặc null)
  → ScreenNavigator.form(...)
  → AddIngredientActivity / EditIngredientActivity
  → BaseFormActivity: seedIntent → render → submit
  → ApiService
```

## Kiểm tra

```bash
python3 tools/check_structure.py
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
```

Kiểm tra thiết bị sau refactor: đăng nhập, đăng ký → quay lại đăng nhập, quên mật khẩu
→ nhập OTP, xoay màn hình, mở tủ lạnh/thêm/sửa lô, chi tiết món, chuyển tab, đăng xuất
và nhấn thông báo. Không chạy journey thay đổi dữ liệu trên tài khoản thật nếu chưa được cho phép.
