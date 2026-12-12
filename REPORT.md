# Android completion — 11/12/2026

> **Mới nhất:** emulator đã chạy **21/21 instrumentation tests pass**, bao gồm
> Camera và 5 bài AI; 37/37 unit tests, lint/debug/release R8 đều pass sau sửa.
> Các dòng thiếu dung lượng bên dưới là lịch sử. Chưa thử trên điện thoại vật lý.

Nhánh `completion/20261211-android`, snapshot từ repo gốc có thay đổi chưa commit.
Không ghi đè repo gốc. Nhật ký quyết định và kiểm chứng backend/frontend tổng hợp:
[`../food-completion-backend/REPORT.md`](../food-completion-backend/REPORT.md).

## Quyết định Android

1. Tách validator email/phone để email thiếu @ không bị báo nhầm là SĐT sai.
2. Lỗi route 404 được giải thích là backend chưa hỗ trợ, không giả dữ liệu hoặc
   giả vờ đã lưu. 404 tài nguyên không bị đổi thành lỗi phiên bản.
3. AI ảnh/hóa đơn dùng cùng màn kiểm duyệt; chat có màn riêng. Không lưu ảnh hoặc
   hội thoại xuống đĩa. Cảnh báo rõ ảnh và nội dung được gửi tới Gemini qua backend.
4. Chụp ảnh qua ứng dụng Camera hệ thống/FileProvider; chọn ảnh qua OpenDocument.
   Không xin quyền đọc toàn bộ thư viện hoặc yêu cầu quyền CAMERA không cần thiết.
5. Lưu nhiều nguyên liệu qua endpoint atomic có Idempotency-Key; retry không tạo
   lô trùng. Không gửi từng POST song song như implementation nhận diện trước.
6. Không đặt API key trong ứng dụng; thiếu key backend phải báo rõ 503.

## Cập nhật triển khai

Backend revision 2 hiện chạy trên domain public. Đã kiểm chứng thật Soạn ngày,
nhận diện ảnh, scan hóa đơn, import xác nhận/chống trùng và chat qua Google Gemini.
Không cần nhúng key vào APK. Chi tiết token/response trong REPORT.md backend.

APK debug build thành công; 37 unit tests, lint và release R8 pass. Chưa chạy
instrumentation/camera thật vì ổ chỉ còn khoảng 3.6 GiB và không có ADB device.
Đây vẫn là giới hạn cần công khai, không thay bằng tuyên bố UI/E2E đã pass.

## Tiếp tục kiểm thử Android sau khi đủ ổ đĩa

- Kiểm tra lại máy: có 9.9 GiB trống, đã khởi động emulator Android API 35 riêng,
  serial `emulator-5580`; không sửa AVD cá nhân.
- Bộ hiện có thực sự chạy đủ **16/16 instrumentation tests pass**, không bỏ qua:
  tủ lạnh thập phân/rotation, thực đơn nhiều bữa, giữ chỗ và nấu, gia đình, mua sắm,
  đánh giá, Admin và phiên đăng nhập. Log:
  `.emulator/instrumentation-baseline16.txt`; đã lấy 15 screenshot.
- Quyết định: thêm 5 bài UI AI, dùng Express/PostgreSQL thật trên database test,
  chỉ thay transport Gemini trong **process fixture** để không tốn quota hoặc
  gửi ảnh Camera emulator tới Google. Không thêm mock endpoint/backdoor production.
  Kiểm thử provider thật vẫn có bằng chứng riêng trong báo cáo backend.
- Quyết định: kiểm tra Camera hệ thống thật của emulator bằng UI Automator;
  picker hóa đơn dùng ActivityMonitor trả URI FileProvider trong bài kiểm thử.
  Không đánh đồng picker mô phỏng hoặc camera ảo với camera vật lý điện thoại.
- Quyết định: xác nhận import một lần, checkbox ban đầu bỏ chọn, tên chưa khớp cần
  chọn chuẩn, rotation không mất draft; chat phải có consent và xử lý lỗi provider.
- Phát hiện filesystem: thư mục gốc `project/foof-management` không còn, nên file
  `.git` trong hai worktree đang trỏ vào metadata không tồn tại. Source hiện tại
  vẫn nguyên vẹn và build được. Không tự phục hồi/xóa hoặc tạo lại repo gốc.
