# Bếp Nhà — Android Java

> Bản completion 11/12/2026 trong worktree riêng: đã bổ sung scan nguyên liệu bằng
> camera/ảnh, scan hóa đơn, chat AI và import atomic. Xem [REPORT.md](REPORT.md).
> Backend public đã triển khai Docker revision 2 qua Harbor; Gemini thật đã được
> kiểm chứng. Android: 21/21 bài emulator, 37/37 unit tests, lint và build pass.

Frontend completion hiện nằm ở `food-completion-android`, cùng cấp với `food-completion-backend`. Mở **thư mục này**
trong Android Studio. Cấu trúc Java phẳng và tên các màn hình chính theo
[FoodManagement_Android](https://github.com/vangminhthuyduong/FoodManagement_Android),
giữ tầng dữ liệu, giao diện và chức năng mở rộng tương thích backend hiện tại.

Liên kết Git worktree cũ đang hỏng vì thư mục repo gốc không còn trên máy.
Source và APK vẫn đầy đủ; chưa tự phục hồi metadata hoặc commit/push.

## Chạy nhanh

- Android Studio hỗ trợ AGP 9.4.1; Android SDK 37.
- Gradle Wrapper 9.6.0, Java source 11. Đã kiểm thử bằng JBR/JDK 25 của Android Studio.
- App hỗ trợ Android 7.0 / API 24 trở lên; kiểm thử thiết bị tự động bằng Android 15 / API 35.
- Chạy backend local với đầy đủ migration (`npm run db:migrate` trong
  `../food-completion-backend`), hoặc dùng backend public đã cập nhật trên EC2.

```bash
./gradlew :app:assembleDebug
```

Nếu Terminal macOS chưa nhận Java/SDK:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew :app:assembleDebug
```

APK cài trực tiếp:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Debug package `vn.foodmanagement.app.debug` để không ghi đè ứng dụng cũ của bạn.
Release package `vn.foodmanagement.app`; `assembleRelease` tạo APK chưa ký, cần ký
release bằng keystore riêng trước khi phát hành. Không commit keystore/mật khẩu ký.

## Kết nối API

Mặc định dùng:

| Cổng | URL |
| --- | --- |
| Người dùng | `https://api.hminhtri.cloud/` |
| Quản trị | `https://admin-api.hminhtri.cloud/` |

Chọn **Người dùng / Quản trị** trên màn hình đăng nhập. Đăng ký công khai chỉ tạo USER;
ADMIN phải được cấp từ backend. App không có tài khoản/mật khẩu mặc định.

Đổi môi trường mà không sửa Java:

```bash
./gradlew :app:assembleDebug \
  -PUSER_API_URL=http://10.0.2.2:3000/ \
  -PADMIN_API_URL=http://10.0.2.2:3010/
```

`10.0.2.2` là localhost của máy phát triển khi chạy Android Emulator. Debug chỉ cho
HTTP trên localhost, 127.0.0.1, 10.0.2.2, 10.0.3.2; release dùng HTTPS. Với điện thoại
qua USB có thể dùng `adb reverse tcp:3000 tcp:3000` và `tcp:3010`, rồi build URL
`http://127.0.0.1:3000/` / `http://127.0.0.1:3010/`.

**Sau khi thử môi trường local, build lại không truyền `-P...` để tạo APK dùng domain public.**
Lỗi 404 trên các màn hình mới thường nghĩa là backend trên server chưa được cập nhật.

## Chức năng người dùng

**Món Việt / Món nước ngoài:** có hai mục rõ ràng ở Món ngon, Yêu thích, Admin và Soạn ngày.
Mặc định mở Món Việt, hiển thị mọi vùng trong mục này. Chọn vùng hoặc dùng vùng mặc định
khẩu vị vẫn có trong bộ lọc. Đổi sang món nước ngoài không bị giới hạn bởi vùng miền Việt.
Chuyển mục khi soạn không xóa các món đã chọn; giữ chỗ tính cả món Việt và quốc tế.

Bộ seed Việt có **81 món / 197 nguyên liệu được tham chiếu**, từ Cookbeo, có canh chua cá lóc,
thịt kho tiêu và các món gia đình quen thuộc. Kho quốc tế vẫn được giữ. Các nguyên liệu là
một danh mục dùng chung, không chia bản sao theo quốc tịch.

Nguồn ghi “gia vị nêm vừa ăn”, khoảng lượng hoặc thiếu lượng sẽ hiển thị nguyên văn,
không giả thành `1 g`. Công thức chưa đầy đủ lượng chọn sẵn chế độ **lượng thực tế đã dùng**;
không trừ tự động theo lượng bịa. Gom mua chỉ tính phần đã có lượng và báo các mục còn cần
kiểm tra. Admin có thể bổ sung định lượng đã xác nhận cho từng nguyên liệu.

**Đường vào:** Trang chủ / Tài khoản → **Tất cả** mở danh mục 16 khu vực người dùng
(Admin có 8 khu vực). Các nút thao tác trên thẻ hiển thị trực tiếp, không nằm sau “Khác”.

| Khu vực | Chức năng |
| --- | --- |
| Đăng nhập | Email/SĐT, đăng ký, quên mật khẩu email/SMS, đặt lại bằng OTP |
| Tổng quan | Số lô và hạn dùng thực tế, gợi ý đủ lượng, đường dẫn nhanh tới mua sắm/thực đơn |
| Tủ lạnh | Danh mục có tìm kiếm, thêm/sửa/xóa lô, số lượng thập phân, nút tăng/giảm trong form, đơn vị chuẩn/tùy chỉnh, hạn tùy chọn, lọc nhóm/hạn, tìm tên |
| Món ngon | Gợi ý/toàn bộ kho, nhiều vùng, vùng mặc định, số phần cơ sở, chỉ món đủ lượng, phân trang, yêu thích |
| Chi tiết món | Ảnh, nguyên liệu/định lượng thực có/còn thiếu, cảnh báo kiêng, link hướng dẫn, mua phần thiếu, thực đơn, ghi nhận đã nấu, đánh giá, hẹn giờ |
| Mua sắm | Thêm/sửa/xóa, đã mua/chưa mua/đã chuyển, tìm kiếm, chuyển một hoặc nhiều mục thành lô mới với lượng thực tế/hạn riêng, chia sẻ danh sách đang lọc |
| Thực đơn | Lịch đủ 7 ngày; soạn cả ngày với nhiều món/bữa và nhiều bữa; chọn bằng checkbox theo loại món, xem trước, số phần/ghi chú từng món, lưu một lần; mở món để nấu và gom nhu cầu mua |
| Lịch sử | Bữa đã nấu, lượng từng lô đã dùng; tự trừ FEFO hoặc chọn lô/lượng thực tế |
| Hao hụt | Ghi nhận đã dùng/hết hạn/hỏng/bỏ đi, lịch sử, thống kê theo ngày/nhóm đơn vị và khoảng UTC |
| Cá nhân | Tên/ảnh, đổi email/SĐT, mật khẩu, xóa tài khoản, khẩu vị/kiêng/dị ứng, xác minh email/SMS, phiên đăng nhập, sáng/tối/theo hệ thống |
| Thông báo | Cài đặt giờ/múi giờ/ngày nhắc, trạng thái FCM/quyền Android, đăng ký/hủy token thiết bị |
| Nhắc hạn | Danh sách thực tế lô còn số lượng sắp hết hạn trong 3 ngày hoặc đã hết hạn, tìm tên, sửa/ghi nhận sử dụng/bỏ đi |
| Gia đình | Tạo/đổi tên, tham gia bằng mã, chia sẻ/sao chép/thu hồi mã 7 ngày, xem thành viên, chuyển quyền, xóa thành viên/rời/xóa gia đình, CRUD nguyên liệu tủ chung |

Tủ cá nhân và tủ chung được lưu riêng. Gợi ý, nấu, mua sắm và thực đơn hiện dùng **tủ cá nhân**;
chưa có nấu/gợi ý dựa trên tủ chung. AI ảnh/hóa đơn/chat đã có code trong bản completion,
phụ thuộc Gemini key ở backend; không giả kết quả nếu chưa cấu hình. Màn Nhắc hạn
hiển thị tồn kho hiện tại, không phải lịch sử push đã gửi.

### Dùng gia đình và chuyển hàng loạt

1. Backend chạy `npm run db:migrate` để thêm `households.sql`, rồi restart hai API.
2. **Tất cả → Gia đình & tủ chung → Tạo gia đình**.
3. **Thành viên & quản lý → Tạo mã mời & chia sẻ**. Thành viên khác đăng nhập tài khoản
   của mình, mở **Gia đình → Tham gia**, nhập mã 24 ký tự. Không gửi email mời tự động.
4. Mọi thành viên được CRUD tủ chung; chỉ chủ được mời/đổi tên/xóa người khác/chuyển quyền.
   Người đã rời/bị xóa mất quyền ngay. Chủ phải chuyển quyền hoặc xóa gia đình trước khi rời/xóa tài khoản.
5. **Mua sắm → Chọn nhiều mục → Đưa vào tủ**. Mục đã mua được chọn sẵn; kiểm tra lượng
   thực tế và hạn dùng từng mục. Tối đa 100 mục/lần. Backend transaction: một mục lỗi thì
   không chuyển mục nào; gửi lại không tạo lô trùng cho mục đã chuyển.

Tủ lạnh có sắp xếp theo hạn, tên A–Z và mới thêm; yêu thích có lọc vùng/số phần/đủ lượng.
Khi sửa review, app đọc đánh giá riêng hiện tại (kể cả bị ẩn), giữ đúng số sao/nội dung và cho phép xóa.
Picker danh mục Admin/công thức hỗ trợ tải thêm, không giới hạn lựa chọn trong 100 kết quả đầu.

### Soạn nhiều món cho nhiều bữa

1. **Thực đơn → Soạn ngày**, hoặc chọn **Soạn nhiều món / nhiều bữa** trên ngày muốn sửa.
2. Chọn **Trưa**, lọc **Món mặn**, tích nhiều món. Chuyển **Canh / súp**, **Tráng miệng**
   để chọn tiếp; đổi bộ lọc không mất món đã tích.
3. Chọn **Tối** và tiếp tục tích món riêng cho bữa tối. Cùng món có thể được chọn ở cả hai bữa.
4. Các món đã chọn nằm ở thanh ngang phía trên: chạm tên để sửa số phần/ghi chú,
   chạm dấu × để bỏ. Số phần là hệ số định lượng công thức, không phải số người ăn.
5. **Xem cả ngày** kiểm tra các bữa và số món từng nhóm, rồi **Lưu cả ngày** một lần.
6. Mở lại ngày sẽ tải tất cả món đã lưu. Xoay màn hình giữ bản đang soạn. Khi hai thiết bị
   cùng sửa, bản cũ nhận 409 và cần chủ động tải lại, không ghi đè âm thầm.

Các loại món: **Món mặn; Canh/súp; Rau/món xào rau; Gỏi/salad; Cơm/bún/mì;
Ăn nhẹ/khai vị; Tráng miệng; Đồ uống; Món khác**. Có bộ lọc ở kho món, yêu thích và Admin.
Admin chọn/sửa loại khi biên tập công thức. Migration phân loại dữ liệu đang có một lần;
không ghi đè phân loại đã được Admin sửa khi migrate lại.

`npm run db:migrate` thêm `meal_composer.sql`; `npm run db:seed` bổ sung **Súp cà rốt rau mùi**
và **Trái cây trộn** có định lượng và link nguồn BBC Good Food. Các nhóm khác có thể trống
nếu chưa nhập công thức; app không dựng món giả để lấp nhóm.

### Xếp món và giữ chỗ nguyên liệu

- Màn soạn ngày dùng `POST /api/meal-plans/preview`, xếp **% khớp theo loại giảm dần**.
  Hòa điểm thì ưu tiên tỷ lệ đủ định lượng, có thể nấu, tên/ID. 100% loại không nhất thiết
  đủ lượng; dòng thứ hai hiển thị **Đủ lượng** hoặc **Đủ …% định lượng**.
- Chọn/bỏ món, đổi số phần hoặc chuyển bữa sẽ tính lại theo phần nguyên liệu còn lại,
  không dùng cùng tồn kho cho nhiều món. Món đã chọn tính lại với phần dành cho chính nó.
- Giữ chỗ gồm các thực đơn từ hôm nay chưa nấu và bản đang soạn thay thế ngày hiện tại.
  Ưu tiên ngày, thứ tự sáng/trưa/tối/phụ, món đã lưu rồi đến món mới. Tự chia lô FEFO;
  lô phải còn hạn đến ngày nấu, không tự quy đổi đơn vị khác nhóm.
- Trong bản chưa lưu, giữ chỗ chỉ là xem trước. Sau **Lưu cả ngày**, Tủ lạnh hiện
  **Đã dành cho thực đơn … / Còn tự do …**; kho thật vẫn giữ nguyên lượng.
- Menu ⋮ → **Nguyên liệu đã dành** cho biết từng nguyên liệu cần bao nhiêu, đã dành
  bao nhiêu, thiếu bao nhiêu và có lô hết hạn trước ngày nấu không. Nhãn tủ gồm **Sẵn có**,
  **Đã dành**, **Sắp hết hạn**, **Đã hết hạn**, **Đã dùng hết**.
- Bỏ món/xóa thực đơn trả giữ chỗ. Thay đổi tủ hoặc công thức được tính lại khi tải mới;
  giữ chỗ là kế hoạch mềm, không chặn việc sửa kho hoặc nấu thủ công có xác nhận.
- **Mở món / Nấu bữa này từ lịch thực đơn** truyền `planId`: nấu tự động dùng đúng phần
  giữ chỗ, ghi nhận đã nấu rồi bỏ giữ chỗ của món đó. Retry không trừ lần nữa. Gom mua
  bỏ qua món đã nấu. Nấu trực tiếp từ kho món không tự gán cho một kế hoạch bất kỳ.

Kho dữ liệu deploy đã thêm **105 món biên tập** từ TheMealDB, tham chiếu **284 tên nguyên liệu
chuẩn**, có tên Việt/ảnh/nguồn/phân loại/định lượng. Chạy `npm run db:seed` nhập từ JSON offline,
không gọi web khi deploy, không nhân đôi hay ghi đè bản Admin đã sửa. Xem [`../food-management-backend/database/catalog/README.md`](../food-management-backend/database/catalog/README.md).

### Quy tắc dữ liệu và UX

- Có các trạng thái tải / rỗng / lỗi / dữ liệu thật; không nạp nguyên liệu/món mẫu khi lỗi mạng.
- Lỗi mạng giữ dữ liệu thật đã tải trong ViewModel; không giả vờ đã lưu thành công.
- `0.50 kg` là số 0.5, không tách số từ chuỗi hiển thị. Đơn vị và hạn dùng tách riêng.
- DTO ánh xạ chính xác `expires_at`, `category_name`, `ingredient_id` và các phản hồi camelCase.
- `matchPercentage` theo loại; `canCook` và lượng thiếu theo định lượng. Không dùng % khớp
  để khẳng định đã đủ lượng. Mặc định mục Việt xem mọi vùng; có lựa chọn dùng vùng khẩu vị
  đã lưu hoặc chọn nhiều vùng trong bộ lọc.
- Hệ số phần ăn là **phần/mẻ cơ sở của công thức**, không tự suy ra số người ăn.
- Không đổi g sang ml, bó sang kg hoặc các đơn vị đếm khác loại. Backend quyết định quy đổi.
- Loading khóa form để tránh gửi hai lần. Nấu/điều chỉnh dùng UUID giữ nguyên khi retry.
  Nếu kết quả mạng không rõ, giữ nguyên nội dung gửi lại hoặc kiểm tra lịch sử trước khi tạo lần mới.
- Không tự retry thao tác ghi khi lỗi kết nối: backend chưa có idempotency cho mọi POST.
- Tìm kiếm debounce và hủy yêu cầu cũ; kết quả đến trễ không ghi đè truy vấn mới. Tìm tủ
  lọc trên danh sách thật đã tải. Phân trang có nút Tải thêm; giữ dữ liệu khi xoay màn hình.
- Các màn hình dùng chung Material components, RecyclerView/ListAdapter/DiffUtil,
  màu sáng/tối, insets hệ thống và IME; không có ID trùng trong layout.

## Quản trị

Đăng nhập đúng cổng Admin sẽ có:
- Dashboard số liệu, xếp hạng lượt xem và lượt xuất hiện trong gợi ý công thức.
- CRUD công thức, chọn vùng/nguyên liệu thật, định lượng, ảnh upload, nguồn hướng dẫn.
- CRUD nguyên liệu chuẩn, nhóm nguyên liệu, vùng miền.
- Tìm người dùng, lọc trạng thái, khóa/mở khóa (không tự khóa).
- Ẩn/hiện review; trạng thái ẩn không tự hiện lại khi tác giả sửa.
- Quản lý phiên và đổi mật khẩu của tài khoản Admin.

Các phản hồi 409 khi dữ liệu đang được tham chiếu được hiển thị, không tự xóa liên đới.

## Ảnh

Chọn ảnh bằng Android OpenDocument, không xin quyền đọc toàn bộ bộ nhớ.
Đọc stream ngoài UI thread, giới hạn 5 MB; backend xác minh ảnh/giới hạn pixel và
chuyển WebP. Ảnh chỉ áp dụng sau khi lưu hồ sơ/công thức. Khi thay/gỡ ảnh, app thử
xóa asset cũ; backend giữ lại nếu ảnh còn được tham chiếu hoặc không thuộc quyền xóa.
Ảnh upload rồi bỏ dở được tác vụ maintenance backend dọn sau 24 giờ.

Glide hiển thị URL HTTPS hoặc URL upload tương đối được resolve với đúng cổng API.
Placeholder là biểu tượng món ăn, không phải ảnh/món giả.

Trong **Tủ lạnh → Nhận diện ảnh**, người dùng có thể chọn ảnh nguyên liệu để backend
gọi Gemini. Kết quả chỉ là đề xuất: cần chọn nguyên liệu, nhập lượng/đơn vị và xác nhận
trước khi app thêm từng lô vào tủ. Gemini key chỉ đặt ở backend qua `GEMINI_API_KEY`;
app không chứa key và không tự ghi kho khi AI nhận diện không chắc chắn.

**Tất cả → Scan nguyên liệu / Scan hóa đơn / Chat với AI** là ba đường vào trực tiếp.
Camera dùng ứng dụng hệ thống và FileProvider. Ảnh được downsample/áp dụng EXIF rồi
gửi qua backend tới Gemini sau thông báo đồng ý. Kết quả cần chọn nguyên liệu chuẩn,
nhập lượng/đơn vị/hạn và tích xác nhận trước khi nhập cả batch vào tủ; retry cùng
Idempotency-Key không tạo lô trùng. Chat chỉ tư vấn, không thực hiện thao tác ghi.
Mỗi ảnh phân tích tối đa 20 dòng; hóa đơn dài nên chụp thành nhiều phần.
Không gửi hóa đơn có thông tin cá nhân chưa che. Chat dùng tủ cá nhân và khẩu vị/dị ứng;
không lưu hội thoại vào database.

Emulator kiểm thử cần ít nhất 8 GiB disk trống. Nếu ổ thiếu chỗ, dùng thiết bị có sẵn
qua `ANDROID_SERIAL`; công cụ không tự xóa dữ liệu cá nhân để giải phóng ổ.

### Kiểm tra APK public đã đóng gói

Sau khi build APK public và khởi động emulator:

```bash
python3 tools/public-apk-smoke.py
```

Công cụ kiểm tra URL trực tiếp trong DEX của APK rồi cài lên emulator và thao tác
đăng nhập ở hai cổng bằng địa chỉ ngẫu nhiên `@example.invalid` không tồn tại.
Phải nhận lỗi đăng nhập từ backend, không được lỗi DNS/TLS/mạng. Không đăng ký,
gọi Gemini, dùng tài khoản cá nhân hoặc xóa dữ liệu ứng dụng. Mỗi lượt gửi đúng
một login/cổng; không lặp để vượt rate limit. Kết quả và ảnh ở
`.emulator/public-smoke/`. Đây là kiểm tra kết nối và lỗi xác thực, không chứng
minh đăng nhập thành công hoặc toàn bộ UI với production.

Trạng thái bàn giao: xem [HANDOFF.md](HANDOFF.md).

## Phiên đăng nhập

- Access/refresh token lưu AES-GCM với khóa Android Keystore; không lưu mật khẩu.
- Tắt backup và device transfer dữ liệu phiên; cấu trúc vault được giữ tên khi R8 tối ưu.
- Interceptor gắn JWT; Authenticator refresh một lần, đồng bộ các request 401 đồng thời.
- Xác nhận mật khẩu sai không bị hiểu nhầm là phiên hết hạn. Mất mạng không xóa token.
- API client gắn với tài khoản lúc tạo request; yêu cầu của tài khoản cũ không được gửi
  bằng token của tài khoản mới sau khi đổi người dùng.
- Logout thu hồi refresh, hủy đăng ký thiết bị và xóa phiên local. Thu hồi mọi phiên,
  đổi/reset mật khẩu đưa người dùng về đăng nhập.
- HTTP logging chỉ BASIC trong debug; không log body chứa mật khẩu/OTP/token.

## Firebase và hẹn giờ

App build/chạy được khi chưa có Firebase. Cài đặt thông báo sẽ hiển thị rõ trạng thái
chưa cấu hình, không báo đã nhận push thành công.

Để bật FCM:
1. Đăng ký Android app trong **cùng Firebase project với backend**.
2. Dùng package `vn.foodmanagement.app.debug` cho debug, `vn.foodmanagement.app` cho release.
3. Đặt `google-services.json` tương ứng trong `app/` (có client đúng package), hoặc
   `app/src/debug/` và `app/src/release/`. Đăng ký đủ package cho các variant sẽ build.
4. Các file này được gitignore. **Không đưa service-account JSON của backend vào Android.**
5. Trên điện thoại, cấp quyền thông báo; vào Cá nhân → Nhắc hạn dùng để đăng ký thiết bị.
6. Backend cần Firebase credentials và worker nhắc hạn đang chạy.

SDK tự cập nhật token khi login/onNewToken. Foreground có notification riêng;
background dùng FCM notification payload. Chạm nhắc hạn mở tủ lạnh qua màn hình kiểm tra phiên.
SMS phụ thuộc cấu hình Twilio trên backend, không có key SMS nào trong app.

Hẹn giờ dùng AlarmManager/PendingIntent, không chạy foreground service sai loại.
Android 12+ có thể yêu cầu quyền Báo thức để nhắc chính xác; có tùy chọn nhắc gần đúng.
Cần quyền thông báo trên Android 13+. Một hẹn đang hoạt động, hẹn mới thay hẹn cũ;
không cam kết giữ hẹn sau reboot/force-stop. Firebase không cần thiết cho hẹn giờ local.

## Cấu trúc mã

```text
app/src/main/java/vn/foodmanagement/app/
  FoodApp.java        Khởi tạo ứng dụng, RetrofitClient và trạng thái giao diện
  LoginActivity.java, RegisterActivity.java
  ForgotPasswordActivity.java, ResetPasswordActivity.java
  MainActivity.java   Trang chủ, tổng quan tủ lạnh và gợi ý
  FridgeActivity.java, AddIngredientActivity.java, EditIngredientActivity.java
  MealsActivity.java, RecipeDetailActivity.java, FavoritesActivity.java
  ProfileActivity.java, EditProfileActivity.java
  UpdateEmailActivity.java, UpdatePhoneActivity.java, ChangePasswordActivity.java
  ShoppingListActivity.java, ShoppingItemActivity.java
  MoveItemToFridgeActivity.java, MoveItemsToFridgeActivity.java
  PlanweekActivity.java, DayPlanActivity.java, DayPlanModel.java
  FamilyManagementActivity.java, ExpiryReminderActivity.java, PreferencesActivity.java
  ApiService.java     Khai báo endpoint Retrofit
  RetrofitClient.java Tạo client cho API user/admin
  Recipe.java, Ingredient.java, User.java, ...  Mỗi model là một file riêng
  ScreenNavigator.java        Ánh xạ khóa chức năng sang Activity
  ScreenNavigation.java       Chỉ tạo Intent mở màn danh sách
  FormNavigator.java          Chỉ tạo Intent mở form
  ActivityNavigation.java     Gắn thanh điều hướng giữa các Activity
  AdminStatisticsActivity.java, AdminUsersActivity.java, AdminRecipesActivity.java, ...
  SessionActivity.java, SessionStore.java, RefreshAuthenticator.java
  RequestModel.java, FormModel.java, ScreenModel.java
  Ui.java, Pickers.java, Row.java, RowsAdapter.java, ...
app/src/main/res/layout/
  activity_main.xml
  activity_login.xml, activity_register.xml, ...
  activity_fridge.xml, activity_add_ingredient.xml, ...
```

Xem [hướng dẫn cấu trúc và đối chiếu repo mẫu](docs/frontend-structure.md).
Không còn cây Java `core/` / `features/` hay file gom model `Models.java`.
Namespace/app ID vẫn là `vn.foodmanagement.app` để giữ danh tính ứng dụng, phiên đăng nhập
và cấu hình Firebase hiện có; không đổi sang `com.example.myandroidapp`.

Đây là **refactor cấu trúc**, không thay toàn bộ ứng dụng bằng demo của repo mẫu:
không chép các Activity theo từng món cố định, dữ liệu giả hoặc cấu hình API cũ.
Mỗi màn hình tự có code Java xử lý view, listener, validation, payload và API của nó.
Không còn `BaseAuthActivity`, `BaseCollectionFragment`, `BaseFormActivity` hoặc `FeatureActivity`.
Các mục ở thanh điều hướng mở **Activity riêng**, không chuyển qua fragment đa chức năng.
`SessionActivity` chỉ giữ kiểm tra phiên dùng chung; các navigator chỉ tạo Intent.
XML đăng nhập có đầy đủ input/nút. XML danh sách có toolbar/search/RecyclerView/loading/error;
XML form có các trường cố định và nút lưu/hủy. Các hàng API, chip, menu, phần nhập lặp theo số
lượng dữ liệu và một số phần chi tiết nâng cao vẫn được dựng động bằng Java.
Đổi màn bằng Activity có thể tải lại truy vấn khi quay lại; không giả dữ liệu để che lỗi mạng.

`RequestModel` giữ state/call trong ViewModel, cancel khi xóa hoặc thay truy vấn,
không giữ Activity để xử lý kết quả mạng. `FormModel` giữ draft trong RAM qua rotation;
không ghi mật khẩu/OTP vào Bundle hoặc SharedPreferences. Mất process có thể mất draft.

## Kiểm thử

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease
```

Unit tests kiểm tra số thập phân, ngày, ánh xạ DTO, kiểu JSON/null, ID/query thật,
idempotency header, refresh đồng thời, thu hồi phiên và phản hồi mạng đến sai thứ tự.
`ScreenNavigatorTest` kiểm tra tên Activity đích sau khi tách màn hình.
`python3 tools/check_structure.py` kiểm tra package, manifest và layout mà không cần Android SDK.
Lint chạy với `abortOnError=true`, không dùng baseline để che lỗi.

### Kiểm thử Android thật trên emulator

Nếu đã có emulator, đặt `ANDROID_SERIAL` và chạy integration helper. Tiện ích sau
tạo AVD ARM64 riêng trong `.emulator/` trên máy Apple Silicon/ARM64, không sửa AVD cá nhân:

```bash
python3 tools/emulator.py --sdk "$ANDROID_HOME"
python3 tools/integration.py
```

Lần đầu tải system image AOSP chính thức và kiểm checksum, cần dung lượng trống và
network. X86_64 host: tự tạo emulator x86_64 trong Android Studio rồi đặt ANDROID_SERIAL.
Helper backend cần Node dependencies, PostgreSQL và `.env` trong `../food-management-backend` đã cấu hình.
Nên dùng database phát triển/test. Helper tạo user/admin/dữ liệu UUID riêng rồi dọn,
không dùng tài khoản cá nhân; không gửi SMS, email hay FCM thật.

Mười bốn bài Android kiểm tra:
- Vault mã hóa có thể mở lại bằng Keystore.
- Login rỗng báo lỗi mà không gửi request; giữ identifier qua recreation.
- Thêm `0.50 kg` qua UI, chọn ID danh mục thật, quay lại tủ và xoay màn hình.
- Luồng API mua → tủ → thực đơn → nấu không trừ lặp → lịch sử/hao hụt/review/ảnh.
- CRUD Admin và điều hướng dashboard/danh mục, chặn request của phiên cũ sau đổi tài khoản.
- Từ danh mục chức năng tạo gia đình, thêm `0.50 kg` vào tủ chung và tạo mã mời.
- Chuyển mục đã mua theo lượng thực tế `0.45 kg` qua giao diện nhiều mục.
- Xem nhắc hạn, mở món từ lịch tuần và giữ đúng số phần.
- Sửa review tải lại đúng 3 sao và nội dung đã lưu.
- Soạn trưa 2 mặn + 1 canh + 1 tráng miệng, tối 2 mặn + 1 canh; lọc nhóm không mất
  lựa chọn, xoay màn hình giữ đủ 7 món, lưu một lần và đọc lại đúng từng bữa.
- Chọn món giữ hết 500g, bữa tiếp theo giảm từ 100% xuống 0%; bỏ món trả lại 100%;
  lưu hiện nhãn đã dành trong tủ; nấu từ giao diện truyền planId, trừ kho và giải phóng giữ chỗ.
- Đổi giữa mục Việt/quốc tế khi soạn, giữ đúng checkbox và lưu được món từ cả hai mục.
- Mở công thức có lượng nguồn chưa rõ không crash/hiện 0g giả, ghi nhận nấu chọn sẵn
  chế độ lượng thực tế thay vì tự trừ kho.

Helper dùng `am instrument --user 0`, xác nhận **OK (14 tests)**; không coi task Gradle
trả thành công nhưng chạy 0 test là pass. Kết quả nằm ở `.emulator/instrumentation.txt`;
ảnh màn hình ở `.emulator/screenshots/`. `publishScreenshots` chép ảnh preview vào docs.

```bash
./gradlew publishScreenshots
python3 tools/emulator.py --stop
./gradlew :app:assembleDebug
```

Lệnh cuối build lại APK dùng domain public sau integration local. Không có credentials
Firebase nên đợt kiểm thử này không xác nhận giao nhận FCM trên điện thoại thật.

## Kiểm tra thủ công trước demo

1. Đăng ký hai tài khoản; xác nhận tủ rỗng thật và dữ liệu không lẫn giữa hai user.
2. Thêm nguyên liệu, thử số lẻ/hạn trống/lô hết hạn và bộ lọc nhóm.
3. Chọn nhiều vùng, số phần, đủ định lượng; mở đúng món và đúng link nguồn.
4. Mua nguyên liệu thiếu, chuyển vào tủ, ghi nhận nấu; kiểm tra lượng và lịch sử.
5. Lập tuần, gom mua; thử ghi nhận hỏng và xem thống kê theo nhóm đơn vị.
6. Mất mạng trong form, retry cùng UUID; xoay màn hình, đổi sáng/tối.
7. Đổi mật khẩu/thu hồi phiên, upload ảnh; thử quyền Android, hẹn giờ và FCM thật.

## Preview

Ảnh được chụp từ emulator với tài khoản kiểm thử riêng, không phải dữ liệu mẫu nạp vào app:

![Tổng quan](docs/screenshots/home.png)
![Tủ lạnh](docs/screenshots/fridge.png)
![Quản trị](docs/screenshots/admin.png)
![Tủ lạnh gia đình](docs/screenshots/family-fridge.png)
![Nhắc hạn nguyên liệu](docs/screenshots/reminders.png)
![Soạn nhiều món cho nhiều bữa](docs/screenshots/day-plan-composer.png)
![Xem trước thực đơn cả ngày](docs/screenshots/day-plan-preview.png)
![Xếp món sau giữ chỗ](docs/screenshots/reservation-ranked.png)
![Nhãn nguyên liệu đã dành](docs/screenshots/reservation-fridge.png)
![Mục món Việt](docs/screenshots/cuisine-vietnamese.png)
![Mục món nước ngoài](docs/screenshots/cuisine-international.png)
# food-management-frontend
# bepnha-frontend
# bepnha-frontend