- Lượt AI đầu: 4/5 pass, gồm cả Camera hệ thống thật trên emulator. Bài picker
  hóa đơn lỗi do test giả định `ACTION_OPEN_DOCUMENT` luôn có category OPENABLE;
  AndroidX contract dùng MIME_TYPES và không đảm bảo category đó. Sửa assertion
  theo contract thực tế, không sửa app để chiều test.

### Kết quả cuối lượt tiếp tục

- Đã sửa assertion picker đúng ba MIME types app hỗ trợ: JPEG, PNG, WebP.
- Lượt chạy lặp phát hiện rate limit đăng ký theo IP vẫn tồn tại trong database
  test. Quyết định: fixture tạo sẵn tài khoản riêng cho từng bài AI, vẫn login qua
  HTTP thật; không tăng/tắt rate limit và không xóa bucket để vượt bảo vệ.
- Lượt tổng hợp cuối: **OK (21 tests)**, 21 status pass, 0 skip/failure. Log ở
  `.emulator/instrumentation.txt`, 18 screenshot trong `.emulator/screenshots`.
- Camera hệ thống trên emulator thực sự chụp và trả ảnh qua FileProvider; lượng
  chưa biết để trống, bấm lưu bị chặn nếu chưa nhập. Không tự ghi kho.
- Hóa đơn: chọn ảnh bằng ActivityMonitor, kiểm duyệt 0.5 kg thành **0.75 kg**,
  bỏ qua mục chưa khớp, giữ checkbox/lượng/hạn khi recreate, lưu đúng một lô;
  nút đã lưu vẫn vô hiệu sau recreate. Đây không thay thế phép thử HTTP
  idempotency retry ở backend hoặc thử picker hệ thống trên điện thoại thật.
- Chat: hủy consent không gửi, đồng ý mới gửi; giữ hội thoại qua recreate,
  xóa được; lỗi provider giữ câu hỏi và thử lại được, không thay đổi kho.
- UI dùng backend và PostgreSQL test thật; **Gemini transport được stub**.
  Google Gemini thật trên public API đã kiểm chứng riêng trong REPORT backend.
- Đã build lại artifact với cả hai URL HTTPS public sau integration để không
  giao APK trỏ `10.0.2.2`/port test đã tắt. Chạy lại unit **37/37**, lintDebug,
  assembleDebug và assembleRelease/R8: **BUILD SUCCESSFUL**.
- APK debug: `app/build/outputs/apk/debug/app-debug.apk`,
  SHA-256 `e72d6c30fcd3da0d9c0048a10188bdd2a1dfa31ee4af5edb60a173a15456e926`.
- Release unsigned: `app/build/outputs/apk/release/app-release-unsigned.apk`,
  SHA-256 `2fe765733bd83eab8cc9ac1528665937b028062a06f5765d4f7477ac5e019d2a`;
  cần signing key của chủ ứng dụng để phát hành.

## Kiểm tra bản APK public và bàn giao

- Thêm `tools/public-apk-smoke.py`: chỉ dùng emulator, kiểm tra URL trong DEX
  của chính APK rồi cài và thao tác UI đăng nhập cả User/Admin.
- Đã chạy thành công bằng APK SHA-256 ở trên: hai cổng trả
  **“Thông tin đăng nhập không đúng”** cho địa chỉ ngẫu nhiên `@example.invalid`.
  Xác minh không có lỗi cũ trước bấm gửi để không nhận nhầm lỗi còn sót.
- Không dùng tài khoản thật, đăng ký hoặc gọi AI; chỉ phát sinh request login
  thất bại cùng rate-limit/log bảo mật bình thường. Không thay dữ liệu cá nhân.
- Bằng chứng: `.emulator/public-smoke/result.json`, `user.png`, `admin.png`.
  Không suy luận phép thử này là đăng nhập thành công hay toàn bộ E2E production.
- Kiểm tra cấu trúc chạy lại: **58 Activities**, XML và Java layout refs hợp lệ.
- Cập nhật README đúng đường dẫn completion/trạng thái Docker và thêm HANDOFF.md
  để phân biệt việc đã xong với điều kiện còn thiếu (máy thật, ký release,
  SMTP/Twilio/FCM và metadata Git). Không tự dựng credential hoặc sửa Git.
